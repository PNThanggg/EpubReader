mod common;
use common::*;
use epub_core::archive::EpubArchive;
use epub_core::chapter::load_chapter;
use epub_core::extract::extract_blocks;
use epub_core::model::*;
use epub_core::parser::parse_book;
use std::path::Path;

fn load(f: &Path, chapter: usize) -> Vec<ContentBlock> {
    let s = parse_book(f).unwrap();
    let mut a = EpubArchive::open(f).unwrap();
    load_chapter(&mut a, &s, chapter)
}

fn single(body: &str, extra: &[(&str, &str)]) -> Vec<ContentBlock> {
    let d = tempfile::tempdir().unwrap();
    let opf = opf(&[("a", "Text/a.xhtml")], &["a"], "Test Book", "", "", None);
    let x = xhtml(body);
    let mut files = vec![("OEBPS/content.opf", opf.as_str()), ("OEBPS/Text/a.xhtml", x.as_str())];
    files.extend_from_slice(extra);
    load(&make_epub(d.path(), &files), 0)
}

fn texts(blocks: &[ContentBlock]) -> Vec<String> {
    blocks
        .iter()
        .map(|b| match b {
            ContentBlock::Paragraph(t) => t.text.clone(),
            ContentBlock::Heading { text, .. } => format!("H:{}", text.text),
            ContentBlock::Image(p) => format!("IMG:{p}"),
            ContentBlock::Separator => "HR".into(),
        })
        .collect()
}

fn span(start: usize, end: usize, style: InlineStyle) -> StyleSpan {
    StyleSpan { start, end, style }
}

#[test]
fn sample_chapter_one_blocks() {
    let Some(p) = sample_epub() else { return };
    let s = parse_book(&p).unwrap();
    let c1 = s.chapters.iter().position(|c| c.title == "Chương 1: Mặc Hoạ").unwrap();
    let mut a = EpubArchive::open(&p).unwrap();
    let t = std::time::Instant::now();
    let blocks = load_chapter(&mut a, &s, c1);
    eprintln!("chapter load: {:?}", t.elapsed());
    assert_eq!(blocks[0], ContentBlock::Heading { level: 1, text: StyledText { text: "Chương 1: Mặc Hoạ".into(), spans: vec![] } });
    assert_eq!(texts(&blocks[1..2]), ["Đạo Lịch ngày mùng 10 tháng 9 năm 20022."]);
    assert!(blocks.len() > 50);
}

#[test]
fn inline_styles_become_spans() {
    let b = single("<p>a <b>bc</b> <i>d</i></p>", &[]);
    let ContentBlock::Paragraph(t) = &b[0] else { panic!() };
    assert_eq!(t.text, "a bc d");
    assert_eq!(t.spans, [span(2, 4, InlineStyle::Bold), span(5, 6, InlineStyle::Italic)]);
}

#[test]
fn vietnamese_spans_use_char_indices() {
    let b = single("<p>Đạo <b>tâm</b> <sup>1</sup></p>", &[]);
    let ContentBlock::Paragraph(t) = &b[0] else { panic!() };
    assert_eq!(t.text, "Đạo tâm 1");
    assert_eq!(t.spans, [span(4, 7, InlineStyle::Bold), span(8, 9, InlineStyle::Superscript)]);
}

#[test]
fn br_inside_paragraph_is_newline() {
    assert_eq!(texts(&single("<p>x<br/>y</p><br/><p>z</p>", &[])), ["x\ny", "z"]);
}

#[test]
fn whitespace_collapsed_and_empty_dropped() {
    assert_eq!(texts(&single("<p>  a \n  b </p><p>   </p>", &[])), ["a b"]);
}

#[test]
fn headings_lists_and_rules() {
    assert_eq!(
        texts(&single("<h2>T</h2><ul><li>one</li></ul><hr/><div>after</div>", &[])),
        ["H:T", "• one", "HR", "after"]
    );
}

#[test]
fn heading_level_kept() {
    let b = single("<h3>X</h3>", &[]);
    assert!(matches!(&b[0], ContentBlock::Heading { level: 3, .. }));
}

#[test]
fn scripts_and_styles_skipped() {
    assert_eq!(texts(&single("<style>p{}</style><script>x()</script><p>ok</p>", &[])), ["ok"]);
}

