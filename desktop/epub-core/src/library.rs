//! The user's books on disk: `books/<id>.epub`, `covers/<id>.png`, `library.json`.
use crate::archive::EpubArchive;
use crate::error::EpubError;
use crate::parser::parse_structure;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};
use std::time::{SystemTime, UNIX_EPOCH};

const COVER_MAX_HEIGHT: u32 = 360;

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize, Default)]
#[serde(default)]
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

#[derive(Serialize)]
struct LibraryFile<'a> {
    books: &'a [BookRecord],
}

/// Read side of `library.json`: records are parsed one by one so a bad one doesn't sink the rest.
#[derive(Deserialize, Default)]
#[serde(default)]
struct RawLibraryFile {
    books: Vec<serde_json::Value>,
}

/// Import staging files older than this are leftovers of a crash.
const STALE_PART_AGE: std::time::Duration = std::time::Duration::from_secs(3600);

/// A book copied and parsed but not yet in the library. Dropping it deletes its staged file.
pub struct StagedImport {
    part: PathBuf,
    id: String,
    title: String,
    author: Option<String>,
    chapter_count: usize,
    cover_png: Option<Vec<u8>>,
}

impl Drop for StagedImport {
    fn drop(&mut self) {
        let _ = std::fs::remove_file(&self.part);
    }
}

/// Cover scaled to at most `COVER_MAX_HEIGHT` tall, PNG-encoded; None if it cannot be decoded.
fn cover_thumbnail(bytes: &[u8]) -> Option<Vec<u8>> {
    let img = image::load_from_memory(bytes).ok()?;
    let img = if img.height() > COVER_MAX_HEIGHT {
        let w = (img.width() as u64 * COVER_MAX_HEIGHT as u64 / img.height() as u64).max(1) as u32;
        img.resize_exact(w, COVER_MAX_HEIGHT, image::imageops::FilterType::Lanczos3)
    } else {
        img
    };
    let mut out = std::io::Cursor::new(Vec::new());
    img.to_rgba8().write_to(&mut out, image::ImageFormat::Png).ok()?;
    Some(out.into_inner())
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
    let mut f = std::fs::File::create(&tmp)?;
    f.write_all(bytes)?;
    // Flush to disk before the rename, or a power cut can leave a renamed but empty file.
    f.sync_all()?;
    drop(f);
    std::fs::rename(&tmp, path)
}

impl Library {
    /// Loads `library.json` under `root`. Records that don't parse are dropped; if anything was
    /// dropped (or the whole file is unreadable) the original is first copied to a fresh
    /// `library.json.bak[.N]`, so nothing is lost when the next save rewrites the file.
    /// Also deletes import staging files left behind by a crash.
    pub fn open(root: &Path) -> Library {
        Self::remove_stale_parts(&root.join("books"));
        let file = root.join("library.json");
        let books = match std::fs::read(&file) {
            Ok(bytes) => {
                let (books, lossy) = match serde_json::from_slice::<RawLibraryFile>(&bytes) {
                    Ok(raw) => {
                        let total = raw.books.len();
                        let books: Vec<BookRecord> =
                            raw.books.into_iter().filter_map(|v| serde_json::from_value(v).ok()).collect();
                        let lossy = books.len() != total;
                        (books, lossy)
                    }
                    Err(_) => (Vec::new(), true),
                };
                if lossy && std::fs::write(Self::free_backup_path(root), &bytes).is_ok() {
                    // Rewrite the cleaned file now, so the next start doesn't back it up again.
                    let _ = (Library { root: root.to_path_buf(), books: books.clone() }).save();
                }
                books
            }
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => Vec::new(),
            Err(_) => {
                let _ = std::fs::copy(&file, Self::free_backup_path(root));
                Vec::new()
            }
        };
        Library { root: root.to_path_buf(), books }
    }

    /// `library.json.bak`, or `library.json.bak.1`, `.2`, … — the first that doesn't exist.
    fn free_backup_path(root: &Path) -> PathBuf {
        let first = root.join("library.json.bak");
        if !first.exists() {
            return first;
        }
        (1..).map(|n| root.join(format!("library.json.bak.{n}"))).find(|p| !p.exists()).unwrap()
    }

