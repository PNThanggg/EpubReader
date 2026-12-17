use crate::reader::ReaderState;
use crate::reader::view::ReaderAction;
use crate::theme::{self, InkPalette};
use epub_core::library::{BookRecord, ImportError, ImportOutcome, Library};
use epub_core::settings::ReaderSettings;
use std::collections::HashMap;
use std::path::PathBuf;
use std::sync::mpsc::{Receiver, Sender, channel};
use std::sync::{Arc, Mutex, MutexGuard, PoisonError, TryLockError};

/// Locks the library even if an earlier holder panicked: the library only changes its in-memory
/// list after a successful save, so a panic mid-operation leaves it consistent.
pub fn lock_library(lib: &Mutex<Library>) -> MutexGuard<'_, Library> {
    lib.lock().unwrap_or_else(PoisonError::into_inner)
}

/// Like [`lock_library`] but returns None instead of waiting when another thread holds it.
pub fn try_lock_library(lib: &Mutex<Library>) -> Option<MutexGuard<'_, Library>> {
    match lib.try_lock() {
        Ok(g) => Some(g),
        Err(TryLockError::Poisoned(p)) => Some(p.into_inner()),
        Err(TryLockError::WouldBlock) => None,
    }
}

pub enum Screen {
    Library,
    Reader(Box<ReaderState>),
}

pub struct Toast {
    pub text: String,
    pub until: f64,
}

pub struct App {
    pub library: Arc<Mutex<Library>>,
    /// Snapshot of the library for drawing; refreshed whenever the lock is free.
    pub books: Vec<BookRecord>,
    pub settings: ReaderSettings,
    pub settings_path: PathBuf,
    pub screen: Screen,
    pub toasts: Vec<Toast>,
    pub covers: HashMap<String, Option<egui::TextureHandle>>,
    pub confirm_delete: Option<(String, String)>,
    pub importing: usize,
    messages_tx: Sender<String>,
    messages_rx: Receiver<String>,
    applied_palette: Option<InkPalette>,
}

pub fn data_dir() -> PathBuf {
    directories::ProjectDirs::from("dev", "epubreader", "EpubReader")
        .map(|d| d.data_dir().to_path_buf())
        .unwrap_or_else(|| PathBuf::from("EpubReaderData"))
}

impl App {
    pub fn new(cc: &eframe::CreationContext<'_>) -> Self {
        crate::fonts::install_fonts(&cc.egui_ctx);
        let root = data_dir();
        let _ = std::fs::create_dir_all(&root);
        let library = Library::open(&root);
        let settings_path = root.join("settings.json");
        let (tx, rx) = channel();
        let mut app = Self {
            books: Vec::new(),
            library: Arc::new(Mutex::new(library)),
            settings: ReaderSettings::load(&settings_path),
            settings_path,
            screen: Screen::Library,
            toasts: Vec::new(),
            covers: HashMap::new(),
            confirm_delete: None,
            importing: 0,
            messages_tx: tx,
            messages_rx: rx,
            applied_palette: None,
        };
        app.refresh_books();
        app
    }

    pub fn ui_palette(ctx: &egui::Context) -> InkPalette {
        match ctx.system_theme() {
            Some(egui::Theme::Dark) => InkPalette::NIGHT,
            _ => InkPalette::DAY,
        }
    }

    /// Applies `p` to egui's visuals if it changed since last frame.
    pub fn use_palette(&mut self, ctx: &egui::Context, p: InkPalette) {
        if self.applied_palette != Some(p) {
            theme::apply(ctx, &p);
            self.applied_palette = Some(p);
        }
    }

    pub fn refresh_books(&mut self) {
        // Imports only hold the lock for their short commit step, so waiting here is brief and the
        // list never misses a book that was just added.
        self.books = lock_library(&self.library).sorted().into_iter().cloned().collect();
    }

    pub fn toast(&mut self, ctx: &egui::Context, text: impl Into<String>) {
        let now = ctx.input(|i| i.time);
        self.toasts.push(Toast { text: text.into(), until: now + 3.5 });
    }

    /// Imports `paths` on a worker thread; each result comes back as a toast.
    pub fn start_import(&mut self, ctx: &egui::Context, paths: Vec<PathBuf>) {
        if paths.is_empty() {
            return;
        }
        self.importing += paths.len();
        let lib = self.library.clone();
        let tx = self.messages_tx.clone();
        let ctx = ctx.clone();
        std::thread::spawn(move || {
            for path in paths {
                let name = path.file_name().map(|n| n.to_string_lossy().into_owned()).unwrap_or_default();
                // A panic in import must still produce a message, or `importing` never drops to 0.
                // The slow part (copy, hash, parse, cover) runs without the lock so reading stays smooth.
                let root = lock_library(&lib).root().to_path_buf();
                let result = std::panic::catch_unwind(std::panic::AssertUnwindSafe(|| {
                    let staged = Library::stage_import(&root, &path)?;
                    lock_library(&lib).commit_import(staged)
                }));
                let msg = match result {
                    Ok(Ok(ImportOutcome::Added(id))) => {
                        let title = lock_library(&lib).get(&id).map(|b| b.title.clone()).unwrap_or(name);
                        format!("Đã thêm “{title}”")
                    }
                    Ok(Ok(ImportOutcome::Duplicate(title))) => format!("Sách đã có: “{title}”"),
                    Ok(Err(ImportError::Invalid(_))) => format!("Không đọc được “{name}” (không phải EPUB hợp lệ)"),
                    Ok(Err(ImportError::Io(e))) => format!("Lỗi khi thêm “{name}”: {e}"),
                    Err(_) => format!("Lỗi khi thêm “{name}”"),
                };
                let _ = tx.send(msg);
                ctx.request_repaint();
            }
        });
    }

