//! "Tủ sách": header, grid of covers with reading seals, add button, delete dialog.
use crate::app::App;
use crate::fonts;
use crate::ink::{brush::brush_stroke, formation, paper::paper_background, seal::seal};
use crate::theme::{CINNABAR, InkPalette, SEAL_PAPER};
use egui::text::LayoutJob;
use egui::{Align2, Color32, Rect, Sense, Stroke, StrokeKind, Ui, Vec2, pos2, vec2};
use epub_core::library::BookRecord;

const CARD_W: f32 = 150.0;
const COVER_H: f32 = 215.0;
const TITLE_H: f32 = 48.0;
const GAP: f32 = 28.0;
const PAD: f32 = 40.0;

pub fn show(app: &mut App, ui: &mut Ui, p: &InkPalette) {
    let ctx = ui.ctx().clone();
    let full = ui.max_rect();
    paper_background(ui.painter(), full, p.paper, p.grain);
    let t = formation::clock(&ctx);

    // Header.
    let painter = ui.painter();
    let title_pos = full.min + vec2(PAD, 36.0);
    painter.text(title_pos + vec2(-22.0, -34.0), Align2::LEFT_TOP, "書", fonts::named(fonts::CJK, 64.0), p.text.gamma_multiply(0.08));
    let title = painter.text(title_pos, Align2::LEFT_TOP, "Tủ sách", fonts::named(fonts::SERIF_BOLD, 24.0), p.text);
    brush_stroke(painter, pos2(title.left(), title.bottom() + 6.0), 120.0, CINNABAR);
    let grid_top = title.bottom() + 40.0;
    let body = Rect::from_min_max(pos2(full.left(), grid_top), full.max);

    if app.books.is_empty() {
        let side = body.width().min(body.height()) * 0.6;
        let c = body.center() - vec2(0.0, 30.0);
        formation::formation(ui.painter(), c, side, t, p.formation, p.paper);
        let hint = if app.importing > 0 { "Đang thêm sách…" } else { "Kéo thả tệp .epub vào đây, hoặc bấm “Thêm sách”." };
        ui.painter().text(pos2(c.x, c.y + side / 2.0 + 24.0), Align2::CENTER_TOP, hint, fonts::named(fonts::SERIF, 15.0), p.dimmed);
    } else {
        let side = body.width().min(body.height()) * 0.9;
        formation::formation(ui.painter(), body.center(), side, t, p.formation, p.paper);
        let mut child = ui.new_child(egui::UiBuilder::new().max_rect(body.shrink2(vec2(PAD, 0.0))));
        egui::ScrollArea::vertical().auto_shrink(false).show(&mut child, |ui| grid(app, ui, p));
    }

    add_button(app, &ctx, p);
    delete_dialog(app, &ctx, p);
}

fn grid(app: &mut App, ui: &mut Ui, p: &InkPalette) {
    let width = ui.available_width();
    let cols = (((width + GAP) / (CARD_W + GAP)).floor() as usize).max(1);
    let books = app.books.clone();
    for row in books.chunks(cols) {
        ui.horizontal(|ui| {
            ui.spacing_mut().item_spacing.x = GAP;
            for book in row {
                card(app, ui, book, p);
            }
        });
        ui.add_space(GAP);
    }
    ui.add_space(80.0);
}

fn cover_texture(app: &mut App, ctx: &egui::Context, book: &BookRecord) -> Option<egui::TextureHandle> {
    if !book.has_cover {
        return None;
    }
    if let Some(t) = app.covers.get(&book.id) {
        return t.clone();
    }
    let path = crate::app::try_lock_library(&app.library)?.cover_path(&book.id);
    let tex = image::open(&path).ok().map(|img| {
        let rgba = img.to_rgba8();
        let size = [rgba.width() as usize, rgba.height() as usize];
        let ci = egui::ColorImage::from_rgba_unmultiplied(size, rgba.as_raw());
        ctx.load_texture(format!("cover-{}", book.id), ci, egui::TextureOptions::LINEAR)
    });
    app.covers.insert(book.id.clone(), tex.clone());
    tex
}

