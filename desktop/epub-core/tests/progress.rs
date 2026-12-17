mod common;
use epub_core::model::*;
use epub_core::progress::*;

fn ch(t: &str, s: usize, a: Option<&str>) -> ChapterRef {
    ChapterRef { title: t.into(), start_spine: s, start_anchor: a.map(Into::into) }
}
fn book(spine: &[(&str, u64)], chapters: Vec<ChapterRef>) -> BookStructure {
    BookStructure {
        title: "t".into(),
        author: None,
        cover_path: None,
        spine: spine.iter().map(|(p, s)| SpineItem { path: (*p).into(), size_bytes: *s }).collect(),
        chapters,
    }
}

#[test]
fn percent_at_chapter_start_and_middle() {
    let w = [100, 100];
    assert!((percent(&w, 1, 0, 10) - 50.0).abs() < 1e-3);
    assert!((percent(&w, 1, 5, 10) - 75.0).abs() < 1e-3);
    assert!((percent(&w, 0, 0, 0) - 0.0).abs() < 1e-3);
    assert_eq!(percent(&[], 0, 0, 0), 0.0);
}

#[test]
fn shared_file_weight_split_evenly() {
    let s = book(&[("a", 300)], vec![ch("1", 0, None), ch("2", 0, Some("b")), ch("3", 0, Some("c"))]);
    assert_eq!(chapter_weights(&s), [100, 100, 100]);
    let r = book(&[("a", 301)], vec![ch("1", 0, None), ch("2", 0, Some("b")), ch("3", 0, Some("c"))]);
    assert_eq!(chapter_weights(&r), [101, 100, 100]);
}

#[test]
fn multi_file_chapter_sums_its_files() {
    let s = book(&[("a", 10), ("b", 20), ("c", 5)], vec![ch("1", 0, None), ch("2", 2, None)]);
    assert_eq!(chapter_weights(&s), [30, 5]);
}

#[test]
fn sample_weights_sum_to_spine_bytes() {
    let Some(p) = common::sample_epub() else { return };
    let s = epub_core::parser::parse_book(&p).unwrap();
    assert_eq!(chapter_weights(&s).iter().sum::<u64>(), s.spine.iter().map(|x| x.size_bytes).sum::<u64>());
}
