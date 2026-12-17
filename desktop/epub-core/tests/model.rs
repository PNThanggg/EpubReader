use epub_core::model::*;

fn book(chapters: Vec<ChapterRef>, spine: usize) -> BookStructure {
    BookStructure {
        title: "t".into(),
        author: None,
        cover_path: None,
        spine: (0..spine).map(|i| SpineItem { path: format!("c{i}.xhtml"), size_bytes: 10 }).collect(),
        chapters,
    }
}

fn ch(start: usize, anchor: Option<&str>) -> ChapterRef {
    ChapterRef { title: "c".into(), start_spine: start, start_anchor: anchor.map(Into::into) }
}

#[test]
fn last_chapter_runs_to_last_spine() {
    let b = book(vec![ch(0, None), ch(2, None)], 5);
    assert_eq!(b.range_of(1), ChapterRange { start_spine: 2, start_anchor: None, end_spine: 4, end_anchor: None });
}

#[test]
fn next_without_anchor_ends_before_its_file() {
    let b = book(vec![ch(0, None), ch(3, None)], 5);
    assert_eq!(b.range_of(0), ChapterRange { start_spine: 0, start_anchor: None, end_spine: 2, end_anchor: None });
}

#[test]
fn next_with_anchor_ends_at_that_anchor() {
    let b = book(vec![ch(0, Some("a")), ch(1, Some("b"))], 3);
    assert_eq!(
        b.range_of(0),
        ChapterRange { start_spine: 0, start_anchor: Some("a".into()), end_spine: 1, end_anchor: Some("b".into()) }
    );
}
