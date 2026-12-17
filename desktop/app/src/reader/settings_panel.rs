//! "Aa" panel: font, size, line height, margin, background.
use super::ReaderState;
use crate::fonts;
use crate::theme::{InkPalette, reader_colors};
use egui::{Rect, RichText, Sense, Stroke, Ui, vec2};
use epub_core::settings::{ReaderFont, ReaderSettings, ReaderTheme};

pub const WIDTH: f32 = 420.0;
pub const HEIGHT: f32 = 250.0;

fn stepper(ui: &mut Ui, label: &str, value: String, minus: bool, plus: bool) -> i32 {
    let mut d = 0;
    ui.horizontal(|ui| {
        ui.add_sized([110.0, 28.0], egui::Label::new(label));
        if ui.add_enabled(minus, egui::Button::new("−").min_size(vec2(32.0, 28.0))).clicked() {
            d = -1;
        }
        ui.add_sized([56.0, 28.0], egui::Label::new(RichText::new(value).strong()));
        if ui.add_enabled(plus, egui::Button::new("+").min_size(vec2(32.0, 28.0))).clicked() {
            d = 1;
        }
    });
    d
}

pub fn show(_r: &mut ReaderState, ui: &mut Ui, anchor: Rect, s: &mut ReaderSettings, p: &InkPalette) {
    let rect = Rect::from_center_size(
        egui::pos2(anchor.center().x, anchor.bottom() - HEIGHT / 2.0 - 12.0),
        vec2(WIDTH.min(anchor.width() - 24.0), HEIGHT),
    );
    let _ = ui.interact(rect, ui.scope_id().with("settings-panel"), Sense::click());
    ui.painter().rect(rect, 12.0, p.panel, Stroke::new(1.0, p.panel_border), egui::StrokeKind::Inside);
    let mut c = ui.new_child(egui::UiBuilder::new().max_rect(rect.shrink(20.0)));
    let ui = &mut c;
    ui.spacing_mut().item_spacing.y = 10.0;
    ui.horizontal(|ui| {
        ui.add_sized([110.0, 28.0], egui::Label::new("Phông chữ"));
        for (f, name) in [(ReaderFont::NotoSerif, "Noto Serif"), (ReaderFont::Literata, "Literata")] {
            let family = if f == ReaderFont::Literata { fonts::LITERATA } else { fonts::SERIF };
            let pill = egui::Button::selectable(s.font == f, RichText::new(name).font(fonts::named(family, 15.0))).corner_radius(14);
            if ui.add(pill).clicked() {
                s.font = f;
            }
        }
    });
    let d = stepper(ui, "Cỡ chữ", s.font_size.to_string(), s.font_size > ReaderSettings::FONT_SIZE_MIN, s.font_size < ReaderSettings::FONT_SIZE_MAX);
    if d != 0 {
        s.font_size = s.font_size.saturating_add_signed(d);
    }
    let d = stepper(ui, "Giãn dòng", format!("{:.1}", s.line_height), s.line_height > ReaderSettings::LINE_HEIGHT_MIN + 0.01, s.line_height < ReaderSettings::LINE_HEIGHT_MAX - 0.01);
    if d != 0 {
        s.line_height += d as f32 * ReaderSettings::LINE_HEIGHT_STEP;
    }
    let d = stepper(ui, "Lề", s.margin.to_string(), s.margin > ReaderSettings::MARGIN_MIN, s.margin < ReaderSettings::MARGIN_MAX);
    if d != 0 {
        s.margin = s.margin.saturating_add_signed(d * ReaderSettings::MARGIN_STEP as i32);
    }
    ui.horizontal(|ui| {
        ui.add_sized([110.0, 28.0], egui::Label::new("Nền"));
        for t in [ReaderTheme::Paper, ReaderTheme::Tea, ReaderTheme::InkNight] {
            let colors = reader_colors(t);
            let (rect, resp) = ui.allocate_exact_size(vec2(76.0, 30.0), Sense::click());
            let selected = s.theme == t;
            ui.painter().rect(rect, 15.0, colors.background, Stroke::new(if selected { 2.0 } else { 1.0 }, if selected { crate::theme::CINNABAR } else { p.border }), egui::StrokeKind::Inside);
            ui.painter().text(rect.center(), egui::Align2::CENTER_CENTER, super::chrome::theme_name(t), fonts::named(fonts::SERIF, 13.0), colors.text);
            if resp.clicked() {
                s.theme = t;
            }
        }
    });
    *s = s.clamped();
}
