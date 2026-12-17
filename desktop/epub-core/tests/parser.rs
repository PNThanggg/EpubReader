mod common;
use common::*;
use epub_core::error::EpubError;
use epub_core::model::ChapterRef;
use epub_core::parser::parse_book;

fn tmp() -> tempfile::TempDir {
    tempfile::tempdir().unwrap()
}

#[test]
fn parses_sample_book() {
    let Some(p) = sample_epub() else { return };
    let b = parse_book(&p).unwrap();
    assert_eq!(b.title, "Trận Vấn Trường Sinh");
    assert_eq!(b.author.as_deref(), Some("Quan Hư"));
    assert_eq!(b.spine.len(), 2073);
    assert!(b.cover_path.as_deref().unwrap().ends_with("cover.jpg"));
    let c1 = b.chapters.iter().position(|c| c.title == "Chương 1: Mặc Hoạ").unwrap();
    assert_eq!(b.spine[b.chapters[c1].start_spine].path, "OEBPS/Text/C1.xhtml");
    assert_eq!(b.chapters.last().unwrap().title, "Chương 2070: Thật hay giả (3)");
    assert_eq!(b.chapters[0].start_spine, 0);
}

#[test]
fn ncx_anchors_split_one_file_into_chapters() {
    let d = tmp();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("ncx", "toc.ncx")], &["a"], "Test Book", "", "", Some("ncx"))),
        ("OEBPS/toc.ncx", &ncx(&[("A", "a.xhtml#c1"), ("B", "a.xhtml#c2")])),
        ("OEBPS/a.xhtml", &xhtml(r#"<h2 id="c1">A</h2><p>1</p><h2 id="c2">B</h2><p>2</p>"#)),
    ]);
    let b = parse_book(&f).unwrap();
    let titles: Vec<_> = b.chapters.iter().map(|c| c.title.as_str()).collect();
    assert_eq!(titles, ["Test Book", "A", "B"]);
    assert_eq!(b.range_of(1).end_anchor.as_deref(), Some("c2"));
    assert_eq!(b.range_of(1).end_spine, 0);
    assert_eq!(b.range_of(0).end_anchor.as_deref(), Some("c1"));
    assert_eq!(b.range_of(2).end_anchor, None);
}

#[test]
fn nav_xhtml_preferred_over_ncx() {
    let d = tmp();
    let nav = xhtml(r#"<nav xmlns:epub="http://www.idpf.org/2007/ops" epub:type="toc"><ol>
        <li><a href="a.xhtml">Nav A</a></li><li><a href="b.xhtml">Nav B</a></li></ol></nav>"#);
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("b", "b.xhtml"), ("ncx", "toc.ncx")], &["a", "b"], "Test Book",
            r#"<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>"#, "", Some("ncx"))),
        ("OEBPS/nav.xhtml", &nav),
        ("OEBPS/toc.ncx", &ncx(&[("Ncx A", "a.xhtml"), ("Ncx B", "b.xhtml")])),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
        ("OEBPS/b.xhtml", &xhtml("<p>b</p>")),
    ]);
    let titles: Vec<_> = parse_book(&f).unwrap().chapters.into_iter().map(|c| c.title).collect();
    assert_eq!(titles, ["Nav A", "Nav B"]);
}

#[test]
fn nav_with_html_entities_still_parses() {
    let d = tmp();
    let nav = xhtml(r#"<nav epub:type="toc"><ol><li><a href="a.xhtml">A&nbsp;1</a></li></ol></nav>"#);
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml")], &["a"], "Test Book",
            r#"<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>"#, "", None)),
        ("OEBPS/nav.xhtml", &nav),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
    ]);
    let b = parse_book(&f).unwrap();
    assert_eq!(b.chapters.len(), 1);
    assert_eq!(b.chapters[0].title, "A\u{a0}1");
}

#[test]
fn no_toc_falls_back_to_spine() {
    let d = tmp();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("b", "b.xhtml"), ("c", "c.xhtml")], &["a", "b", "c"], "Test Book", "", "", None)),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
        ("OEBPS/b.xhtml", &xhtml("<p>b</p>")),
        ("OEBPS/c.xhtml", &xhtml("<p>c</p>")),
    ]);
    let b = parse_book(&f).unwrap();
    let titles: Vec<_> = b.chapters.iter().map(|c| c.title.as_str()).collect();
    assert_eq!(titles, ["Chương 1", "Chương 2", "Chương 3"]);
    assert_eq!(b.chapters.iter().map(|c| c.start_spine).collect::<Vec<_>>(), [0, 1, 2]);
}