    pub fn delete_book(&mut self, ctx: &egui::Context, id: &str) {
        let ok = lock_library(&self.library).delete(id).is_ok();
        self.covers.remove(id);
        if !ok {
            self.toast(ctx, "Không xoá được sách");
        }
        self.refresh_books();
    }

    pub fn open_book(&mut self, ctx: &egui::Context, id: &str) {
        let opened = ReaderState::open(&mut lock_library(&self.library), id).ok();
        match opened {
            Some(state) => self.screen = Screen::Reader(Box::new(state)),
            None => self.toast(ctx, "Không mở được sách"),
        }
    }

    /// Writes the reader's position to the library now.
    pub fn save_progress(&mut self) {
        if let Screen::Reader(r) = &mut self.screen {
            r.dirty_since = None;
            lock_library(&self.library).set_progress(&r.book_id, r.progress());
        }
    }

    fn close_reader(&mut self) {
        self.save_progress();
        self.screen = Screen::Library;
        self.refresh_books();
    }

    pub fn save_settings(&self) {
        let _ = self.settings.save(&self.settings_path);
    }

    fn drain_messages(&mut self, ctx: &egui::Context) {
        let mut got = false;
        while let Ok(msg) = self.messages_rx.try_recv() {
            self.importing = self.importing.saturating_sub(1);
            self.toast(ctx, msg);
            got = true;
        }
        if got || self.books.is_empty() {
            self.refresh_books();
        }
    }

    fn show_toasts(&mut self, ctx: &egui::Context, palette: &InkPalette) {
        let now = ctx.input(|i| i.time);
        self.toasts.retain(|t| t.until > now);
        if self.toasts.is_empty() {
            return;
        }
        ctx.request_repaint_after(std::time::Duration::from_millis(250));
        egui::Area::new(egui::Id::unique("toasts"))
            .anchor(egui::Align2::CENTER_BOTTOM, [0.0, -24.0])
            .interactable(false)
            .show(ctx, |ui| {
                for t in &self.toasts {
                    egui::Frame::new()
                        .fill(palette.panel)
                        .stroke(egui::Stroke::new(1.0, palette.panel_border))
                        .corner_radius(4)
                        .inner_margin(egui::Margin::symmetric(14, 8))
                        .show(ui, |ui| ui.label(egui::RichText::new(&t.text).color(palette.text)));
                    ui.add_space(6.0);
                }
            });
    }
}

impl eframe::App for App {
    fn on_exit(&mut self, _gl: Option<&eframe::glow::Context>) {
        self.save_progress();
        self.save_settings();
    }

    fn ui(&mut self, ui: &mut egui::Ui, _frame: &mut eframe::Frame) {
        let ctx = ui.ctx().clone();
        self.drain_messages(&ctx);
        let dropped: Vec<PathBuf> = ctx.input(|i| {
            i.raw.dropped_files.iter().map(|f| f.path().to_path_buf()).filter(|p| !p.as_os_str().is_empty()).collect()
        });
        #[cfg(debug_assertions)]
        let dropped: Vec<PathBuf> = dropped.into_iter().chain(crate::debug_shot::startup_import()).collect();
        if !dropped.is_empty() {
            self.start_import(&ctx, dropped);
        }
        #[cfg(debug_assertions)]
        crate::debug_shot::script(self, &ctx);
        let palette = Self::ui_palette(&ctx);
        let now = ctx.input(|i| i.time);
        let mut back = false;
        match &mut self.screen {
            Screen::Library => {
                self.use_palette(&ctx, palette);
                crate::library_view::show(self, ui, &palette);
            }
            Screen::Reader(r) => {
                let chrome = theme::reader_colors(self.settings.theme).chrome;
                if self.applied_palette != Some(chrome) {
                    theme::apply(&ctx, &chrome);
                    self.applied_palette = Some(chrome);
                }
                let before = self.settings;
                back = matches!(crate::reader::view::show(r, ui, &mut self.settings), ReaderAction::Back);
                if self.settings != before {
                    let _ = self.settings.save(&self.settings_path);
                }
                if let Some(t) = r.dirty_since {
                    if now - t > 0.5 {
                        self.save_progress();
                    } else {
                        ctx.request_repaint_after(std::time::Duration::from_millis(550));
                    }
                }
            }
        }
        if back {
            self.close_reader();
        }
        self.show_toasts(&ctx, &palette);
        #[cfg(debug_assertions)]
        crate::debug_shot::tick(&ctx);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn poisoned_library_lock_still_opens() {
        let dir = std::env::temp_dir().join(format!("epub-reader-poison-{}", std::process::id()));
        let lib = Arc::new(Mutex::new(Library::open(&dir)));
        let l2 = lib.clone();
        let _ = std::thread::spawn(move || {
            let _g = l2.lock().unwrap();
            panic!("import blew up");
        })
        .join();
        assert!(lib.is_poisoned());
        assert!(lock_library(&lib).sorted().is_empty());
        assert!(try_lock_library(&lib).is_some());
    }
}
