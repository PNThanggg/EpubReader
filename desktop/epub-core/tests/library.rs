mod common;
use common::*;
use epub_core::library::*;
use std::path::{Path, PathBuf};

fn book(dir: &Path, name: &str, title: &str, cover_png: Option<&[u8]>) -> PathBuf {
    let opf = opf(
        &[("a", "a.xhtml"), ("img", "cover.png")],
        &["a"],
        title,
        "",
        r#"<meta name="cover" content="img"/>"#,
        None,
    );
    let x = xhtml("<p>a</p>");
    let mut files: Vec<(&str, &[u8])> = vec![("OEBPS/content.opf", opf.as_bytes()), ("OEBPS/a.xhtml", x.as_bytes())];
    if let Some(png) = cover_png {
        files.push(("OEBPS/cover.png", png));
    }
    make_epub_bin(dir, name, &files)
}

fn png(w: u32, h: u32) -> Vec<u8> {
    let img = image::RgbImage::from_pixel(w, h, image::Rgb([200, 30, 30]));
    let mut out = std::io::Cursor::new(Vec::new());
    img.write_to(&mut out, image::ImageFormat::Png).unwrap();
    out.into_inner()
}

fn files_in(dir: &Path) -> Vec<String> {
    std::fs::read_dir(dir).map(|r| r.map(|e| e.unwrap().file_name().to_string_lossy().into_owned()).collect()).unwrap_or_default()
}

#[test]
fn import_adds_book_and_persists() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = book(src.path(), "a.epub", "Sách A", None);
    let mut lib = Library::open(root.path());
    let ImportOutcome::Added(id) = lib.import(&f).unwrap() else { panic!("not added") };
    assert_eq!(id.len(), 16);
    assert!(lib.book_path(&id).exists());
    assert!(lib.book_path(&id).ends_with(format!("books/{id}.epub")));
    let again = Library::open(root.path());
    let rec = again.get(&id).unwrap();
    assert_eq!(rec.title, "Sách A");
    assert_eq!(rec.chapter_count, 1);
    assert!(rec.progress.is_none());
}

#[test]
fn same_bytes_twice_is_duplicate() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = book(src.path(), "a.epub", "Sách A", None);
    let mut lib = Library::open(root.path());
    lib.import(&f).unwrap();
    assert!(matches!(lib.import(&f).unwrap(), ImportOutcome::Duplicate(t) if t == "Sách A"));
    assert_eq!(files_in(&root.path().join("books")).len(), 1);
    assert_eq!(lib.sorted().len(), 1);
}

#[test]
fn invalid_file_leaves_nothing_behind() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = src.path().join("x.epub");
    std::fs::write(&f, "not a zip").unwrap();
    let mut lib = Library::open(root.path());
    assert!(matches!(lib.import(&f), Err(ImportError::Invalid(_))));
    assert!(files_in(&root.path().join("books")).is_empty());
    assert!(lib.sorted().is_empty());
}

#[test]
fn cover_extracted_and_scaled() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = book(src.path(), "a.epub", "C", Some(&png(400, 800)));
    let mut lib = Library::open(root.path());
    let ImportOutcome::Added(id) = lib.import(&f).unwrap() else { panic!() };
    assert!(lib.get(&id).unwrap().has_cover);
    let img = image::open(lib.cover_path(&id)).unwrap();
    assert_eq!((img.width(), img.height()), (180, 360));
}

#[test]
fn broken_cover_is_not_an_import_error() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = book(src.path(), "a.epub", "C", Some(b"garbage"));
    let mut lib = Library::open(root.path());
    let ImportOutcome::Added(id) = lib.import(&f).unwrap() else { panic!() };
    assert!(!lib.get(&id).unwrap().has_cover);
}

#[test]
fn delete_removes_record_and_files() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = book(src.path(), "a.epub", "C", Some(&png(10, 10)));
    let mut lib = Library::open(root.path());
    let ImportOutcome::Added(id) = lib.import(&f).unwrap() else { panic!() };
    lib.delete(&id).unwrap();
    assert!(lib.get(&id).is_none());
    assert!(!lib.book_path(&id).exists());
    assert!(!lib.cover_path(&id).exists());
    assert!(Library::open(root.path()).get(&id).is_none());
}

#[test]
fn sorted_by_last_opened_then_added() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let mut lib = Library::open(root.path());
    let mut ids = vec![];
    for n in ["a", "b", "c"] {
        let f = book(src.path(), &format!("{n}.epub"), n, None);
        let ImportOutcome::Added(id) = lib.import(&f).unwrap() else { panic!() };
        ids.push(id);
        std::thread::sleep(std::time::Duration::from_millis(5));
    }
    lib.mark_opened(&ids[0]);
    let titles: Vec<_> = lib.sorted().iter().map(|b| b.title.clone()).collect();
    assert_eq!(titles, ["a", "c", "b"]);
}

#[test]
fn progress_saved_and_reloaded() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let mut lib = Library::open(root.path());
    let ImportOutcome::Added(id) = lib.import(&book(src.path(), "a.epub", "a", None)).unwrap() else { panic!() };
    lib.set_progress(&id, Progress { chapter: 3, char_offset: 120, percent: 12.5 });
    let p = Library::open(root.path()).get(&id).unwrap().progress.clone().unwrap();
    assert_eq!((p.chapter, p.char_offset, p.percent), (3, 120, 12.5));
}

