use egui::epaint::{CubicBezierShape, Mesh};
use egui::{Color32, Painter, Pos2, Stroke, pos2};

/// The shared brush path in a 120×10 box (heavy head, thin tail): top edge then bottom edge.
const TOP: [[Pos2; 4]; 2] = [
    [pos2(2.0, 6.0), pos2(20.0, 2.0), pos2(50.0, 3.0), pos2(80.0, 4.5)],
    [pos2(80.0, 4.5), pos2(95.0, 5.2), pos2(108.0, 5.0), pos2(118.0, 3.8)],
];
const BOTTOM: [[Pos2; 4]; 2] = [
    [pos2(118.0, 3.8), pos2(108.0, 6.5), pos2(92.0, 7.6), pos2(70.0, 7.6)],
    [pos2(70.0, 7.6), pos2(45.0, 7.6), pos2(18.0, 8.4), pos2(3.0, 8.6)],
];

fn sample(curves: &[[Pos2; 4]; 2], n: usize) -> Vec<Pos2> {
    let mut out = Vec::with_capacity(2 * n);
    for c in curves {
        let shape = CubicBezierShape::from_points_stroke(*c, false, Color32::TRANSPARENT, Stroke::NONE);
        for i in 0..n {
            out.push(shape.sample(i as f32 / n as f32));
        }
    }
    out
}

/// Draws the cinnabar brush stroke, `width` px wide (height scales with it), top-left at `origin`.
pub fn brush_stroke(painter: &Painter, origin: Pos2, width: f32, color: Color32) {
    const N: usize = 24;
    let scale = width / 120.0;
    let top = sample(&TOP, N);
    let mut bottom = sample(&BOTTOM, N);
    bottom.reverse(); // now runs left to right like `top`
    let color = color.gamma_multiply(0.85);
    let mut mesh = Mesh::default();
    let map = |p: Pos2| origin + p.to_vec2() * scale;
    for (t, b) in top.iter().zip(bottom.iter()) {
        mesh.colored_vertex(map(*t), color);
        mesh.colored_vertex(map(*b), color);
    }
    for i in 0..(top.len() as u32 - 1) {
        let k = i * 2;
        mesh.add_triangle(k, k + 1, k + 2);
        mesh.add_triangle(k + 1, k + 3, k + 2);
    }
    painter.add(mesh);
}
