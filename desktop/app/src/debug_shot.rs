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

static OPENED: AtomicBool = AtomicBool::new(false);
static TURNED: std::sync::atomic::AtomicUsize = std::sync::atomic::AtomicUsize::new(0);
static RESIZED: AtomicBool = AtomicBool::new(false);
static JUMPED: AtomicBool = AtomicBool::new(false);

fn env_num(name: &str) -> Option<usize> {
    std::env::var(name).ok().and_then(|s| s.parse().ok())
}

/// `EPUB_READER_OPEN_FIRST=1` opens the first book; `EPUB_READER_TURN=N` then turns N pages (one per
/// frame; negative not supported); `EPUB_READER_RESIZE=WxH` resizes the window after 1 s.
pub fn script(app: &mut crate::app::App, ctx: &egui::Context) {
    if std::env::var("EPUB_READER_OPEN_FIRST").is_ok() && !OPENED.swap(true, Ordering::SeqCst) {
        if let Some(id) = app.books.first().map(|b| b.id.clone()) {
            let t = std::time::Instant::now();
            app.open_book(ctx, &id);
            eprintln!("open + first layout: {:?}", t.elapsed());
        }
    }
    if let crate::app::Screen::Reader(r) = &mut app.screen
        && let Ok(sheet) = std::env::var("EPUB_READER_SHEET")
        && !r.chrome_visible
    {
        r.chrome_visible = true;
        r.sheet = match sheet.as_str() {
            "toc" => Some(crate::reader::ReaderSheet::Toc),
            "settings" => Some(crate::reader::ReaderSheet::Settings),
            _ => None,
        };
        r.toc_scroll_pending = true;
    }
    if let crate::app::Screen::Reader(r) = &mut app.screen
        && let Some(c) = env_num("EPUB_READER_JUMP")
        && !RESIZED.load(Ordering::SeqCst)
        && r.current().is_some()
        && r.chapter != c
        && !JUMPED.swap(true, Ordering::SeqCst)
    {
        let t = std::time::Instant::now();
        let s = app.settings;
        r.jump_to_chapter(ctx, &s, c, ctx.input(|i| i.time));
        eprintln!("jump to {c}: {:?}", t.elapsed());
    }
    if let Ok(t) = std::env::var("EPUB_READER_THEME") {
        app.settings.theme = match t.as_str() {
            "tea" => epub_core::settings::ReaderTheme::Tea,
            "night" => epub_core::settings::ReaderTheme::InkNight,
            _ => epub_core::settings::ReaderTheme::Paper,
        };
    }
    if let crate::app::Screen::Reader(r) = &mut app.screen {
        let want = env_num("EPUB_READER_TURN").unwrap_or(0);
        if r.current().is_some() && TURNED.load(Ordering::SeqCst) < want {
            TURNED.fetch_add(1, Ordering::SeqCst);
            let t = std::time::Instant::now();
            let s = app.settings;
            r.next_page(ctx, &s, ctx.input(|i| i.time));
            let el = t.elapsed();
            if el.as_millis() > 4 || std::env::var("EPUB_READER_TRACE").is_ok() {
                eprintln!("turn {} -> ch {} p {}: {:?}", TURNED.load(Ordering::SeqCst), r.chapter, r.page, el);
            }
            ctx.request_repaint();
        }
    }
    if let Ok(size) = std::env::var("EPUB_READER_RESIZE")
        && ctx.input(|i| i.time) > 1.0
        && TURNED.load(Ordering::SeqCst) >= env_num("EPUB_READER_TURN").unwrap_or(0)
        && !RESIZED.swap(true, Ordering::SeqCst)
        && let Some((w, h)) = size.split_once('x')
        && let (Ok(w), Ok(h)) = (w.parse::<f32>(), h.parse::<f32>())
    {
        ctx.send_viewport_cmd(egui::ViewportCommand::InnerSize(egui::vec2(w, h)));
    }
}
