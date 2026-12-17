//! Draws the current page and turns input into page turns.
use super::measure::{EguiMeasurer, block_spacing};
use super::{LayoutKey, ReaderState};
use crate::fonts;
use crate::ink::paper::paper_background;
use crate::theme::{ReaderColors, reader_colors};
use egui::{Align, Align2, Key, Rect, Sense, Stroke, Ui, pos2, vec2};
use epub_core::paginate::Fragment;
use epub_core::settings::ReaderSettings;

pub const MAX_COLUMN: f32 = 720.0;
const PAD_Y: f32 = 24.0;
const STATUS_GAP: f32 = 10.0;
const STATUS_SIZE: f32 = 12.0;

pub enum ReaderAction {
    None,
    Back,
}

const MIN_MARGIN: u32 = ReaderSettings::MARGIN_MIN;

/// The reading column (text area only, status lines excluded) inside `full`.
pub fn column_rect(ctx: &egui::Context, full: Rect, s: &ReaderSettings) -> (Rect, f32) {
    let status_h = ctx.fonts_mut(|f| f.row_height(&fonts::named(fonts::SERIF, STATUS_SIZE)));
    // The margin is taken inside the widest frame (column cap + the smallest margin on each side),
    // so it changes the line length at any window width, not only in narrow windows.
    let frame = full.width().min(MAX_COLUMN + 2.0 * MIN_MARGIN as f32);
    let width = (frame - 2.0 * s.margin as f32).max(120.0);
    let left = (full.center().x - width / 2.0).round();
    let top = full.top() + PAD_Y + status_h + STATUS_GAP;
    let bottom = full.bottom() - PAD_Y - status_h - STATUS_GAP;
    (Rect::from_min_max(pos2(left, top), pos2(left + width, bottom.max(top + 100.0))), status_h)
}

pub fn show(r: &mut ReaderState, ui: &mut Ui, s: &mut ReaderSettings) -> ReaderAction {
    let ctx = ui.ctx().clone();
    let now = ctx.input(|i| i.time);
    let full = ui.max_rect();
    let colors = reader_colors(s.theme);
    paper_background(ui.painter(), full, colors.background, colors.grain);

    let (column, status_h) = column_rect(&ctx, full, s);
    r.ensure_layout(&ctx, LayoutKey::new(column, s, ctx.pixels_per_point()), s);

    let mut action = ReaderAction::None;
    // Page input, only when no panel is open.
    let resp = ui.interact(full, ui.scope_id().with("reader-page"), Sense::click());
    if r.sheet.is_none() {
        let (next, prev, esc, scroll) = ctx.input(|i| {
            let shift = i.modifiers.shift;
            (
                i.key_pressed(Key::ArrowRight) || i.key_pressed(Key::PageDown) || (i.key_pressed(Key::Space) && !shift),
                i.key_pressed(Key::ArrowLeft) || i.key_pressed(Key::PageUp) || (i.key_pressed(Key::Space) && shift),
                i.key_pressed(Key::Escape),
                i.events
                    .iter()
                    .map(|e| match e {
                        egui::Event::MouseWheel { unit, delta, .. } => match unit {
                            egui::MouseWheelUnit::Point => delta.y,
                            egui::MouseWheelUnit::Line => delta.y * 40.0,
                            egui::MouseWheelUnit::Page => delta.y * 800.0,
                        },
                        _ => 0.0,
                    })
                    .sum::<f32>(),
            )
        });
        if next {
            r.next_page(&ctx, s, now);
        }
        if prev {
            r.prev_page(&ctx, s, now);
        }
        if esc {
            action = ReaderAction::Back;
        }
        if scroll != 0.0 && resp.hovered() {
            r.wheel_acc -= scroll;
            if r.wheel_acc.abs() >= 40.0 && now - r.last_wheel_turn > 0.35 {
                if r.wheel_acc > 0.0 {
                    r.next_page(&ctx, s, now);
                } else {
                    r.prev_page(&ctx, s, now);
                }
                r.wheel_acc = 0.0;
                r.last_wheel_turn = now;
            }
        }
        if resp.clicked()
            && let Some(p) = resp.interact_pointer_pos()
        {
            let x = (p.x - full.left()) / full.width();
            if x < 1.0 / 3.0 {
                r.prev_page(&ctx, s, now);
            } else if x > 2.0 / 3.0 {
                r.next_page(&ctx, s, now);
            } else {
                r.chrome_visible = !r.chrome_visible;
            }
        }
    } else if ctx.input(|i| i.key_pressed(Key::Escape)) || resp.clicked() {
        r.sheet = None;
    }
    r.ensure_layout(&ctx, LayoutKey::new(column, s, ctx.pixels_per_point()), s);

    draw_page(r, ui, column, s, &colors);
    draw_status(r, ui, full, column, status_h, &colors);

    let before = *s;
    if super::chrome::visible(r, &ctx, full) {
        let chrome = colors.chrome;
        let top = full.top() + super::chrome::TOP_H;
        let bottom = full.bottom() - super::chrome::BOTTOM_H;
        let between = Rect::from_min_max(pos2(full.left(), top), pos2(full.right(), bottom));
        match r.sheet {
            Some(super::ReaderSheet::Toc) => super::toc::show(r, ui, between, &chrome, s),
            Some(super::ReaderSheet::Settings) => super::settings_panel::show(r, ui, between, s, &chrome),
            None => {}
        }
        if super::chrome::show(r, ui, full, s, &chrome) {
            action = ReaderAction::Back;
        }
    }
    if *s != before {
        ctx.request_repaint();
    }

    if r.prefetch(&ctx, s) {
        ctx.request_repaint();
    }
    action
}

