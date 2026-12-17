use crate::archive::EpubArchive;
use crate::error::EpubError;
use crate::model::{BookStructure, ChapterRef, SpineItem};
use crate::paths::resolve;
use roxmltree::{Document, Node, ParsingOptions};
use std::collections::HashMap;
use std::path::Path;

struct ManifestItem {
    id: String,
    path: String,
    media_type: String,
    properties: String,
}

struct TocEntry {
    title: String,
    path: String,
    anchor: Option<String>,
}

pub fn parse_book(path: &Path) -> Result<BookStructure, EpubError> {
    let mut archive = EpubArchive::open(path)?;
    let stem = path.file_stem().map(|s| s.to_string_lossy().into_owned()).unwrap_or_default();
    parse_structure(&mut archive, &stem)
}

pub fn parse_structure(archive: &mut EpubArchive, fallback_title: &str) -> Result<BookStructure, EpubError> {
    let container = archive.read_string("META-INF/container.xml").ok_or(EpubError::MissingContainer)?;
    let opf_path = with_xml(&container, |doc| {
        doc.descendants()
            .find(|n| n.has_tag_name_local("rootfile"))
            .and_then(|n| n.attribute("full-path"))
            .filter(|p| !p.trim().is_empty())
            .map(str::to_string)
    })
    .flatten()
    .ok_or(EpubError::NoRootfile)?;
    let opf_text = archive.read_string(&opf_path).ok_or_else(|| EpubError::MissingOpf(opf_path.clone()))?;

    struct Opf {
        manifest: Vec<ManifestItem>,
        spine_ids: Vec<String>,
        toc_id: Option<String>,
        title: Option<String>,
        author: Option<String>,
        cover_meta: Option<String>,
    }
    let opf = with_xml(&opf_text, |doc| {
        let child_of = |parent: &str, child: &'static str| -> Vec<Node> {
            doc.descendants()
                .filter(|n| n.has_tag_name_local(parent))
                .flat_map(|p| p.children().filter(move |c| c.has_tag_name_local(child)))
                .collect()
        };
        let manifest = child_of("manifest", "item")
            .into_iter()
            .map(|n| ManifestItem {
                id: n.attribute("id").unwrap_or("").to_string(),
                path: resolve(&opf_path, n.attribute("href").unwrap_or("")).0,
                media_type: n.attribute("media-type").unwrap_or("").to_string(),
                properties: n.attribute("properties").unwrap_or("").to_string(),
            })
            .collect();
        let spine_ids = child_of("spine", "itemref")
            .into_iter()
            .filter_map(|n| n.attribute("idref").map(str::to_string))
            .collect();
        let toc_id = doc
            .descendants()
            .find(|n| n.has_tag_name_local("spine"))
            .and_then(|n| n.attribute("toc"))
            .map(str::to_string);
        let meta_text = |name: &'static str| {
            child_of("metadata", name).first().map(|n| normalize_ws(&text_of(*n))).filter(|t| !t.is_empty())
        };
        let cover_meta = child_of("metadata", "meta")
            .into_iter()
            .find(|n| n.attribute("name") == Some("cover"))
            .and_then(|n| n.attribute("content").map(str::to_string));
        Opf { manifest, spine_ids, toc_id, title: meta_text("title"), author: meta_text("creator"), cover_meta }
    })
    .ok_or_else(|| EpubError::MissingOpf(opf_path.clone()))?;

    let by_id: HashMap<&str, &ManifestItem> = opf.manifest.iter().map(|m| (m.id.as_str(), m)).collect();
    let spine: Vec<SpineItem> = opf
        .spine_ids
        .iter()
        .filter_map(|id| {
            let item = by_id.get(id.as_str())?;
            let size = archive.size_of(&item.path)?;
            Some(SpineItem { path: item.path.clone(), size_bytes: size })
        })
        .collect();
    if spine.is_empty() {
        return Err(EpubError::EmptySpine);
    }
    let title = opf.title.clone().unwrap_or_else(|| fallback_title.to_string());
    let toc = read_nav(archive, &opf.manifest)
        .or_else(|| read_ncx(archive, opf.toc_id.as_deref(), &opf.manifest, &by_id))
        .unwrap_or_default();
    let cover_path = find_cover(opf.cover_meta.as_deref(), &opf.manifest, &by_id);
    let chapters = build_chapters(&toc, &spine, &title);
    Ok(BookStructure { title, author: opf.author.clone(), cover_path, spine, chapters })
}

