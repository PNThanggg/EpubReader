#![allow(dead_code)]
use std::io::Write;
use std::path::{Path, PathBuf};

/// Writes a zip at `dir/test.epub` holding `files` (entry path, text content).
pub fn make_epub(dir: &Path, files: &[(&str, &str)]) -> PathBuf {
    make_epub_named(dir, "test.epub", files)
}

pub fn make_epub_named(dir: &Path, name: &str, files: &[(&str, &str)]) -> PathBuf {
    let bin: Vec<(&str, &[u8])> = files.iter().map(|(p, c)| (*p, c.as_bytes())).collect();
    make_epub_bin(dir, name, &bin)
}

pub fn make_epub_bin(dir: &Path, name: &str, files: &[(&str, &[u8])]) -> PathBuf {
    let path = dir.join(name);
    let mut zip = zip::ZipWriter::new(std::fs::File::create(&path).unwrap());
    let opts = zip::write::SimpleFileOptions::default();
    let mut all: Vec<(&str, &[u8])> = vec![("mimetype", b"application/epub+zip")];
    if !files.iter().any(|(p, _)| *p == "META-INF/container.xml") {
        all.push(("META-INF/container.xml", CONTAINER.as_bytes()));
    }
    all.extend_from_slice(files);
    for (entry, content) in &all {
        zip.start_file(*entry, opts).unwrap();
        zip.write_all(content).unwrap();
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

/// OPF with manifest items (id, href; media-type guessed) and a spine of the given ids.
pub fn opf(items: &[(&str, &str)], spine: &[&str], title: &str, extra_manifest: &str, extra_meta: &str, toc_id: Option<&str>) -> String {
    let manifest: String = items
        .iter()
        .map(|(id, href)| {
            let t = if href.ends_with(".ncx") {
                "application/x-dtbncx+xml"
            } else if href.ends_with(".jpg") {
                "image/jpeg"
            } else if href.ends_with(".png") {
                "image/png"
            } else {
                "application/xhtml+xml"
            };
            format!(r#"<item id="{id}" href="{href}" media-type="{t}"/>"#)
        })
        .collect();
    let refs: String = spine.iter().map(|i| format!(r#"<itemref idref="{i}"/>"#)).collect();
    let toc = toc_id.map(|t| format!(r#" toc="{t}""#)).unwrap_or_default();
    format!(
        r#"<?xml version="1.0"?>
<package xmlns="http://www.idpf.org/2007/opf" version="2.0">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>{title}</dc:title>{extra_meta}</metadata>
  <manifest>{manifest}{extra_manifest}</manifest>
  <spine{toc}>{refs}</spine>
</package>"#
    )
}

pub fn ncx(points: &[(&str, &str)]) -> String {
    let body: String = points
        .iter()
        .map(|(l, s)| format!(r#"<navPoint><navLabel><text>{l}</text></navLabel><content src="{s}"/></navPoint>"#))
        .collect();
    format!(r#"<?xml version="1.0"?><ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><navMap>{body}</navMap></ncx>"#)
}

pub fn xhtml(body: &str) -> String {
    format!(r#"<?xml version="1.0" encoding="utf-8"?><html xmlns="http://www.w3.org/1999/xhtml"><head><title>t</title></head><body>{body}</body></html>"#)
}