fn draw_page(r: &ReaderState, ui: &Ui, column: Rect, s: &ReaderSettings, colors: &ReaderColors) {
    let Some(ch) = r.current() else { return };
    let painter = ui.painter();
    let page = &ch.pages.pages[r.page.min(ch.pages.pages.len() - 1)];
    if ch.pages.blocks.is_empty() {
        let title = r.chapter_title(r.chapter);
        let size = s.font_size as f32 * super::measure::HEADING_SCALE;
        painter.text(pos2(column.center().x, column.top()), Align2::CENTER_TOP, title, fonts::named(fonts::SERIF_BOLD, size), colors.text);
        painter.text(pos2(column.center().x, column.top() + size * 2.5), Align2::CENTER_TOP, "(Chương trống)", fonts::named(fonts::SERIF_ITALIC, s.font_size as f32), colors.secondary);
        return;
    }
    let spacing = block_spacing(s);
    let mut y = column.top();
    for (i, frag) in page.fragments.iter().enumerate() {
        if i > 0 {
            y += spacing;
        }
        match frag {
            Fragment::Text { block, first_line, last_line } => {
                let Some(cached) = ch.galleys.get(*block).and_then(Option::as_ref) else { continue };
                // Re-layout through egui's galley cache: a galley kept from an earlier frame can point
                // at stale font-atlas UVs once the atlas has been rebuilt.
                let galley = ui.ctx().fonts_mut(|f| f.layout_job((*cached.job).clone()));
                let Some((top, bottom)) = row_span(&galley, *first_line, *last_line) else { continue };
                let x = if galley.job.halign == Align::Center {
                    column.center().x
                } else {
                    column.left()
                };
                let clip = Rect::from_min_max(pos2(column.left() - 40.0, y), pos2(column.right() + 40.0, y + (bottom - top)));
                painter.with_clip_rect(clip).galley(pos2(x, y - top), galley, colors.text);
                y += bottom - top;
            }
            Fragment::Image { block, height } => {
                if let epub_core::model::ContentBlock::Image(path) = &ch.pages.blocks[*block]
                    && let Some((tex, size)) = r.image(path)
                {
                    let shown = EguiMeasurer::image_display(*size, column.width(), column.height());
                    let w = shown.x * (*height / shown.y.max(1.0));
                    let rect = Rect::from_min_size(pos2(column.center().x - w / 2.0, y), vec2(w, *height));
                    painter.image(tex.id(), rect, Rect::from_min_max(pos2(0.0, 0.0), pos2(1.0, 1.0)), egui::Color32::WHITE);
                }
                y += height;
            }
            Fragment::Separator { block } => {
                let h = ch.pages.measured[*block].height();
                if h > 0.0 {
                    let cy = y + h / 2.0;
                    let half = column.width() * 0.15;
                    painter.line_segment([pos2(column.center().x - half, cy), pos2(column.center().x + half, cy)], Stroke::new(1.0, colors.secondary));
                }
                y += h;
            }
        }
    }
}

/// Top of row `first` and bottom of row `last`, or None if the galley has fewer rows.
fn row_span(galley: &egui::Galley, first: usize, last: usize) -> Option<(f32, f32)> {
    Some((galley.rows.get(first)?.min_y(), galley.rows.get(last)?.max_y()))
}

fn draw_status(r: &ReaderState, ui: &Ui, full: Rect, column: Rect, status_h: f32, colors: &ReaderColors) {
    let painter = ui.painter();
    let font = fonts::named(fonts::SERIF, STATUS_SIZE);
    let top_y = full.top() + PAD_Y;
    let bottom_y = full.bottom() - PAD_Y - status_h;
    let title = r.chapter_title(r.chapter);
    let mut job = egui::text::LayoutJob::simple_singleline(title.to_string(), font.clone(), colors.secondary);
    job.wrap = egui::text::TextWrapping::truncate_at_width(column.width());
    let g = ui.ctx().fonts_mut(|f| f.layout_job(job));
    painter.galley(pos2(column.left(), top_y), g, colors.secondary);
    let pages = r.current().map(|c| c.pages.pages.len()).unwrap_or(1);
    painter.text(pos2(column.left(), bottom_y), Align2::LEFT_TOP, format!("{} / {}", r.page + 1, pages), font.clone(), colors.secondary);
    painter.text(pos2(column.right(), bottom_y), Align2::RIGHT_TOP, format!("{:.1}%", r.percent()), font, colors.secondary);
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn margin_narrows_the_column_in_a_wide_window() {
        let ctx = egui::Context::default();
        let full = Rect::from_min_size(pos2(0.0, 0.0), egui::vec2(1100.0, 800.0));
        let narrow = ReaderSettings { margin: 40, ..ReaderSettings::default() };
        let wide = ReaderSettings { margin: 8, ..ReaderSettings::default() };
        let mut out = ctx.run_ui(egui::RawInput::default(), |_| {});
        out.textures_delta.clear();
        let (a, _) = column_rect(&ctx, full, &narrow);
        let (b, _) = column_rect(&ctx, full, &wide);
        assert!(b.width() - a.width() >= 60.0, "{} vs {}", a.width(), b.width());
        assert!(b.width() <= MAX_COLUMN);
    }

    #[test]
    fn row_span_is_none_when_rows_are_missing() {
        let ctx = egui::Context::default();
        let mut out = ctx.run_ui(egui::RawInput::default(), |ui| {
            let g = ui.ctx().fonts_mut(|f| f.layout_job(egui::text::LayoutJob::simple("a".into(), egui::FontId::proportional(14.0), egui::Color32::WHITE, 100.0)));
            assert!(row_span(&g, 0, 0).is_some());
            assert!(row_span(&g, 0, 3).is_none());
            assert!(row_span(&g, 5, 5).is_none());
        });
        out.textures_delta.clear();
    }
}