fn card(app: &mut App, ui: &mut Ui, book: &BookRecord, p: &InkPalette) {
    let (rect, resp) = ui.allocate_exact_size(vec2(CARD_W, COVER_H + TITLE_H), Sense::click());
    let cover = Rect::from_min_size(rect.min, vec2(CARD_W, COVER_H));
    let tex = cover_texture(app, ui.ctx(), book);
    let painter = ui.painter();
    painter.rect_filled(cover, 0.0, p.panel);
    match tex {
        Some(t) => {
            let size = t.resolution_vec2();
            let scale = (cover.width() / size.x).max(cover.height() / size.y);
            let shown = size * scale;
            let uv_w = (cover.width() / shown.x).min(1.0);
            let uv_h = (cover.height() / shown.y).min(1.0);
            let uv = Rect::from_center_size(pos2(0.5, 0.5), vec2(uv_w, uv_h));
            painter.image(t.id(), cover, uv, Color32::WHITE);
        }
        None => {
            let mut job = LayoutJob::simple(book.title.clone(), fonts::named(fonts::SERIF_SEMIBOLD, 15.0), p.text, cover.width() - 28.0);
            job.halign = egui::Align::Center;
            let g = painter.ctx().fonts_mut(|f| f.layout_job(job));
            painter.galley(pos2(cover.center().x, cover.center().y - g.size().y / 2.0), g, p.text);
        }
    }
    // Double "picture frame" border.
    painter.rect_stroke(cover, 0.0, Stroke::new(1.0, p.border), StrokeKind::Inside);
    painter.rect_stroke(cover.shrink(5.0), 0.0, Stroke::new(1.0, p.border.gamma_multiply(0.7)), StrokeKind::Inside);
    if resp.hovered() {
        painter.rect_filled(cover, 0.0, p.hover);
    }
    if let Some(prog) = &book.progress
        && prog.percent > 0.0
    {
        let txt = format!("{}%", prog.percent.floor() as u32);
        seal(painter, pos2(cover.right() - 22.0, cover.top() + 22.0), 36.0, &txt);
    }
    let mut job = LayoutJob::simple(book.title.clone(), fonts::named(fonts::SERIF, 14.0), p.text, CARD_W);
    job.wrap.max_rows = 2;
    let g = painter.ctx().fonts_mut(|f| f.layout_job(job));
    painter.galley(pos2(rect.left(), cover.bottom() + 8.0), g, p.text);

    if resp.clicked() {
        let id = book.id.clone();
        app.open_book(ui.ctx(), &id);
    }
    resp.context_menu(|ui| {
        if ui.button("Xoá sách").clicked() {
            app.confirm_delete = Some((book.id.clone(), book.title.clone()));
            ui.close();
        }
    });
}

fn add_button(app: &mut App, ctx: &egui::Context, _p: &InkPalette) {
    egui::Area::new(egui::Id::unique("add-book"))
        .anchor(Align2::RIGHT_BOTTOM, [-32.0, -32.0])
        .show(ctx, |ui| {
            let label = if app.importing > 0 { "Đang thêm…" } else { "+  Thêm sách" };
            let btn = egui::Button::new(egui::RichText::new(label).font(fonts::named(fonts::SERIF_SEMIBOLD, 15.0)).color(SEAL_PAPER))
                .fill(CINNABAR)
                .stroke(Stroke::NONE)
                .corner_radius(10)
                .min_size(Vec2::new(0.0, 44.0))
                .wrap_mode(egui::TextWrapMode::Extend);
            if ui.add(btn).clicked() {
                let files = rfd::FileDialog::new().add_filter("EPUB", &["epub"]).pick_files();
                if let Some(files) = files {
                    app.start_import(ctx, files);
                }
            }
        });
}

fn delete_dialog(app: &mut App, ctx: &egui::Context, p: &InkPalette) {
    let Some((id, title)) = app.confirm_delete.clone() else { return };
    let frame = egui::Frame::new()
        .fill(p.panel)
        .stroke(Stroke::new(1.0, p.panel_border))
        .corner_radius(4)
        .inner_margin(24);
    let mut close = false;
    let mut delete = false;
    egui::Modal::new(egui::Id::unique("confirm-delete"))
        .frame(frame)
        .backdrop_color(Color32::from_black_alpha(102))
        .show(ctx, |ui| {
            ui.set_max_width(360.0);
            ui.label(egui::RichText::new("Xoá sách?").font(fonts::named(fonts::SERIF_BOLD, 18.0)));
            ui.add_space(8.0);
            ui.label(format!("“{title}” và tiến độ đọc sẽ bị xoá khỏi tủ sách."));
            ui.add_space(16.0);
            ui.horizontal(|ui| {
                let del = egui::Button::new(egui::RichText::new("Xoá").color(SEAL_PAPER)).fill(p.negative).stroke(Stroke::NONE);
                if ui.add(del).clicked() {
                    delete = true;
                }
                if ui.button("Huỷ").clicked() {
                    close = true;
                }
            });
            if ui.input(|i| i.key_pressed(egui::Key::Escape)) {
                close = true;
            }
        });
    if delete {
        app.delete_book(ctx, &id);
    }
    if delete || close {
        app.confirm_delete = None;
    }
}
