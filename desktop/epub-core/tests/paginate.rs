use epub_core::model::*;
use epub_core::paginate::*;
use std::collections::HashMap;

/// 10 chars per line, fixed line height.
struct Fake {
    line_height: f32,
    images: HashMap<String, f32>,
}

impl Fake {
    fn new() -> Self {
        Fake { line_height: 10.0, images: HashMap::new() }
    }
}

fn lines(len: usize, lh: f32) -> TextLines {
    let n = len.div_ceil(10);
    TextLines {
        tops: (0..n).map(|i| i as f32 * lh).collect(),
        bottoms: (0..n).map(|i| (i + 1) as f32 * lh).collect(),
        starts: (0..n).map(|i| i * 10).collect(),
        ends: (0..n).map(|i| len.min((i + 1) * 10)).collect(),
    }
}

impl BlockMeasurer for Fake {
    fn measure(&self, _index: usize, block: &ContentBlock) -> Measured {
        match block {
            ContentBlock::Paragraph(t) | ContentBlock::Heading { text: t, .. } => {
                Measured::Text(lines(t.text.chars().count(), self.line_height))
            }
            ContentBlock::Image(p) => Measured::Image { height: self.images[p] },
            ContentBlock::Separator => Measured::Separator { height: 4.0 },
        }
    }
}

fn p(n: usize) -> ContentBlock {
    ContentBlock::Paragraph(StyledText { text: "x".repeat(n), spans: vec![] })
}
fn h(n: usize) -> ContentBlock {
    ContentBlock::Heading { level: 1, text: StyledText { text: "x".repeat(n), spans: vec![] } }
}
fn t(block: usize, first_line: usize, last_line: usize) -> Fragment {
    Fragment::Text { block, first_line, last_line }
}
fn run(blocks: Vec<ContentBlock>, page_height: f32, spacing: f32, m: &Fake) -> PaginatedChapter {
    paginate(7, blocks, m, page_height, spacing)
}

#[test]
fn paragraphs_fill_pages_in_order() {
    let c = run(vec![p(25), p(25), p(25)], 65.0, 0.0, &Fake::new());
    assert_eq!(c.pages.len(), 2);
    assert_eq!(c.pages[0].fragments, [t(0, 0, 2), t(1, 0, 2)]);
    assert_eq!(c.pages[1].fragments, [t(2, 0, 2)]);
    assert_eq!(c.pages[1].start_offset, 52);
    assert_eq!(c.chapter, 7);
}

#[test]
fn paragraph_split_across_pages() {
    let c = run(vec![p(100)], 40.0, 0.0, &Fake::new());
    assert_eq!(c.pages.len(), 3);
    assert_eq!(c.pages[1].fragments, [t(0, 4, 7)]);
    assert_eq!(c.pages[1].start_offset, 40);
    assert_eq!(c.text_length, 101);
}

#[test]
fn page_index_for_offset_inside_split_paragraph() {
    let c = run(vec![p(100)], 40.0, 0.0, &Fake::new());
    assert_eq!(c.page_index_for_offset(55), 1);
    assert_eq!(c.page_index_for_offset(80), 2);
    assert_eq!(c.page_index_for_offset(0), 0);
    assert_eq!(c.page_index_for_offset(9999), 2);
}

#[test]
fn settled_page_keeps_the_saved_offset_it_contains() {
    let c = run(vec![p(200)], 40.0, 0.0, &Fake::new());
    assert_eq!(c.offset_for_settled_page(2, 95), 95);
    assert_eq!(c.offset_for_settled_page(3, 95), 120);
    assert_eq!(c.offset_for_settled_page(1, 95), 40);
    let bigger = run(vec![p(200)], 30.0, 0.0, &Fake::new());
    assert_eq!(bigger.page_index_for_offset(c.offset_for_settled_page(2, 95)), 3);
}

#[test]
fn empty_chapter_has_one_page() {
    let c = run(vec![], 100.0, 0.0, &Fake::new());
    assert_eq!(c.pages, [Page { fragments: vec![], start_offset: 0 }]);
    assert_eq!(c.text_length, 0);
}

#[test]
fn tall_image_is_scaled_to_page() {
    let mut m = Fake::new();
    m.images.insert("a.jpg".into(), 500.0);
    let c = run(vec![p(10), ContentBlock::Image("a.jpg".into()), p(10)], 100.0, 0.0, &m);
    assert_eq!(c.pages[1].fragments, [Fragment::Image { block: 1, height: 100.0 }]);
    assert_eq!(c.pages.len(), 3);
    assert_eq!(c.pages[1].start_offset, 11);
}

#[test]
fn heading_not_orphaned_at_page_bottom() {
    let c = run(vec![p(70), h(5), p(30)], 80.0, 0.0, &Fake::new());
    assert_eq!(c.pages[0].fragments, [t(0, 0, 6)]);
    assert_eq!(c.pages[1].fragments, [t(1, 0, 0), t(2, 0, 2)]);
}

#[test]
fn spacing_not_added_at_top_of_page() {
    assert_eq!(run(vec![p(40), p(40)], 85.0, 5.0, &Fake::new()).pages.len(), 1);
    let split = run(vec![p(40), p(40)], 84.0, 5.0, &Fake::new());
    assert_eq!(split.pages.len(), 2);
    assert_eq!(split.pages[0].fragments, [t(0, 0, 3), t(1, 0, 2)]);
    assert_eq!(split.pages[1].fragments, [t(1, 3, 3)]);
}

#[test]
fn line_taller_than_page_does_not_loop() {
    let c = run(vec![p(30)], 5.0, 0.0, &Fake::new());
    assert_eq!(c.pages.len(), 3);
    assert_eq!(c.pages[2].fragments, [t(0, 2, 2)]);
}

#[test]
fn separator_and_image_are_one_character_each() {
    let mut m = Fake::new();
    m.images.insert("a.jpg".into(), 10.0);
    let c = run(vec![ContentBlock::Separator, ContentBlock::Image("a.jpg".into()), p(5)], 100.0, 0.0, &m);
    assert_eq!(c.text_length, 8);
    assert_eq!(c.pages[0].fragments, [Fragment::Separator { block: 0 }, Fragment::Image { block: 1, height: 10.0 }, t(2, 0, 0)]);
}

#[test]
fn block_length_counts_chars_not_bytes() {
    assert_eq!(block_length(&ContentBlock::Paragraph(StyledText { text: "Đạo".into(), spans: vec![] })), 4);
}