    fn remove_stale_parts(books_dir: &Path) {
        let Ok(entries) = std::fs::read_dir(books_dir) else { return };
        for entry in entries.flatten() {
            let path = entry.path();
            let is_part = path.extension().is_some_and(|e| e == "part");
            let stale = entry
                .metadata()
                .and_then(|m| m.modified())
                .ok()
                .and_then(|t| t.elapsed().ok())
                .is_some_and(|age| age > STALE_PART_AGE);
            if is_part && stale {
                let _ = std::fs::remove_file(path);
            }
        }
    }

    pub fn root(&self) -> &Path {
        &self.root
    }

    fn save(&self) -> std::io::Result<()> {
        let json = serde_json::to_string_pretty(&LibraryFile { books: &self.books })?;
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

    /// Copies, hashes and parses `src` and renders its cover thumbnail. Slow; needs no `Library`,
    /// so callers can run it without holding the library lock, then call [`Self::commit_import`].
    pub fn stage_import(root: &Path, src: &Path) -> Result<StagedImport, ImportError> {
        static SEQ: AtomicU64 = AtomicU64::new(0);
        let books_dir = root.join("books");
        std::fs::create_dir_all(&books_dir)?;
        let n = SEQ.fetch_add(1, Ordering::Relaxed);
        let part = books_dir.join(format!("import-{}-{}-{n}.part", std::process::id(), now_millis()));
        // From here on, dropping `staged` (including on `?`) removes the part file.
        let mut staged =
            StagedImport { part, id: String::new(), title: String::new(), author: None, chapter_count: 0, cover_png: None };
        let mut input = std::fs::File::open(src)?;
        let mut out = std::fs::File::create(&staged.part)?;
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
        staged.id = hasher.finalize().iter().take(8).map(|b| format!("{b:02x}")).collect();
        let stem = src.file_stem().map(|s| s.to_string_lossy().into_owned()).unwrap_or_default();
        let mut archive = EpubArchive::open(&staged.part)?;
        let structure = parse_structure(&mut archive, &stem)?;
        staged.cover_png = structure.cover_path.as_deref().and_then(|p| archive.read(p)).and_then(|b| cover_thumbnail(&b));
        staged.title = structure.title;
        staged.author = structure.author;
        staged.chapter_count = structure.chapters.len();
        Ok(staged)
    }

    /// Adds a staged book (fast: a rename and a JSON save). A book already in the library is
    /// reported as a duplicate and its staged copy discarded.
    pub fn commit_import(&mut self, staged: StagedImport) -> Result<ImportOutcome, ImportError> {
        if let Some(existing) = self.get(&staged.id) {
            return Ok(ImportOutcome::Duplicate(existing.title.clone()));
        }
        let id = staged.id.clone();
        let cover = self.cover_path(&id);
        let has_cover = staged.cover_png.as_ref().is_some_and(|png| {
            std::fs::create_dir_all(cover.parent().unwrap()).is_ok() && std::fs::write(&cover, png).is_ok()
        });
        let dest = self.book_path(&id);
        if let Err(e) = std::fs::rename(&staged.part, &dest) {
            let _ = std::fs::remove_file(&cover);
            return Err(e.into());
        }
        self.books.push(BookRecord {
            id: id.clone(),
            title: staged.title.clone(),
            author: staged.author.clone(),
            chapter_count: staged.chapter_count,
            added_at: now_millis(),
            last_opened_at: None,
            has_cover,
            progress: None,
        });
        if let Err(e) = self.save() {
            self.books.pop();
            let _ = std::fs::remove_file(&dest);
            let _ = std::fs::remove_file(&cover);
            return Err(e.into());
        }
        Ok(ImportOutcome::Added(id))
    }

    /// [`Self::stage_import`] then [`Self::commit_import`].
    pub fn import(&mut self, src: &Path) -> Result<ImportOutcome, ImportError> {
        let staged = Self::stage_import(&self.root, src)?;
        self.commit_import(staged)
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