#[test]
fn anchors_cut_chapters() {
    let d = tempfile::tempdir().unwrap();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("ncx", "toc.ncx")], &["a"], "Test Book", "", "", Some("ncx"))),
        ("OEBPS/toc.ncx", &ncx(&[("A", "a.xhtml#c1"), ("B", "a.xhtml#c2")])),
        ("OEBPS/a.xhtml", &xhtml(r#"<p>intro</p><h2 id="c1">A</h2><p>1</p><h2 id="c2">B</h2><p>2</p>"#)),
    ]);
    assert_eq!(texts(&load(&f, 0)), ["intro"]);
    assert_eq!(texts(&load(&f, 1)), ["H:A", "1"]);
    assert_eq!(texts(&load(&f, 2)), ["H:B", "2"]);
}

#[test]
fn anchor_missing_from_file_is_ignored() {
    let d = tempfile::tempdir().unwrap();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("ncx", "toc.ncx")], &["a"], "Test Book", "", "", Some("ncx"))),
        ("OEBPS/toc.ncx", &ncx(&[("A", "a.xhtml#nope")])),
        ("OEBPS/a.xhtml", &xhtml("<p>1</p><p>2</p>")),
    ]);
    // chapter 0 = book-title chapter ending at #nope (absent -> to end of file); chapter 1 starts at #nope (absent -> whole file)
    assert_eq!(texts(&load(&f, 0)), ["1", "2"]);
    assert_eq!(texts(&load(&f, 1)), ["1", "2"]);
}

#[test]
fn chapter_spanning_two_files() {
    let d = tempfile::tempdir().unwrap();
    let f = make_epub(d.path(), &[
        ("OEBPS/content.opf", &opf(&[("a", "a.xhtml"), ("b", "b.xhtml"), ("c", "c.xhtml"), ("ncx", "toc.ncx")], &["a", "b", "c"], "T", "", "", Some("ncx"))),
        ("OEBPS/toc.ncx", &ncx(&[("One", "a.xhtml"), ("Two", "c.xhtml")])),
        ("OEBPS/a.xhtml", &xhtml("<p>a</p>")),
        ("OEBPS/b.xhtml", &xhtml("<p>b</p>")),
        ("OEBPS/c.xhtml", &xhtml("<p>c</p>")),
    ]);
    assert_eq!(texts(&load(&f, 0)), ["a", "b"]);
    assert_eq!(texts(&load(&f, 1)), ["c"]);
}

#[test]
fn missing_image_is_skipped() {
    assert_eq!(texts(&single(r#"<p>x</p><img src="nope.png"/>"#, &[])), ["x"]);
}

#[test]
fn image_path_resolved_relative_to_file() {
    assert_eq!(
        texts(&single(r#"<p>x<img src="../Images/x.jpg"/>y</p>"#, &[("OEBPS/Images/x.jpg", "jpg")])),
        ["x", "IMG:OEBPS/Images/x.jpg", "y"]
    );
}

#[test]
fn svg_cover_image() {
    let body = r#"<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink"><image xlink:href="../cover.jpg"/></svg>"#;
    assert_eq!(texts(&single(body, &[("OEBPS/cover.jpg", "jpg")])), ["IMG:OEBPS/cover.jpg"]);
}

#[test]
fn missing_spine_file_yields_empty_chapter() {
    let s = BookStructure {
        title: "t".into(),
        author: None,
        cover_path: None,
        spine: vec![SpineItem { path: "OEBPS/gone.xhtml".into(), size_bytes: 1 }],
        chapters: vec![ChapterRef { title: "c".into(), start_spine: 0, start_anchor: None }],
    };
    let d = tempfile::tempdir().unwrap();
    let f = make_epub(d.path(), &[("OEBPS/x.xhtml", "<p>x</p>")]);
    let mut a = EpubArchive::open(&f).unwrap();
    assert!(load_chapter(&mut a, &s, 0).is_empty());
    assert!(load_chapter(&mut a, &s, 5).is_empty());
}

#[test]
fn extract_blocks_direct_call() {
    let b = extract_blocks("<html><body><p>x</p></body></html>", "a.xhtml", &|_| false, None, None);
    assert_eq!(texts(&b), ["x"]);
}