trait LocalName {
    fn has_tag_name_local(&self, name: &str) -> bool;
}

impl LocalName for Node<'_, '_> {
    fn has_tag_name_local(&self, name: &str) -> bool {
        self.is_element() && self.tag_name().name().eq_ignore_ascii_case(name)
    }
}

/// Parses `text` as XML (tolerating a BOM, DTDs and `&nbsp;`) and runs `f` on it.
fn with_xml<T>(text: &str, f: impl FnOnce(&Document) -> T) -> Option<T> {
    let text = text.trim_start_matches('\u{feff}').trim_start();
    let opts = || ParsingOptions { allow_dtd: true, ..ParsingOptions::default() };
    match Document::parse_with_options(text, opts()) {
        Ok(doc) => Some(f(&doc)),
        Err(_) => {
            let patched = html_entities_to_numeric(text);
            Document::parse_with_options(&patched, opts()).ok().map(|d| f(&d))
        }
    }
}

/// Rewrites HTML named entities (`&rsquo;`, `&nbsp;`, …), which XML doesn't know, as numeric
/// references; unknown names become literal text. The five XML entities are left alone.
fn html_entities_to_numeric(text: &str) -> String {
    let mut out = String::with_capacity(text.len());
    let mut rest = text;
    while let Some(amp) = rest.find('&') {
        out.push_str(&rest[..amp]);
        let after = &rest[amp + 1..];
        let name_len = after.find(|c: char| !c.is_ascii_alphanumeric()).unwrap_or(after.len());
        let name = &after[..name_len];
        if name_len == 0 || !after[name_len..].starts_with(';') || name.starts_with(|c: char| c.is_ascii_digit()) {
            // `&#…;`, a bare `&`, or something odd: leave it for the XML parser to judge.
            out.push('&');
            rest = after;
            continue;
        }
        match name {
            "amp" | "lt" | "gt" | "quot" | "apos" => {
                out.push('&');
                out.push_str(name);
                out.push(';');
            }
            _ => match decode_html_entity(name) {
                Some(decoded) => decoded.chars().for_each(|c| out.push_str(&format!("&#{};", c as u32))),
                None => {
                    out.push_str("&amp;");
                    out.push_str(name);
                    out.push(';');
                }
            },
        }
        rest = &after[name_len + 1..];
    }
    out.push_str(rest);
    out
}

/// The text an HTML named entity stands for, using the HTML5 parser's table.
fn decode_html_entity(name: &str) -> Option<String> {
    let entity = format!("&{name};");
    let frag = scraper::Html::parse_fragment(&entity);
    let decoded: String = frag.root_element().text().collect();
    (decoded != entity && !decoded.is_empty()).then_some(decoded)
}

fn text_of(n: Node) -> String {
    n.descendants().filter(|d| d.is_text()).filter_map(|d| d.text()).collect()
}

/// Collapses ASCII whitespace runs to one space and trims (like Jsoup `text()`; NBSP is kept).
pub(crate) fn normalize_ws(s: &str) -> String {
    s.split(|c: char| c.is_ascii_whitespace()).filter(|p| !p.is_empty()).collect::<Vec<_>>().join(" ")
}

