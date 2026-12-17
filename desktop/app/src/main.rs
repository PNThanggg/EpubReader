#![cfg_attr(windows, windows_subsystem = "windows")]

mod app;
#[cfg(debug_assertions)]
mod debug_shot;
mod fonts;
mod ink;
mod library_view;
mod reader;
mod theme;

fn main() -> eframe::Result {
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default()
            .with_title("EPUB Reader")
            .with_inner_size([1100.0, 800.0])
            .with_min_inner_size([640.0, 480.0])
            .with_drag_and_drop(true)
            .with_icon(eframe::icon_data::from_png_bytes(include_bytes!("../assets/icon/icon-256.png")).unwrap_or_default()),
        ..Default::default()
    };
    eframe::run_native("EPUB Reader", options, Box::new(|cc| Ok(Box::new(app::App::new(cc)))))
}
