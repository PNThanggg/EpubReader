//! Decorative formation: rune ring, bagua and taiji core, rotating 240 s / 180 s (reverse) / 120 s.
use super::{polar, rotate};
use crate::fonts;
use egui::epaint::{Mesh, TextShape};
use egui::{Color32, Painter, Pos2, Shape, Stroke, Vec2};

/// Thiên tự văn: 48 characters, one ring of runes.
const RUNES: &str = "天地玄黃宇宙洪荒日月盈昃辰宿列張寒來暑往秋收冬藏閏餘成歲律呂調陽雲騰致雨露結為霜金生麗水玉出崑岡";
/// Trigram lines from inside out (true = solid), at an angle from the top.
const TRIGRAMS: [(f32, [bool; 3]); 8] = [
    (0.0, [true, true, true]),
    (45.0, [false, true, true]),
    (90.0, [false, true, false]),
    (135.0, [false, false, true]),
    (180.0, [false, false, false]),
    (225.0, [true, false, false]),
    (270.0, [true, false, true]),
    (315.0, [true, true, false]),
];
const HALF: f32 = 300.0;

struct Layer<'a> {
    painter: &'a Painter,
    center: Pos2,
    scale: f32,
    rot: f32,
    color: Color32,
}

impl Layer<'_> {
    fn p(&self, x: f32, y: f32) -> Pos2 {
        self.center + rotate(Vec2::new(x, y) * self.scale, self.rot)
    }
    fn polar(&self, r: f32, deg: f32) -> Pos2 {
        polar(self.center, r * self.scale, deg + self.rot.to_degrees())
    }
    fn circle(&self, r: f32, width: f32) {
        self.painter.circle_stroke(self.center, r * self.scale, Stroke::new(width * self.scale, self.color));
    }
    fn dot(&self, at: Pos2, r: f32) {
        self.painter.circle_filled(at, r * self.scale, self.color);
    }
    fn line(&self, r1: f32, r2: f32, deg: f32, width: f32) {
        self.painter.line_segment([self.polar(r1, deg), self.polar(r2, deg)], Stroke::new(width * self.scale, self.color));
    }
    fn polygon(&self, r: f32, sides: usize, offset: f32, width: f32) {
        let pts = (0..sides).map(|i| self.polar(r, offset + i as f32 * 360.0 / sides as f32)).collect();
        self.painter.add(Shape::closed_line(pts, Stroke::new(width * self.scale, self.color)));
    }
    /// Axis-aligned rect in layer space, rotated by `deg` about the centre.
    fn rect(&self, deg: f32, x0: f32, y0: f32, x1: f32, y1: f32) {
        let a = deg.to_radians();
        let pts = [(x0, y0), (x1, y0), (x1, y1), (x0, y1)]
            .iter()
            .map(|(x, y)| {
                let v = rotate(Vec2::new(*x, *y), a);
                self.p(v.x, v.y)
            })
            .collect();
        self.painter.add(Shape::convex_polygon(pts, self.color, Stroke::NONE));
    }
}

/// Draws the formation filling a square of side `side` centred at `center`; `t` is seconds.
pub fn formation(painter: &Painter, center: Pos2, side: f32, t: f64, color: Color32, paper: Color32) {
    let scale = side / (2.0 * HALF);
    let t = t as f32;
    let layer = |deg: f32| Layer { painter, center, scale, rot: deg.to_radians(), color };

    // Outer: rings, runes, dots.
    let outer = layer((t / 240.0 * 360.0) % 360.0);
    outer.circle(288.0, 2.5);
    outer.circle(258.0, 1.0);
    let runes: Vec<char> = RUNES.chars().collect();
    for (i, ch) in runes.iter().enumerate() {
        let deg = i as f32 * 360.0 / runes.len() as f32;
        let angle = outer.rot + deg.to_radians();
        let galley = painter.layout_no_wrap(ch.to_string(), fonts::named(fonts::CJK, 20.0 * scale), color);
        let anchor = outer.polar(264.0, deg);
        let pos = anchor - rotate(galley.size() / 2.0, angle);
        painter.add(TextShape::new(pos, galley, color).with_angle(angle));
    }
    for i in 0..24 {
        outer.dot(outer.polar(246.0, i as f32 * 15.0), if i % 3 == 0 { 4.0 } else { 2.0 });
    }

    // Bagua.
    let bagua = layer((-t / 180.0 * 360.0) % 360.0);
    bagua.circle(236.0, 1.5);
    bagua.circle(192.0, 1.5);
    for i in 0..8 {
        bagua.line(192.0, 236.0, 22.5 + i as f32 * 45.0, 1.5);
    }
    for (angle, lines) in TRIGRAMS {
        for (i, solid) in lines.iter().enumerate() {
            let y = -214.0 + 11.0 - i as f32 * 11.0 - 3.0;
            if *solid {
                bagua.rect(angle, -20.0, y, 20.0, y + 6.0);
            } else {
                bagua.rect(angle, -20.0, y, -4.0, y + 6.0);
                bagua.rect(angle, 4.0, y, 20.0, y + 6.0);
            }
        }
    }

    // Core: octagon, squares, rings, spokes, taiji.
    let core = layer((t / 120.0 * 360.0) % 360.0);
    core.polygon(180.0, 8, 22.5, 1.5);
    core.polygon(160.0, 4, 0.0, 1.5);
    core.polygon(160.0, 4, 45.0, 1.5);
    core.circle(120.0, 1.5);
    core.circle(70.0, 1.5);
    for i in 0..8 {
        core.line(70.0, 120.0, i as f32 * 45.0, 1.5);
    }
    core.circle(48.0, 2.0);
    // Yin: each row y in -48..48 spans one x-interval [left, right]; tessellate as a strip.
    let mut mesh = Mesh::default();
    let steps = 48;
    for s in 0..=steps {
        let y = -48.0 + 96.0 * s as f32 / steps as f32;
        let right = (48.0f32 * 48.0 - y * y).max(0.0).sqrt();
        let left = if y < 0.0 {
            (24.0f32 * 24.0 - (y + 24.0).powi(2)).max(0.0).sqrt()
        } else {
            -(24.0f32 * 24.0 - (y - 24.0).powi(2)).max(0.0).sqrt()
        };
        mesh.colored_vertex(core.p(left, y), color);
        mesh.colored_vertex(core.p(right, y), color);
    }
    for i in 0..steps as u32 {
        let k = i * 2;
        mesh.add_triangle(k, k + 1, k + 2);
        mesh.add_triangle(k + 1, k + 3, k + 2);
    }
    painter.add(mesh);
    core.dot(core.p(0.0, -24.0), 7.0);
    painter.circle_filled(core.p(0.0, 24.0), 7.0 * scale, paper);
}

/// Seconds for the formation clock; frozen at 0 when animations are off. Requests the next frame.
/// 10 fps is plenty: a full turn takes minutes, so each frame moves the outer ring about a pixel.
pub fn clock(ctx: &egui::Context) -> f64 {
    if ctx.global_style().animation_time <= 0.0 {
        return 0.0;
    }
    ctx.request_repaint_after(std::time::Duration::from_millis(100));
    ctx.input(|i| i.time)
}