fn read_nav(archive: &mut EpubArchive, manifest: &[ManifestItem]) -> Option<Vec<TocEntry>> {
    let item = manifest.iter().find(|m| m.properties.split(' ').any(|p| p == "nav"))?;
    let text = archive.read_string(&item.path)?;
    let html = scraper::Html::parse_document(&text);
    let nav_sel = scraper::Selector::parse("nav").unwrap();
    let a_sel = scraper::Selector::parse("a[href]").unwrap();
    let navs: Vec<_> = html.select(&nav_sel).collect();
    let nav = navs.iter().find(|n| n.value().attr("epub:type") == Some("toc")).or(navs.first())?;
    let entries: Vec<TocEntry> = nav
        .select(&a_sel)
        .map(|a| {
            let (path, anchor) = resolve(&item.path, a.value().attr("href").unwrap_or(""));
            TocEntry { title: normalize_ws(&a.text().collect::<String>()), path, anchor }
        })
        .collect();
    (!entries.is_empty()).then_some(entries)
}

fn read_ncx(
    archive: &mut EpubArchive,
    toc_id: Option<&str>,
    manifest: &[ManifestItem],
    by_id: &HashMap<&str, &ManifestItem>,
) -> Option<Vec<TocEntry>> {
    let item = toc_id
        .and_then(|id| by_id.get(id).copied())
        .or_else(|| manifest.iter().find(|m| m.media_type == "application/x-dtbncx+xml"))?;
    let text = archive.read_string(&item.path)?;
    let entries = with_xml(&text, |doc| {
        doc.descendants()
            .filter(|n| n.has_tag_name_local("navPoint"))
            .filter_map(|point| {
                let src = point.children().find(|c| c.has_tag_name_local("content"))?.attribute("src")?;
                let label = point
                    .children()
                    .find(|c| c.has_tag_name_local("navLabel"))
                    .and_then(|l| l.children().find(|c| c.has_tag_name_local("text")))
                    .map(|t| normalize_ws(&text_of(t)))
                    .unwrap_or_default();
                let (path, anchor) = resolve(&item.path, src);
                Some(TocEntry { title: label, path, anchor })
            })
            .collect::<Vec<_>>()
    })?;
    (!entries.is_empty()).then_some(entries)
}

fn build_chapters(toc: &[TocEntry], spine: &[SpineItem], book_title: &str) -> Vec<ChapterRef> {
    let index: HashMap<&str, usize> = spine.iter().enumerate().map(|(i, s)| (s.path.as_str(), i)).collect();
    let mut kept: Vec<ChapterRef> = Vec::new();
    for e in toc {
        let Some(&i) = index.get(e.path.as_str()) else { continue };
        let after = match kept.last() {
            None => true,
            Some(prev) => {
                i > prev.start_spine
                    || (i == prev.start_spine && e.anchor.is_some() && e.anchor != prev.start_anchor)
            }
        };
        if after {
            kept.push(ChapterRef { title: e.title.clone(), start_spine: i, start_anchor: e.anchor.clone() });
        }
    }
    if kept.is_empty() {
        return (0..spine.len())
            .map(|i| ChapterRef { title: format!("Chương {}", i + 1), start_spine: i, start_anchor: None })
            .collect();
    }
    if kept[0].start_spine != 0 || kept[0].start_anchor.is_some() {
        kept.insert(0, ChapterRef { title: book_title.to_string(), start_spine: 0, start_anchor: None });
    }
    kept
}

fn find_cover(meta_id: Option<&str>, manifest: &[ManifestItem], by_id: &HashMap<&str, &ManifestItem>) -> Option<String> {
    if let Some(item) = meta_id.and_then(|id| by_id.get(id)) {
        return Some(item.path.clone());
    }
    if let Some(item) = manifest.iter().find(|m| m.properties.split(' ').any(|p| p == "cover-image")) {
        return Some(item.path.clone());
    }
    manifest
        .iter()
        .find(|m| {
            m.media_type.starts_with("image/")
                && (m.id.to_lowercase().contains("cover") || m.path.to_lowercase().contains("cover"))
        })
        .map(|m| m.path.clone())
}
