use crate::error::EpubError;
use std::collections::HashMap;
use std::fs::File;
use std::io::Read;
use std::path::Path;

/// An open EPUB zip. Reading needs `&mut self` because the zip reader seeks.
pub struct EpubArchive {
    zip: zip::ZipArchive<File>,
    sizes: HashMap<String, u64>,
}

impl EpubArchive {
    pub fn open(path: &Path) -> Result<Self, EpubError> {
        let file = File::open(path)?;
        let mut zip = zip::ZipArchive::new(file).map_err(|_| EpubError::NotZip)?;
        let mut sizes = HashMap::with_capacity(zip.len());
        for i in 0..zip.len() {
            if let Ok(f) = zip.by_index_raw(i) && let Ok(name) = f.name() {
                sizes.insert(name.into_owned(), f.size());
            }
        }
        Ok(Self { zip, sizes })
    }

    pub fn read(&mut self, entry: &str) -> Option<Vec<u8>> {
        let mut f = self.zip.by_name(entry).ok()?;
        // The declared size comes from the zip and may be forged: never pre-allocate more than 16 MiB.
        let mut buf = Vec::with_capacity((f.size() as usize).min(16 << 20));
        f.read_to_end(&mut buf).ok()?;
        Some(buf)
    }

    pub fn read_string(&mut self, entry: &str) -> Option<String> {
        let bytes = self.read(entry)?;
        Some(String::from_utf8(bytes).unwrap_or_else(|e| String::from_utf8_lossy(e.as_bytes()).into_owned()))
    }

    pub fn has(&self, entry: &str) -> bool {
        self.sizes.contains_key(entry)
    }

    /// Uncompressed size.
    pub fn size_of(&self, entry: &str) -> Option<u64> {
        self.sizes.get(entry).copied()
    }
}
