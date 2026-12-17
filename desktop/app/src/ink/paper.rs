use egui::{Color32, ColorImage, Painter, Rect, TextureHandle, TextureOptions, TextureWrapMode, pos2};

const GRAIN_TILE: usize = 240;

/// White noise tile whose alpha carries the grain (seeded like the Android tile: same look, not same bytes).
fn grain_texture(ctx: &egui::Context) -> TextureHandle {
    let id = egui::Id::unique("ink-grain-texture");
    if let Some(t) = ctx.data(|d| d.get_temp::<TextureHandle>(id)) {
        return t;
    }
    let mut seed: u64 = 7;
    let mut next = || {
        seed = seed.wrapping_mul(6364136223846793005).wrapping_add(1442695040888963407);
        ((seed >> 33) as f64) / ((1u64 << 31) as f64)
    };
    let pixels: Vec<Color32> = (0..GRAIN_TILE * GRAIN_TILE)
        .map(|_| Color32::from_rgba_unmultiplied(255, 255, 255, (next().powf(1.6) * 255.0).round() as u8))
        .collect();
    let image = ColorImage::new([GRAIN_TILE, GRAIN_TILE], pixels);
    let options = TextureOptions { wrap_mode: TextureWrapMode::Repeat, ..TextureOptions::LINEAR };
    let tex = ctx.load_texture("ink-grain", image, options);
    ctx.data_mut(|d| d.insert_temp(id, tex.clone()));
    tex
}

/// Paper colour with a fine fibre grain on top.
pub fn paper_background(painter: &Painter, rect: Rect, base: Color32, grain: Color32) {
    painter.rect_filled(rect, 0.0, base);
    let tex = grain_texture(painter.ctx());
    let uv = Rect::from_min_max(pos2(0.0, 0.0), pos2(rect.width() / GRAIN_TILE as f32, rect.height() / GRAIN_TILE as f32));
    painter.image(tex.id(), rect, uv, grain);
}
