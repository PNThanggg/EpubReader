//! Measures blocks with egui's text layout so the core paginator can split them into pages.
use crate::fonts;
use egui::text::{LayoutJob, TextFormat};
use egui::{Align, Color32, FontId, Galley, Stroke, Vec2};
use epub_core::model::{ContentBlock, InlineStyle, StyledText};
use epub_core::paginate::{BlockMeasurer, Measured, TextLines};
use epub_core::settings::{ReaderFont, ReaderSettings};
use std::cell::RefCell;
use std::collections::HashMap;
use std::sync::Arc;

pub const HEADING_SCALE: f32 = 1.3;

/// Gap between blocks: 0.6 × font size (as on Android).
pub fn block_spacing(s: &ReaderSettings) -> f32 {
    (s.font_size as f32 * 0.6).round()
}

fn family(font: ReaderFont, bold: bool, italic: bool) -> &'static str {
    match (font, bold, italic) {
        (_, true, true) => fonts::SERIF_BOLD_ITALIC,
        (_, true, false) => fonts::SERIF_BOLD,
        (ReaderFont::NotoSerif, false, true) => fonts::SERIF_ITALIC,
        (ReaderFont::NotoSerif, false, false) => fonts::SERIF,
        (ReaderFont::Literata, false, true) => fonts::LITERATA_ITALIC,
        (ReaderFont::Literata, false, false) => fonts::LITERATA,
    }
}

/// A layout job for one text block. Colour is `PLACEHOLDER` so the galley can be painted in any
/// theme colour without re-layout.
pub fn layout_job(text: &StyledText, heading: bool, s: &ReaderSettings, width: f32) -> LayoutJob {
    let size = s.font_size as f32 * if heading { HEADING_SCALE } else { 1.0 };
    let line_height = (size * s.line_height).round();
    let mut job = LayoutJob { wrap: egui::text::TextWrapping::wrap_at_width(width), justify: !heading, ..Default::default() };
    if heading {
        job.halign = Align::Center;
    }
    // Cut the text at every span boundary (char indices), then style each piece.
    let chars: Vec<(usize, char)> = text.text.char_indices().collect();
    let n = chars.len();
    let mut cuts: Vec<usize> = vec![0, n];
    for sp in &text.spans {
        cuts.push(sp.start.min(n));
        cuts.push(sp.end.min(n));
    }
    cuts.sort_unstable();
    cuts.dedup();
    let byte_at = |ci: usize| if ci >= n { text.text.len() } else { chars[ci].0 };
    for w in cuts.windows(2) {
        let (a, b) = (w[0], w[1]);
        if a >= b {
            continue;
        }
        let active = |st: InlineStyle| text.spans.iter().any(|sp| sp.style == st && sp.start <= a && b <= sp.end);
        let bold = heading || active(InlineStyle::Bold);
        let italic = active(InlineStyle::Italic);
        let sup = active(InlineStyle::Superscript);
        let sub = active(InlineStyle::Subscript);
        let piece_size = if sup || sub { size * 0.7 } else { size };
        let mut format = TextFormat {
            font_id: FontId::new(piece_size, egui::FontFamily::Name(family(s.font, bold, italic).into())),
            color: Color32::PLACEHOLDER,
            line_height: Some(line_height),
            ..Default::default()
        };
        if active(InlineStyle::Underline) {
            format.underline = Stroke::new(1.0, Color32::PLACEHOLDER);
        }
        if sup {
            format.valign = Align::TOP;
        } else if sub {
            format.valign = Align::BOTTOM;
        }
        job.append(&text.text[byte_at(a)..byte_at(b)], 0.0, format);
    }
    job
}

/// Per-row geometry of `galley`, with char offsets into the job's text.
pub fn text_lines(galley: &Galley) -> TextLines {
    let mut t = TextLines::default();
    let mut start = 0;
    for row in &galley.rows {
        t.tops.push(row.min_y());
        t.bottoms.push(row.max_y());
        t.starts.push(start);
        t.ends.push(start + row.row.char_count_excluding_newline().0);
        start += row.char_count_including_newline().0;
    }
    t
}

pub struct EguiMeasurer<'a> {
    pub ctx: &'a egui::Context,
    pub width: f32,
    pub page_height: f32,
    pub settings: &'a ReaderSettings,
    /// Pixel size of each chapter image, by zip path (missing = image could not be decoded).
    pub image_sizes: &'a HashMap<String, Vec2>,
    pub galleys: RefCell<Vec<Option<Arc<Galley>>>>,
}

