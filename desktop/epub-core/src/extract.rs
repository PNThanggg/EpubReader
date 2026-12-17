//! XHTML body → [`ContentBlock`]s. Port of the Android `XhtmlBlockExtractor`.
use crate::model::{ContentBlock, InlineStyle, StyleSpan, StyledText};
use crate::paths::resolve;
use ego_tree::NodeRef;
use scraper::{Html, Node};

const SKIPPED: &[&str] = &["script", "style", "head", "title", "noscript"];
const BLOCKS: &[&str] = &[
    "p", "div", "li", "blockquote", "section", "article", "td", "th", "dd", "dt", "pre", "figure", "figcaption",
    "h1", "h2", "h3", "h4", "h5", "h6",
];

fn inline_style(tag: &str) -> Option<InlineStyle> {
    Some(match tag {
        "b" | "strong" => InlineStyle::Bold,
        "i" | "em" | "cite" => InlineStyle::Italic,
        "u" => InlineStyle::Underline,
        "sup" => InlineStyle::Superscript,
        "sub" => InlineStyle::Subscript,
        _ => return None,
    })
}

fn heading_level(tag: &str) -> Option<u8> {
    match tag.as_bytes() {
        [b'h', d @ b'1'..=b'6'] => Some(d - b'0'),
        _ => None,
    }
}

#[derive(Clone, Copy)]
enum Kind {
    Paragraph,
    Heading(u8),
}

/// Parses `html` and returns its body as blocks. Content is kept only from the element with id
/// `start_anchor` (inclusive) to the one with id `stop_anchor` (exclusive); an anchor that is not in
/// the document is ignored.
pub fn extract_blocks(
    html: &str,
    file_path: &str,
    image_exists: &dyn Fn(&str) -> bool,
    start_anchor: Option<&str>,
    stop_anchor: Option<&str>,
) -> Vec<ContentBlock> {
    let doc = Html::parse_document(html);
    let has_id = |id: &str| {
        doc.tree.root().descendants().any(|n| matches!(n.value(), Node::Element(e) if e.id() == Some(id)))
    };
    let start = start_anchor.filter(|a| has_id(a));
    let stop = stop_anchor.filter(|a| has_id(a));
    let body = doc
        .tree
        .root()
        .descendants()
        .find(|n| matches!(n.value(), Node::Element(e) if e.name() == "body"));
    let mut x = Extractor {
        file_path,
        image_exists,
        start_anchor: start,
        stop_anchor: stop,
        active: start.is_none(),
        stopped: false,
        out: Vec::new(),
        text: String::new(),
        text_chars: 0,
        spans: Vec::new(),
        kinds: vec![Kind::Paragraph],
        pending_prefix: None,
        pre_depth: 0,
    };
    if let Some(body) = body {
        for child in body.children() {
            x.visit(child, &[]);
        }
    }
    x.flush();
    x.out
}

struct Extractor<'a> {
    file_path: &'a str,
    image_exists: &'a dyn Fn(&str) -> bool,
    start_anchor: Option<&'a str>,
    stop_anchor: Option<&'a str>,
    active: bool,
    stopped: bool,
    out: Vec<ContentBlock>,
    text: String,
    /// `text.chars().count()`, kept in step so spans use char indices.
    text_chars: usize,
    spans: Vec<StyleSpan>,
    kinds: Vec<Kind>,
    pending_prefix: Option<&'static str>,
    pre_depth: usize,
}

