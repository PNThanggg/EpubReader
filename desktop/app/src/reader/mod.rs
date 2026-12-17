//! The reading screen: state, pagination cache, navigation.
pub mod chrome;
pub mod measure;
pub mod settings_panel;
pub mod toc;
pub mod view;

use egui::{Galley, Rect, TextureHandle, Vec2};
use epub_core::archive::EpubArchive;
use epub_core::chapter::load_chapter;
use epub_core::error::EpubError;
use epub_core::library::{Library, Progress};
use epub_core::model::{BookStructure, ContentBlock};
use epub_core::paginate::{PaginatedChapter, paginate};
use epub_core::parser::parse_structure;
use epub_core::progress::{chapter_weights, percent};
use epub_core::settings::{ReaderFont, ReaderSettings};
use measure::{EguiMeasurer, block_spacing};
use std::cell::RefCell;
use std::collections::HashMap;
use std::sync::Arc;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum ReaderSheet {
    Toc,
    Settings,
}

/// A chapter split into pages plus the galleys its text fragments are cut from. Only their layout
/// (`job`, row geometry) is reused across frames; drawing re-lays the job out (see `view`).
pub struct LaidOutChapter {
    pub pages: PaginatedChapter,
    pub galleys: Vec<Option<Arc<Galley>>>,
}

/// Everything that changes page boundaries. Theme is not here: galleys are painted in any colour.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct LayoutKey {
    pub width: u32,
    pub height: u32,
    pub font: ReaderFont,
    pub font_size: u32,
    pub line_height_tenths: u32,
    /// Display scale × 100: glyph positions are snapped to physical pixels, so wrapping differs
    /// between a 1× and a 2× screen.
    pub scale_percent: u32,
}

impl LayoutKey {
    pub fn new(column: Rect, s: &ReaderSettings, pixels_per_point: f32) -> Self {
        Self {
            width: column.width().round() as u32,
            height: column.height().round() as u32,
            font: s.font,
            font_size: s.font_size,
            line_height_tenths: (s.line_height * 10.0).round() as u32,
            scale_percent: (pixels_per_point * 100.0).round() as u32,
        }
    }
}

pub struct ReaderState {
    pub book_id: String,
    archive: EpubArchive,
    pub structure: BookStructure,
    weights: Vec<u64>,
    pub chapter: usize,
    pub page: usize,
    /// Reading position inside `chapter` (char offset). Only moves when the reader turns a page or
    /// jumps, never on re-layout, so repeated resizes and font changes cannot drift it.
    pub offset: usize,
    cache: HashMap<usize, LaidOutChapter>,
    key: Option<LayoutKey>,
    images: HashMap<String, Option<(TextureHandle, Vec2)>>,
    pub chrome_visible: bool,
    pub sheet: Option<ReaderSheet>,
    pub wheel_acc: f32,
    pub last_wheel_turn: f64,
    pub dirty_since: Option<f64>,
    /// Chapter under the slider thumb while it is being dragged.
    pub slider_preview: Option<usize>,
    /// Scroll the TOC to the current chapter on its next frame.
    pub toc_scroll_pending: bool,
}

impl ReaderState {
    pub fn open(lib: &mut Library, id: &str) -> Result<Self, EpubError> {
        let path = lib.book_path(id);
        let mut archive = EpubArchive::open(&path)?;
        let title = lib.get(id).map(|b| b.title.clone()).unwrap_or_default();
        let structure = parse_structure(&mut archive, &title)?;
        let progress = lib.get(id).and_then(|b| b.progress.clone()).unwrap_or_default();
        lib.mark_opened(id);
        let chapter = progress.chapter.min(structure.chapters.len() - 1);
        Ok(Self {
            book_id: id.to_string(),
            archive,
            weights: chapter_weights(&structure),
            structure,
            chapter,
            page: 0,
            offset: if chapter == progress.chapter { progress.char_offset } else { 0 },
            cache: HashMap::new(),
            key: None,
            images: HashMap::new(),
            chrome_visible: false,
            sheet: None,
            wheel_acc: 0.0,
            last_wheel_turn: 0.0,
            dirty_since: None,
            slider_preview: None,
            toc_scroll_pending: false,
        })
    }

    pub fn chapter_count(&self) -> usize {
        self.structure.chapters.len()
    }

    pub fn chapter_title(&self, c: usize) -> &str {
        &self.structure.chapters[c].title
    }

    pub fn current(&self) -> Option<&LaidOutChapter> {
        self.cache.get(&self.chapter)
    }

    pub fn image(&self, path: &str) -> Option<&(TextureHandle, Vec2)> {
        self.images.get(path).and_then(Option::as_ref)
    }

    pub fn percent(&self) -> f32 {
        let len = self.current().map(|c| c.pages.text_length).unwrap_or(1);
        percent(&self.weights, self.chapter, self.offset, len)
    }

    pub fn progress(&self) -> Progress {
        Progress { chapter: self.chapter, char_offset: self.offset, percent: self.percent() }
    }

