//! Hand-drawn ink-wash decorations, ported from the Android `ui/component/ink`.
pub mod brush;
pub mod formation;
pub mod paper;
pub mod seal;

use egui::{Pos2, Vec2};

/// Rotates `v` by `angle` radians.
pub fn rotate(v: Vec2, angle: f32) -> Vec2 {
    let (s, c) = angle.sin_cos();
    Vec2::new(v.x * c - v.y * s, v.x * s + v.y * c)
}

/// Point at radius `r`, `deg` degrees clockwise from 12 o'clock.
pub fn polar(center: Pos2, r: f32, deg: f32) -> Pos2 {
    let a = (deg - 90.0).to_radians();
    center + Vec2::new(r * a.cos(), r * a.sin())
}