impl EguiMeasurer<'_> {
    /// Displayed size of an image: page width at most, never enlarged, never taller than a page.
    pub fn image_display(size: Vec2, width: f32, page_height: f32) -> Vec2 {
        let w = width.min(size.x);
        let mut shown = Vec2::new(w, size.y * w / size.x.max(1.0));
        if shown.y > page_height {
            shown *= page_height / shown.y;
        }
        shown
    }
}

impl BlockMeasurer for EguiMeasurer<'_> {
    fn measure(&self, index: usize, block: &ContentBlock) -> Measured {
        let text = match block {
            ContentBlock::Paragraph(t) => Some((t, false)),
            ContentBlock::Heading { text, .. } => Some((text, true)),
            _ => None,
        };
        if let Some((t, heading)) = text {
            let galley = self.ctx.fonts_mut(|f| f.layout_job(layout_job(t, heading, self.settings, self.width)));
            let lines = text_lines(&galley);
            let mut g = self.galleys.borrow_mut();
            if g.len() <= index {
                g.resize(index + 1, None);
            }
            g[index] = Some(galley);
            return Measured::Text(lines);
        }
        match block {
            ContentBlock::Image(path) => match self.image_sizes.get(path) {
                Some(size) => Measured::Image { height: Self::image_display(*size, self.width, self.page_height).y },
                None => Measured::Separator { height: 0.0 },
            },
            _ => Measured::Separator { height: (self.settings.font_size as f32 * 1.5).round() },
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use epub_core::model::StyleSpan;

    fn with_ctx(f: impl FnOnce(&egui::Context)) {
        let ctx = egui::Context::default();
        crate::fonts::install_fonts(&ctx);
        let mut f = Some(f);
        let mut out = ctx.run_ui(egui::RawInput::default(), |ui| {
            if let Some(f) = f.take() {
                f(ui.ctx())
            }
        });
        out.textures_delta.clear();
    }

    #[test]
    fn vietnamese_paragraph_wraps_into_contiguous_lines() {
        let text: String = "Đạo Lịch ngày mùng mười tháng chín, trời đổ mưa lất phất trên Càn Học Châu Giới. ".repeat(4);
        let n = text.chars().count();
        with_ctx(|ctx| {
            let s = ReaderSettings::default();
            let st = StyledText { text: text.clone(), spans: vec![StyleSpan { start: 0, end: 3, style: InlineStyle::Bold }] };
            let galley = ctx.fonts_mut(|f| f.layout_job(layout_job(&st, false, &s, 200.0)));
            let l = text_lines(&galley);
            assert!(l.tops.len() >= 3, "only {} lines", l.tops.len());
            assert_eq!(l.starts[0], 0);
            for i in 1..l.tops.len() {
                assert!(l.starts[i] >= l.ends[i - 1], "line {i} starts before previous ends");
                assert!((l.tops[i] - l.bottoms[i - 1]).abs() < 0.5, "gap between lines {i}");
            }
            assert!(*l.ends.last().unwrap() <= n && *l.ends.last().unwrap() >= n - 1);
            let line_h = (18.0f32 * 1.5).round();
            assert!((l.bottoms[0] - l.tops[0] - line_h).abs() < 0.5);
        });
    }

    #[test]
    fn measurer_records_galley_and_sizes_images() {
        with_ctx(|ctx| {
            let s = ReaderSettings::default();
            let mut sizes = HashMap::new();
            sizes.insert("big.jpg".to_string(), Vec2::new(1000.0, 3000.0));
            let m = EguiMeasurer { ctx, width: 400.0, page_height: 600.0, settings: &s, image_sizes: &sizes, galleys: RefCell::new(vec![]) };
            let p = ContentBlock::Paragraph(StyledText { text: "xin chào".into(), spans: vec![] });
            assert!(matches!(m.measure(2, &p), Measured::Text(_)));
            assert!(m.galleys.borrow()[2].is_some());
            assert_eq!(m.measure(0, &ContentBlock::Image("big.jpg".into())), Measured::Image { height: 600.0 });
            assert_eq!(m.measure(0, &ContentBlock::Image("gone.jpg".into())), Measured::Separator { height: 0.0 });
            assert_eq!(m.measure(0, &ContentBlock::Separator), Measured::Separator { height: 27.0 });
        });
    }
}
