#![allow(dead_code)]
use std::io::Write;
use std::path::{Path, PathBuf};

/// Writes a zip at `dir/test.epub` holding `files` (entry path, text content).
pub fn make_epub(dir: &Path, files: &[(&str, &str)]) -> PathBuf {
    make_epub_named(dir, "test.epub", files)
}

pub fn make_epub_named(dir: &Path, name: &str, files: &[(&str, &str)]) -> PathBuf {
    let path = dir.join(name);
    let mut zip = zip::ZipWriter::new(std::fs::File::create(&path).unwrap());
    let opts = zip::write::SimpleFileOptions::default();
    for (entry, content) in files {
        zip.start_file(*entry, opts).unwrap();
        zip.write_all(content.as_bytes()).unwrap();
    }
    zip.finish().unwrap();
    path
}

/// The real sample book shared with the Android tests; None when absent (it is git-ignored).
pub fn sample_epub() -> Option<PathBuf> {
    let p = Path::new(env!("CARGO_MANIFEST_DIR")).join("../../samples/Trận Vấn Trường Sinh - Quan Hư.epub");
    if p.exists() {
        Some(p)
    } else {
        eprintln!("sample EPUB missing, skipping: {}", p.display());
        None
    }
}

pub const CONTAINER: &str = r#"<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles></container>"#;