    /// Makes sure the current chapter is laid out for `key`. A new key drops the cache and re-finds
    /// the page holding `offset`.
    pub fn ensure_layout(&mut self, ctx: &egui::Context, key: LayoutKey, settings: &ReaderSettings) {
        if self.key != Some(key) {
            self.cache.clear();
            self.key = Some(key);
        }
        if !self.cache.contains_key(&self.chapter) {
            self.lay_out(ctx, self.chapter, settings);
        }
        if let Some(c) = self.cache.get(&self.chapter) {
            self.page = c.pages.page_index_for_offset(self.offset);
        }
    }

    /// Lays out one missing neighbour (chapter ± 1) per call and trims the cache to current ± 2.
    /// Returns true if it did work.
    pub fn prefetch(&mut self, ctx: &egui::Context, settings: &ReaderSettings) -> bool {
        let c = self.chapter;
        self.cache.retain(|k, _| k.abs_diff(c) <= 2);
        for n in [c + 1, c.wrapping_sub(1)] {
            if n < self.chapter_count() && !self.cache.contains_key(&n) {
                self.lay_out(ctx, n, settings);
                return true;
            }
        }
        false
    }

    fn lay_out(&mut self, ctx: &egui::Context, chapter: usize, settings: &ReaderSettings) {
        let Some(key) = self.key else { return };
        let blocks = load_chapter(&mut self.archive, &self.structure, chapter);
        self.load_images(ctx, &blocks);
        let sizes: HashMap<String, Vec2> =
            self.images.iter().filter_map(|(k, v)| v.as_ref().map(|(_, s)| (k.clone(), *s))).collect();
        let m = EguiMeasurer {
            ctx,
            width: key.width as f32,
            page_height: key.height as f32,
            settings,
            image_sizes: &sizes,
            galleys: RefCell::new(vec![None; blocks.len()]),
        };
        let pages = paginate(chapter, blocks, &m, key.height as f32, block_spacing(settings));
        let galleys = m.galleys.into_inner();
        self.cache.insert(chapter, LaidOutChapter { pages, galleys });
    }

    fn load_images(&mut self, ctx: &egui::Context, blocks: &[ContentBlock]) {
        for b in blocks {
            let ContentBlock::Image(path) = b else { continue };
            if self.images.contains_key(path) {
                continue;
            }
            let loaded = self.archive.read(path).and_then(|bytes| image::load_from_memory(&bytes).ok()).map(|img| {
                let rgba = img.to_rgba8();
                let size = [rgba.width() as usize, rgba.height() as usize];
                let tex = ctx.load_texture(path.clone(), egui::ColorImage::from_rgba_unmultiplied(size, rgba.as_raw()), egui::TextureOptions::LINEAR);
                (tex, Vec2::new(size[0] as f32, size[1] as f32))
            });
            self.images.insert(path.clone(), loaded);
        }
    }

    fn settle(&mut self, now: f64) {
        if let Some(c) = self.cache.get(&self.chapter) {
            self.offset = c.pages.offset_for_settled_page(self.page, self.offset);
        }
        self.dirty_since = Some(now);
    }

    fn go_to(&mut self, ctx: &egui::Context, settings: &ReaderSettings, chapter: usize, last_page: bool, now: f64) {
        self.chapter = chapter;
        if !self.cache.contains_key(&chapter) {
            self.lay_out(ctx, chapter, settings);
        }
        let pages = self.cache.get(&chapter).map(|c| c.pages.pages.len()).unwrap_or(1);
        self.page = if last_page { pages - 1 } else { 0 };
        self.offset = self.cache.get(&chapter).map(|c| c.pages.pages[self.page].start_offset).unwrap_or(0);
        self.settle(now);
    }

    pub fn next_page(&mut self, ctx: &egui::Context, settings: &ReaderSettings, now: f64) {
        let pages = self.current().map(|c| c.pages.pages.len()).unwrap_or(1);
        if self.page + 1 < pages {
            self.page += 1;
            self.offset = self.current().unwrap().pages.pages[self.page].start_offset;
            self.settle(now);
        } else if self.chapter + 1 < self.chapter_count() {
            self.go_to(ctx, settings, self.chapter + 1, false, now);
        }
    }

    pub fn prev_page(&mut self, ctx: &egui::Context, settings: &ReaderSettings, now: f64) {
        if self.page > 0 {
            self.page -= 1;
            self.offset = self.current().unwrap().pages.pages[self.page].start_offset;
            self.settle(now);
        } else if self.chapter > 0 {
            self.go_to(ctx, settings, self.chapter - 1, true, now);
        }
    }

    pub fn jump_to_chapter(&mut self, ctx: &egui::Context, settings: &ReaderSettings, chapter: usize, now: f64) {
        if chapter < self.chapter_count() {
            self.go_to(ctx, settings, chapter, false, now);
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use egui::{pos2, vec2};

    #[test]
    fn layout_key_changes_with_display_scale() {
        let col = Rect::from_min_size(pos2(0.0, 0.0), vec2(600.0, 700.0));
        let s = ReaderSettings::default();
        assert_ne!(LayoutKey::new(col, &s, 2.0), LayoutKey::new(col, &s, 1.0));
        assert_eq!(LayoutKey::new(col, &s, 1.5), LayoutKey::new(col, &s, 1.5));
    }
}
