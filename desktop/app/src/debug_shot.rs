//! Debug builds only: `EPUB_READER_SHOT=<file.png>` saves a screenshot of the window after
//! `EPUB_READER_SHOT_AFTER` seconds (default 2) and exits. Used to check the UI without screen
//! recording permission.
use std::sync::atomic::{AtomicBool, Ordering};

static REQUESTED: AtomicBool = AtomicBool::new(false);

static IMPORTED: AtomicBool = AtomicBool::new(false);

/// `EPUB_READER_IMPORT=<file.epub>` imports that file once at startup.
pub fn startup_import() -> Option<std::path::PathBuf> {
    if IMPORTED.swap(true, Ordering::SeqCst) {
        return None;
    }
    std::env::var("EPUB_READER_IMPORT").ok().map(Into::into)
}

pub fn tick(ctx: &egui::Context) {
    let Ok(path) = std::env::var("EPUB_READER_SHOT") else { return };
    let after: f64 = std::env::var("EPUB_READER_SHOT_AFTER").ok().and_then(|s| s.parse().ok()).unwrap_or(2.0);
    if ctx.input(|i| i.time) < after {
        ctx.request_repaint_after(std::time::Duration::from_millis(100));
        return;
    }
    if REQUESTED.swap(true, Ordering::SeqCst) {
        return;
    }
    let cb = egui::ScreenshotCallback::new(move |img| {
        let [w, h] = img.resolution();
        let bytes: Vec<u8> = img.pixels().iter().flat_map(|c| c.to_array()).collect();
        let _ = image::RgbaImage::from_raw(w as u32, h as u32, bytes).map(|i| i.save(&path));
        std::process::exit(0);
    });
    ctx.send_viewport_cmd(egui::ViewportCommand::Screenshot(cb));
}
