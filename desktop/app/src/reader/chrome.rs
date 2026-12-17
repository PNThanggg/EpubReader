//! Top and bottom bars over the page: back, chapter title, TOC, settings, theme, chapter slider.
use super::{ReaderSheet, ReaderState};
use crate::fonts;
use crate::ink::seal::seal;
use crate::theme::InkPalette;
use egui::{Align, Align2, Layout, Rect, RichText, Sense, Stroke, Ui, pos2, vec2};
use epub_core::settings::{ReaderSettings, ReaderTheme};

pub const TOP_H: f32 = 48.0;
pub const BOTTOM_H: f32 = 64.0;

pub fn theme_name(t: ReaderTheme) -> &'static str {
    match t {
        ReaderTheme::Paper => "Giấy",
        ReaderTheme::Tea => "Trà",
        ReaderTheme::InkNight => "Đêm Mực",
    }
}

fn next_theme(t: ReaderTheme) -> ReaderTheme {
    match t {
        ReaderTheme::Paper => ReaderTheme::Tea,
        ReaderTheme::Tea => ReaderTheme::InkNight,
        ReaderTheme::InkNight => ReaderTheme::Paper,
    }
}

/// True when the bars should show: toggled on, a panel is open, or the pointer is in a bar band.
pub fn visible(r: &ReaderState, ctx: &egui::Context, full: Rect) -> bool {
    let in_band = ctx
        .pointer_hover_pos()
        .is_some_and(|p| full.contains(p) && (p.y < full.top() + TOP_H || p.y > full.bottom() - BOTTOM_H));
    r.chrome_visible || r.sheet.is_some() || in_band || r.slider_preview.is_some()
}

fn bar_frame(ui: &Ui, rect: Rect, p: &InkPalette, border_top: bool) {
    ui.painter().rect_filled(rect, 0.0, p.panel.gamma_multiply(0.94));
    let y = if border_top { rect.top() } else { rect.bottom() };
    ui.painter().line_segment([pos2(rect.left(), y), pos2(rect.right(), y)], Stroke::new(1.0, p.panel_border));
}

/// Draws both bars; returns true if "back" was pressed.
pub fn show(r: &mut ReaderState, ui: &mut Ui, full: Rect, s: &mut ReaderSettings, p: &InkPalette) -> bool {
    let ctx = ui.ctx().clone();
    let mut back = false;

    // Top bar.
    let top = Rect::from_min_size(full.min, vec2(full.width(), TOP_H));
    let _ = ui.interact(top, ui.scope_id().with("top-bar"), Sense::click());
    bar_frame(ui, top, p, false);
    let mut tui = ui.new_child(egui::UiBuilder::new().max_rect(top.shrink2(vec2(16.0, 8.0))).layout(Layout::left_to_right(Align::Center)));
    if tui.button("‹  Tủ sách").clicked() {
        back = true;
    }
    tui.add_space(16.0);
    tui.add(egui::Label::new(RichText::new(r.chapter_title(r.chapter)).font(fonts::named(fonts::SERIF_SEMIBOLD, 15.0)).color(p.text)).truncate());

    // Bottom bar.
    let bottom = Rect::from_min_max(pos2(full.left(), full.bottom() - BOTTOM_H), full.max);
    let _ = ui.interact(bottom, ui.scope_id().with("bottom-bar"), Sense::click());
    bar_frame(ui, bottom, p, true);
    let mut bui = ui.new_child(egui::UiBuilder::new().max_rect(bottom.shrink2(vec2(16.0, 12.0))).layout(Layout::left_to_right(Align::Center)));
    let toggle = |r: &mut ReaderState, sheet: ReaderSheet| {
        r.sheet = if r.sheet == Some(sheet) { None } else { Some(sheet) };
        r.toc_scroll_pending = sheet == ReaderSheet::Toc;
    };
    if bui.selectable_label(r.sheet == Some(ReaderSheet::Toc), "Mục lục").clicked() {
        toggle(r, ReaderSheet::Toc);
    }
    if bui.selectable_label(r.sheet == Some(ReaderSheet::Settings), "Aa").clicked() {
        toggle(r, ReaderSheet::Settings);
    }
    if bui.button(format!("Nền: {}", theme_name(s.theme))).clicked() {
        s.theme = next_theme(s.theme);
    }
    bui.add_space(16.0);
    let slider_w = bui.available_width();
    chapter_slider(r, &mut bui, slider_w, p, s, &ctx);
    back
}

/// Track is a thin ink line; thumb is a small cinnabar seal. Releasing jumps to that chapter.
fn chapter_slider(r: &mut ReaderState, ui: &mut Ui, width: f32, p: &InkPalette, s: &ReaderSettings, ctx: &egui::Context) {
    let n = r.chapter_count();
    let (rect, resp) = ui.allocate_exact_size(vec2(width, 36.0), Sense::click_and_drag());
    let track = rect.shrink2(vec2(10.0, 0.0));
    let cy = rect.center().y;
    ui.painter().line_segment([pos2(track.left(), cy), pos2(track.right(), cy)], Stroke::new(1.5, p.ink_wash.gamma_multiply(0.6)));
    let at = |c: usize| track.left() + track.width() * if n > 1 { c as f32 / (n - 1) as f32 } else { 0.0 };
    let pick = |x: f32| -> usize {
        let t = ((x - track.left()) / track.width()).clamp(0.0, 1.0);
        (t * (n.saturating_sub(1)) as f32).round() as usize
    };
    if (resp.dragged() || resp.is_pointer_button_down_on())
        && let Some(pos) = resp.interact_pointer_pos()
    {
        r.slider_preview = Some(pick(pos.x));
    }
    let shown = r.slider_preview.unwrap_or(r.chapter);
    seal(ui.painter(), pos2(at(shown), cy), 16.0, "");
    if let Some(c) = r.slider_preview {
        let label = format!("{} / {}  ·  {}", c + 1, n, r.chapter_title(c));
        let pos = pos2(at(c).clamp(track.left() + 120.0, track.right() - 120.0), rect.top() - 22.0);
        let g = ui.painter().layout_no_wrap(label, fonts::named(fonts::SERIF, 13.0), p.text);
        let bg = Align2::CENTER_BOTTOM.anchor_size(pos, g.size()).expand2(vec2(10.0, 6.0));
        ui.painter().rect(bg, 4.0, p.panel, Stroke::new(1.0, p.panel_border), egui::StrokeKind::Inside);
        ui.painter().galley(bg.min + vec2(10.0, 6.0), g, p.text);
    }
    if resp.drag_stopped() || resp.clicked() {
        if let Some(c) = r.slider_preview.take() {
            let now = ctx.input(|i| i.time);
            r.jump_to_chapter(ctx, s, c, now);
        }
    }
}
