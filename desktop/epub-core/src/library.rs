//! The user's books on disk: `books/<id>.epub`, `covers/<id>.png`, `library.json`.
use crate::archive::EpubArchive;
use crate::error::EpubError;
use crate::parser::parse_structure;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

const COVER_MAX_HEIGHT: u32 = 360;

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize, Default)]
pub struct Progress {
    pub chapter: usize,
    pub char_offset: usize,
    pub percent: f32,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize, Default)]
#[serde(default)]
pub struct BookRecord {
    /// First 16 hex chars of the file's SHA-256.
    pub id: String,
    pub title: String,
    pub author: Option<String>,
    pub chapter_count: usize,
    /// Unix millis.
    pub added_at: i64,
    pub last_opened_at: Option<i64>,
    pub has_cover: bool,
    pub progress: Option<Progress>,
}

#[derive(Debug, PartialEq)]
pub enum ImportOutcome {
    Added(String),
    /// Title of the book already in the library.
    Duplicate(String),
}

#[derive(thiserror::Error, Debug)]
pub enum ImportError {
    #[error("not a readable EPUB: {0}")]
    Invalid(#[from] EpubError),
    #[error(transparent)]
    Io(#[from] std::io::Error),
}

#[derive(Serialize, Deserialize, Default)]
struct LibraryFile {
    books: Vec<BookRecord>,
}

pub struct Library {
    root: PathBuf,
    books: Vec<BookRecord>,
}

fn now_millis() -> i64 {
    SystemTime::now().duration_since(UNIX_EPOCH).map(|d| d.as_millis() as i64).unwrap_or(0)
}

/// Writes `path.tmp` then renames it over `path`, so a crash never leaves a half-written file.
pub(crate) fn write_atomic(path: &Path, bytes: &[u8]) -> std::io::Result<()> {
    if let Some(dir) = path.parent() {
        std::fs::create_dir_all(dir)?;
    }
    let mut tmp = path.as_os_str().to_owned();
    tmp.push(".tmp");
    let tmp = PathBuf::from(tmp);
    std::fs::File::create(&tmp)?.write_all(bytes)?;
    std::fs::rename(&tmp, path)
}

impl Library {
    /// Loads `library.json` under `root`; a corrupt file is moved to `library.json.bak` and the
    /// library starts empty.
    pub fn open(root: &Path) -> Library {
        let file = root.join("library.json");
        let books = match std::fs::read_to_string(&file) {
            Ok(text) => match serde_json::from_str::<LibraryFile>(&text) {
                Ok(f) => f.books,
                Err(_) => {
                    let _ = std::fs::rename(&file, root.join("library.json.bak"));
                    Vec::new()
                }
            },
            Err(_) => Vec::new(),
        };
        Library { root: root.to_path_buf(), books }
    }

    pub fn root(&self) -> &Path {
        &self.root
    }

    fn save(&self) -> std::io::Result<()> {
        let json = serde_json::to_string_pretty(&LibraryFile { books: self.books.clone() })?;
        write_atomic(&self.root.join("library.json"), json.as_bytes())
    }

    pub fn book_path(&self, id: &str) -> PathBuf {
        self.root.join("books").join(format!("{id}.epub"))
    }

    pub fn cover_path(&self, id: &str) -> PathBuf {
        self.root.join("covers").join(format!("{id}.png"))
    }

    pub fn get(&self, id: &str) -> Option<&BookRecord> {
        self.books.iter().find(|b| b.id == id)
    }

    /// Most recently opened first (never-opened last), then most recently added.
    pub fn sorted(&self) -> Vec<&BookRecord> {
        let mut v: Vec<&BookRecord> = self.books.iter().collect();
        v.sort_by(|a, b| {
            b.last_opened_at
                .unwrap_or(i64::MIN)
                .cmp(&a.last_opened_at.unwrap_or(i64::MIN))
                .then(b.added_at.cmp(&a.added_at))
        });
        v
    }

    pub fn import(&mut self, src: &Path) -> Result<ImportOutcome, ImportError> {
        let books_dir = self.root.join("books");
        std::fs::create_dir_all(&books_dir)?;
        let part = books_dir.join(format!("import-{}-{}.part", std::process::id(), now_millis()));
        let result = self.import_via(src, &part);
        let _ = std::fs::remove_file(&part);
        result
    }

    fn import_via(&mut self, src: &Path, part: &Path) -> Result<ImportOutcome, ImportError> {
        let mut input = std::fs::File::open(src)?;
        let mut out = std::fs::File::create(part)?;
        let mut hasher = Sha256::new();
        let mut buf = vec![0u8; 64 * 1024];
        loop {
            let n = input.read(&mut buf)?;
            if n == 0 {
                break;
            }
            hasher.update(&buf[..n]);
            out.write_all(&buf[..n])?;
        }
        drop(out);
        let id: String = hasher.finalize().iter().take(8).map(|b| format!("{b:02x}")).collect();
        if let Some(existing) = self.get(&id) {
            return Ok(ImportOutcome::Duplicate(existing.title.clone()));
        }
        let stem = src.file_stem().map(|s| s.to_string_lossy().into_owned()).unwrap_or_default();
        let mut archive = EpubArchive::open(part)?;
        let structure = parse_structure(&mut archive, &stem)?;
        let has_cover = structure
            .cover_path
            .as_deref()
            .and_then(|p| archive.read(p))
            .is_some_and(|bytes| self.write_cover(&id, &bytes).is_ok());
        drop(archive);
        let dest = self.book_path(&id);
        if let Err(e) = std::fs::rename(part, &dest) {
            let _ = std::fs::remove_file(self.cover_path(&id));
            return Err(e.into());
        }
        self.books.push(BookRecord {
            id: id.clone(),
            title: structure.title,
            author: structure.author,
            chapter_count: structure.chapters.len(),
            added_at: now_millis(),
            last_opened_at: None,
            has_cover,
            progress: None,
        });
        if let Err(e) = self.save() {
            self.books.pop();
            let _ = std::fs::remove_file(&dest);
            let _ = std::fs::remove_file(self.cover_path(&id));
            return Err(e.into());
        }
        Ok(ImportOutcome::Added(id))
    }

    fn write_cover(&self, id: &str, bytes: &[u8]) -> Result<(), Box<dyn std::error::Error>> {
        let img = image::load_from_memory(bytes)?;
        let img = if img.height() > COVER_MAX_HEIGHT {
            let w = (img.width() as u64 * COVER_MAX_HEIGHT as u64 / img.height() as u64).max(1) as u32;
            img.resize_exact(w, COVER_MAX_HEIGHT, image::imageops::FilterType::Lanczos3)
        } else {
            img
        };
        let path = self.cover_path(id);
        std::fs::create_dir_all(path.parent().unwrap())?;
        img.to_rgba8().save_with_format(&path, image::ImageFormat::Png)?;
        Ok(())
    }

    pub fn delete(&mut self, id: &str) -> std::io::Result<()> {
        self.books.retain(|b| b.id != id);
        self.save()?;
        for p in [self.book_path(id), self.cover_path(id)] {
            match std::fs::remove_file(&p) {
                Err(e) if e.kind() != std::io::ErrorKind::NotFound => return Err(e),
                _ => {}
            }
        }
        Ok(())
    }

    pub fn mark_opened(&mut self, id: &str) {
        if let Some(b) = self.books.iter_mut().find(|b| b.id == id) {
            b.last_opened_at = Some(now_millis());
            let _ = self.save();
        }
    }

    pub fn set_progress(&mut self, id: &str, p: Progress) {
        if let Some(b) = self.books.iter_mut().find(|b| b.id == id) {
            b.progress = Some(p);
            let _ = self.save();
        }
    }
}