impl Extractor<'_> {
    fn visit(&mut self, node: NodeRef<Node>, styles: &[InlineStyle]) {
        if self.stopped {
            return;
        }
        match node.value() {
            Node::Text(t) => {
                if self.active {
                    self.append_text(t, styles)
                }
            }
            Node::Element(_) => self.visit_element(node, styles),
            _ => {}
        }
    }

    fn visit_element(&mut self, node: NodeRef<Node>, styles: &[InlineStyle]) {
        let Node::Element(el) = node.value() else { return };
        let id = el.id();
        if self.stop_anchor.is_some() && id == self.stop_anchor {
            self.stopped = true;
            return;
        }
        if !self.active && id.is_some() && id == self.start_anchor {
            self.active = true;
        }
        let name = el.name();
        let tag = name.rsplit(':').next().unwrap_or(name).to_ascii_lowercase();
        let tag = tag.as_str();
        if SKIPPED.contains(&tag) {
            return;
        }
        if BLOCKS.contains(&tag) {
            self.flush();
            let kind = heading_level(tag).map(Kind::Heading).unwrap_or(*self.kinds.last().unwrap());
            self.kinds.push(kind);
            if tag == "li" {
                self.pending_prefix = Some("• ");
            }
            if tag == "pre" {
                self.pre_depth += 1;
            }
            self.children(node, styles);
            self.flush();
            if tag == "pre" {
                self.pre_depth -= 1;
            }
            self.kinds.pop();
            return;
        }
        match tag {
            "br" => {
                if self.active {
                    self.append_newline()
                }
            }
            "hr" => {
                self.flush();
                if self.active {
                    self.out.push(ContentBlock::Separator);
                }
            }
            "img" | "image" => {
                self.flush();
                let src = ["src", "xlink:href", "href"]
                    .iter()
                    .find_map(|a| el.attr(a).filter(|v| !v.is_empty()))
                    .or_else(|| el.attrs().find(|(k, v)| k.ends_with("href") && !v.is_empty()).map(|(_, v)| v));
                if let Some(src) = src.filter(|_| self.active) {
                    let path = resolve(self.file_path, src).0;
                    if (self.image_exists)(&path) {
                        self.out.push(ContentBlock::Image(path));
                    }
                }
            }
            _ => match inline_style(tag) {
                Some(s) if !styles.contains(&s) => {
                    let mut next = styles.to_vec();
                    next.push(s);
                    self.children(node, &next);
                }
                _ => self.children(node, styles),
            },
        }
    }

    fn children(&mut self, node: NodeRef<Node>, styles: &[InlineStyle]) {
        for child in node.children() {
            if self.stopped {
                return;
            }
            self.visit(child, styles);
        }
    }

    fn append_text(&mut self, raw: &str, styles: &[InlineStyle]) {
        let mut s: String = if self.pre_depth > 0 {
            raw.to_string()
        } else {
            let mut out = String::with_capacity(raw.len());
            let mut in_ws = false;
            for c in raw.chars() {
                if c.is_ascii_whitespace() {
                    if !in_ws {
                        out.push(' ');
                    }
                    in_ws = true;
                } else {
                    out.push(c);
                    in_ws = false;
                }
            }
            out
        };
        if self.pre_depth == 0 && matches!(self.text.chars().last(), None | Some(' ') | Some('\n')) {
            s = s.trim_start_matches(' ').to_string();
        }
        if s.is_empty() {
            return;
        }
        if let Some(p) = self.pending_prefix.take() {
            self.push(p);
        }
        let start = self.text_chars;
        self.push(&s);
        for &style in styles {
            self.spans.push(StyleSpan { start, end: self.text_chars, style });
        }
    }

    fn push(&mut self, s: &str) {
        self.text.push_str(s);
        self.text_chars += s.chars().count();
    }

    fn append_newline(&mut self) {
        self.trim_end();
        if !self.text.is_empty() && !self.text.ends_with('\n') {
            self.push("\n");
        }
    }

    fn trim_end(&mut self) {
        while self.text.ends_with([' ', '\n']) {
            self.text.pop();
            self.text_chars -= 1;
        }
    }

    fn flush(&mut self) {
        self.trim_end();
        if !self.text.is_empty() {
            let styled = StyledText { text: std::mem::take(&mut self.text), spans: merge_spans(&self.spans, self.text_chars) };
            self.out.push(match *self.kinds.last().unwrap() {
                Kind::Paragraph => ContentBlock::Paragraph(styled),
                Kind::Heading(level) => ContentBlock::Heading { level, text: styled },
            });
        }
        self.text.clear();
        self.text_chars = 0;
        self.spans.clear();
        self.pending_prefix = None;
    }
}

/// Clips spans to `len`, merges touching spans of one style, and sorts by (start, style).
fn merge_spans(spans: &[StyleSpan], len: usize) -> Vec<StyleSpan> {
    let mut clipped: Vec<StyleSpan> = spans
        .iter()
        .filter_map(|s| {
            let end = s.end.min(len);
            (s.start < end).then_some(StyleSpan { end, ..s.clone() })
        })
        .collect();
    clipped.sort_by_key(|s| (s.style as u8, s.start));
    let mut merged: Vec<StyleSpan> = Vec::new();
    for s in clipped {
        match merged.last_mut() {
            Some(last) if last.style == s.style && s.start <= last.end => last.end = last.end.max(s.end),
            _ => merged.push(s),
        }
    }
    merged.sort_by_key(|s| (s.start, s.style as u8));
    merged
}
