//! Table of contents side panel: every chapter, current one ink-washed with a cinnabar bar.
use super::ReaderState;
use crate::fonts;
use crate::ink::brush::brush_stroke;
use crate::theme::{CINNABAR, InkPalette};
use egui::epaint::Mesh;
use egui::{Align2, Color32, Rect, Sense, Stroke, Ui, pos2, vec2};
use epub_core::settings::ReaderSettings;

pub const WIDTH: f32 = 340.0;
const ROW_H: f32 = 34.0;

fn ink_wash(ui: &Ui, rect: Rect, ink: Color32) {
    // Horizontal gradient 14% → 5% → transparent.
    let stops = [(0.0, 0.14), (0.5, 0.05), (1.0, 0.0)];
    let mut mesh = Mesh::default();
    for (x, a) in stops {
        let c = ink.gamma_multiply(a);
        let px = rect.left() + rect.width() * x;
        mesh.colored_vertex(pos2(px, rect.top()), c);
        mesh.colored_vertex(pos2(px, rect.bottom()), c);
    }
    for i in 0..2u32 {
        let k = i * 2;
        mesh.add_triangle(k, k + 1, k + 2);
        mesh.add_triangle(k + 1, k + 3, k + 2);
    }
    ui.painter().add(mesh);
}

pub fn show(r: &mut ReaderState, ui: &mut Ui, area: Rect, p: &InkPalette, s: &ReaderSettings) {
    let ctx = ui.ctx().clone();
    let panel = Rect::from_min_size(area.min, vec2(WIDTH.min(area.width()), area.height()));
    let _ = ui.interact(panel, ui.scope_id().with("toc-panel"), Sense::click());
    ui.painter().rect_filled(panel, 0.0, p.panel);
    ui.painter().line_segment([panel.right_top(), panel.right_bottom()], Stroke::new(1.0, p.panel_border));

    let header = ui.painter().text(panel.min + vec2(20.0, 16.0), Align2::LEFT_TOP, "Mục lục", fonts::named(fonts::SERIF_BOLD, 20.0), p.text);
    brush_stroke(ui.painter(), pos2(header.left(), header.bottom() + 4.0), 80.0, CINNABAR);
    let list = Rect::from_min_max(pos2(panel.left(), header.bottom() + 24.0), panel.max);
    let mut child = ui.new_child(egui::UiBuilder::new().max_rect(list));
    let n = r.chapter_count();
    let mut scroll = egui::ScrollArea::vertical().auto_shrink(false);
    if r.toc_scroll_pending {
        r.toc_scroll_pending = false;
        scroll = scroll.vertical_scroll_offset((r.chapter as f32 * ROW_H - list.height() / 3.0).max(0.0));
    }
    let mut jump = None;
    scroll.show_rows(&mut child, ROW_H, n, |ui, range| {
        for c in range {
            let (rect, resp) = ui.allocate_exact_size(vec2(ui.available_width(), ROW_H), Sense::click());
            let current = c == r.chapter;
            if current {
                ink_wash(ui, rect, p.ink_wash);
                ui.painter().rect_filled(Rect::from_min_size(rect.min, vec2(3.0, rect.height())), 0.0, CINNABAR);
            } else if resp.hovered() {
                ui.painter().rect_filled(rect, 0.0, p.hover);
            }
            let font = if current { fonts::SERIF_SEMIBOLD } else { fonts::SERIF };
            let mut job = egui::text::LayoutJob::simple_singleline(r.chapter_title(c).to_string(), fonts::named(font, 14.0), p.text);
            job.wrap = egui::text::TextWrapping::truncate_at_width(rect.width() - 40.0);
            let g = ui.ctx().fonts_mut(|f| f.layout_job(job));
            ui.painter().galley(pos2(rect.left() + 20.0, rect.center().y - g.size().y / 2.0), g, p.text);
            if resp.clicked() {
                jump = Some(c);
            }
        }
    });
    if let Some(c) = jump {
        let now = ctx.input(|i| i.time);
        r.jump_to_chapter(&ctx, s, c, now);
        r.sheet = None;
    }
}