#[test]
fn corrupt_library_json_starts_empty_with_backup() {
    let root = tempfile::tempdir().unwrap();
    std::fs::write(root.path().join("library.json"), "{oops").unwrap();
    let lib = Library::open(root.path());
    assert!(lib.sorted().is_empty());
    assert!(root.path().join("library.json.bak").exists());
}

#[test]
fn record_missing_new_fields_still_loads() {
    let root = tempfile::tempdir().unwrap();
    std::fs::write(root.path().join("library.json"), r#"{"books":[{"id":"abc","title":"Old"}]}"#).unwrap();
    let lib = Library::open(root.path());
    assert_eq!(lib.get("abc").unwrap().title, "Old");
}

#[test]
fn staging_needs_no_library_and_commit_adds() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = book(src.path(), "a.epub", "Sách A", Some(&png(10, 20)));
    let staged = Library::stage_import(root.path(), &f).unwrap();
    let mut lib = Library::open(root.path());
    let ImportOutcome::Added(id) = lib.commit_import(staged).unwrap() else { panic!() };
    assert!(lib.book_path(&id).exists());
    assert!(lib.get(&id).unwrap().has_cover);
    assert!(lib.cover_path(&id).exists());
}

#[test]
fn committing_a_duplicate_leaves_one_file_and_keeps_cover() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = book(src.path(), "a.epub", "Sách A", Some(&png(10, 20)));
    let first = Library::stage_import(root.path(), &f).unwrap();
    let second = Library::stage_import(root.path(), &f).unwrap();
    let mut lib = Library::open(root.path());
    let ImportOutcome::Added(id) = lib.commit_import(first).unwrap() else { panic!() };
    assert!(matches!(lib.commit_import(second).unwrap(), ImportOutcome::Duplicate(t) if t == "Sách A"));
    assert_eq!(files_in(&root.path().join("books")), [format!("{id}.epub")]);
    assert!(lib.cover_path(&id).exists());
}

#[test]
fn staging_an_invalid_file_leaves_nothing() {
    let src = tempfile::tempdir().unwrap();
    let root = tempfile::tempdir().unwrap();
    let f = src.path().join("x.epub");
    std::fs::write(&f, "nope").unwrap();
    assert!(matches!(Library::stage_import(root.path(), &f), Err(ImportError::Invalid(_))));
    assert!(files_in(&root.path().join("books")).is_empty());
}

#[test]
fn one_bad_record_keeps_the_others() {
    let root = tempfile::tempdir().unwrap();
    std::fs::write(
        root.path().join("library.json"),
        r#"{"books":[{"id":"a","title":"A","progress":{"chapter":3}},{"id":"b","title":7},{"id":"c","title":"C"}]}"#,
    )
    .unwrap();
    let lib = Library::open(root.path());
    let ids: Vec<_> = lib.sorted().into_iter().map(|b| b.id.clone()).collect();
    assert_eq!(ids.len(), 2, "{ids:?}");
    assert_eq!(lib.get("a").unwrap().progress.as_ref().unwrap().chapter, 3);
    assert!(lib.get("c").is_some());
}

#[test]
fn unreadable_library_is_backed_up_not_overwritten() {
    let root = tempfile::tempdir().unwrap();
    std::fs::write(root.path().join("library.json"), [0xff, 0xfe, b'{']).unwrap();
    let mut lib = Library::open(root.path());
    lib.set_progress("x", Progress::default());
    let baks: Vec<_> = files_in(root.path()).into_iter().filter(|f| f.starts_with("library.json.bak")).collect();
    assert_eq!(baks.len(), 1, "{baks:?}");
    assert_eq!(std::fs::read(root.path().join(&baks[0])).unwrap(), [0xff, 0xfe, b'{']);
}

#[test]
fn second_corruption_keeps_first_backup() {
    let root = tempfile::tempdir().unwrap();
    std::fs::write(root.path().join("library.json"), "nope 1").unwrap();
    Library::open(root.path());
    std::fs::write(root.path().join("library.json"), "nope 2").unwrap();
    Library::open(root.path());
    let baks = files_in(root.path()).into_iter().filter(|f| f.starts_with("library.json.bak")).count();
    assert_eq!(baks, 2);
}

#[test]
fn stale_part_files_are_removed_on_open() {
    let root = tempfile::tempdir().unwrap();
    let books = root.path().join("books");
    std::fs::create_dir_all(&books).unwrap();
    let old = books.join("import-1-1-0.part");
    let fresh = books.join("import-2-2-0.part");
    std::fs::write(&old, "x").unwrap();
    std::fs::write(&fresh, "x").unwrap();
    let day_ago = std::time::SystemTime::now() - std::time::Duration::from_secs(86_400);
    std::fs::File::options().write(true).open(&old).unwrap().set_modified(day_ago).unwrap();
    Library::open(root.path());
    assert!(!old.exists());
    assert!(fresh.exists(), "a part file being written right now must survive");
}

#[test]
fn reopening_after_recovery_makes_no_new_backup() {
    let root = tempfile::tempdir().unwrap();
    std::fs::write(root.path().join("library.json"), "nope").unwrap();
    Library::open(root.path());
    Library::open(root.path());
    let baks = files_in(root.path()).into_iter().filter(|f| f.starts_with("library.json.bak")).count();
    assert_eq!(baks, 1);
}