#[test]
fn leading_spine_items_get_book_title_chapter() {
    let d = tmp();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("cover", "cover.xhtml"), ("c1", "c1.xhtml"), ("ncx", "toc.ncx")], &["cover", "c1"], "Sách", "", "", Some("ncx"))),
        ("OEBPS/toc.ncx", &ncx(&[("Chương 1", "c1.xhtml")])),
        ("OEBPS/cover.xhtml", &xhtml("<p>cover</p>")),
        ("OEBPS/c1.xhtml", &xhtml("<p>1</p>")),
    ]);
    let b = parse_book(&f).unwrap();
    assert_eq!(b.chapters[0], ChapterRef { title: "Sách".into(), start_spine: 0, start_anchor: None });
    assert_eq!(b.chapters[1], ChapterRef { title: "Chương 1".into(), start_spine: 1, start_anchor: None });
}

#[test]
fn duplicate_and_backward_toc_entries_dropped() {
    let d = tmp();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("b", "b.xhtml"), ("ncx", "toc.ncx")], &["a", "b"], "T", "", "", Some("ncx"))),
        ("OEBPS/toc.ncx", &ncx(&[("A", "a.xhtml"), ("B", "b.xhtml"), ("A again", "a.xhtml"), ("B again", "b.xhtml")])),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
        ("OEBPS/b.xhtml", &xhtml("<p>b</p>")),
    ]);
    let titles: Vec<_> = parse_book(&f).unwrap().chapters.into_iter().map(|c| c.title).collect();
    assert_eq!(titles, ["A", "B"]);
}

#[test]
fn cover_found_by_meta_then_properties_then_name() {
    let d = tmp();
    let by_meta = make_epub_named(d.path(), "m.epub", &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("img1", "pic.jpg")], &["a"], "T", "", r#"<meta name="cover" content="img1"/>"#, None)),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
    ]);
    assert_eq!(parse_book(&by_meta).unwrap().cover_path.as_deref(), Some("OEBPS/pic.jpg"));
    let by_prop = make_epub_named(d.path(), "p.epub", &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml")], &["a"], "T",
            r#"<item id="x" href="i/front.png" media-type="image/png" properties="cover-image"/>"#, "", None)),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
    ]);
    assert_eq!(parse_book(&by_prop).unwrap().cover_path.as_deref(), Some("OEBPS/i/front.png"));
    let by_name = make_epub_named(d.path(), "n.epub", &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("img", "Images/Cover.jpg")], &["a"], "T", "", "", None)),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
    ]);
    assert_eq!(parse_book(&by_name).unwrap().cover_path.as_deref(), Some("OEBPS/Images/Cover.jpg"));
}

#[test]
fn not_a_zip_is_not_zip_error() {
    let d = tmp();
    let f = d.path().join("x.epub");
    std::fs::write(&f, "hello").unwrap();
    assert!(matches!(parse_book(&f), Err(EpubError::NotZip)));
}

#[test]
fn missing_container_is_error() {
    let d = tmp();
    let f = make_epub(d.path(), &[("META-INF/container.xml", "<nope/>")]);
    assert!(matches!(parse_book(&f), Err(EpubError::NoRootfile)));
    let f2 = make_epub_named(d.path(), "b.epub", &[
        ("META-INF/container.xml", r#"<container><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>"#),
    ]);
    assert!(matches!(parse_book(&f2), Err(EpubError::MissingOpf(_))));
}

#[test]
fn spine_items_with_missing_files_are_skipped() {
    let d = tmp();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("gone", "gone.xhtml")], &["gone", "a"], "T", "", "", None)),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
    ]);
    let b = parse_book(&f).unwrap();
    assert_eq!(b.spine.len(), 1);
    let all_missing = make_epub_named(d.path(), "e.epub", &[
        ("OEBPS/content.opf", &opf(&[("gone", "gone.xhtml")], &["gone"], "T", "", "", None)),
    ]);
    assert!(matches!(parse_book(&all_missing), Err(EpubError::EmptySpine)));
}

#[test]
fn missing_title_falls_back_to_file_stem() {
    let d = tmp();
    let f = make_epub_named(d.path(), "Tên file.epub", &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml")], &["a"], "", "", "", None)),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
    ]);
    assert_eq!(parse_book(&f).unwrap().title, "Tên file");
}

#[test]
fn ncx_and_opf_with_html_named_entities_keep_toc() {
    let d = tmp();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("b", "b.xhtml"), ("ncx", "toc.ncx")], &["a", "b"],
            "Book&rsquo;s &hellip;", "", "", Some("ncx"))),
        ("OEBPS/toc.ncx", &ncx(&[("Ch&rsquo;1 &amp; more", "a.xhtml"), ("Ch&mdash;2 &bogus;", "b.xhtml")])),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
        ("OEBPS/b.xhtml", &xhtml("<p>b</p>")),
    ]);
    let b = parse_book(&f).unwrap();
    assert_eq!(b.title, "Book\u{2019}s \u{2026}");
    let titles: Vec<_> = b.chapters.iter().map(|c| c.title.as_str()).collect();
    assert_eq!(titles, ["Ch\u{2019}1 & more", "Ch\u{2014}2 &bogus;"]);
}
