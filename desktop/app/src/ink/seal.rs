use super::rotate;
use crate::fonts;
use crate::theme::{CINNABAR, SEAL_PAPER};
use egui::epaint::TextShape;
use egui::{Painter, Pos2, Shape, Stroke, Vec2};

/// Cinnabar seal centred at `center`: block, paper-coloured inner border, engraved text, tilted −4°.
/// A single glyph is drawn large; longer text (e.g. "42%") small.
pub fn seal(painter: &Painter, center: Pos2, size: f32, text: &str) {
    let angle = (-4.0f32).to_radians();
    let corners = |half: f32| -> Vec<Pos2> {
        [(-1.0, -1.0), (1.0, -1.0), (1.0, 1.0), (-1.0, 1.0)]
            .iter()
            .map(|(x, y)| center + rotate(Vec2::new(*x * half, *y * half), angle))
            .collect()
    };
    painter.add(Shape::convex_polygon(corners(size / 2.0), CINNABAR, Stroke::NONE));
    let inner = size / 2.0 - size * 0.07 - (size * 0.025).max(1.0) / 2.0;
    painter.add(Shape::closed_line(corners(inner), Stroke::new((size * 0.025).max(1.0), SEAL_PAPER)));
    if text.is_empty() {
        return;
    }
    let single = text.chars().count() <= 1;
    let font = if single {
        fonts::named(fonts::CJK, size * 0.55)
    } else {
        fonts::named(fonts::SERIF_BOLD, size * 0.3)
    };
    let galley = painter.layout_no_wrap(text.to_string(), font, SEAL_PAPER);
    let pos = center - rotate(galley.size() / 2.0, angle);
    painter.add(TextShape::new(pos, galley, SEAL_PAPER).with_angle(angle));
}
