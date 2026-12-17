//! Splits a chapter's blocks into pages. Port of the Android `Paginator`.
use crate::model::ContentBlock;

/// Per-line geometry of a laid-out text block. Offsets are char indices inside the block's own text.
#[derive(Debug, Clone, PartialEq, Default)]
pub struct TextLines {
    pub tops: Vec<f32>,
    pub bottoms: Vec<f32>,
    pub starts: Vec<usize>,
    pub ends: Vec<usize>,
}

impl TextLines {
    pub fn line_count(&self) -> usize {
        self.tops.len()
    }
}

#[derive(Debug, Clone, PartialEq)]
pub enum Measured {
    Text(TextLines),
    /// Already scaled to the page width.
    Image { height: f32 },
    Separator { height: f32 },
}

impl Measured {
    pub fn height(&self) -> f32 {
        match self {
            Measured::Text(t) => match (t.tops.first(), t.bottoms.last()) {
                (Some(top), Some(bottom)) => bottom - top,
                _ => 0.0,
            },
            Measured::Image { height } | Measured::Separator { height } => *height,
        }
    }
}

pub trait BlockMeasurer {
    fn measure(&self, index: usize, block: &ContentBlock) -> Measured;
}

#[derive(Debug, Clone, PartialEq)]
pub enum Fragment {
    /// Lines `first_line..=last_line` of a text block.
    Text { block: usize, first_line: usize, last_line: usize },
    Image { block: usize, height: f32 },
    Separator { block: usize },
}

/// `start_offset` is the chapter char offset of the first thing on the page.
#[derive(Debug, Clone, PartialEq)]
pub struct Page {
    pub fragments: Vec<Fragment>,
    pub start_offset: usize,
}

#[derive(Debug, Clone)]
pub struct PaginatedChapter {
    pub chapter: usize,
    pub blocks: Vec<ContentBlock>,
    pub measured: Vec<Measured>,
    pub pages: Vec<Page>,
    pub text_length: usize,
}

impl PaginatedChapter {
    /// Index of the last page whose start is at or before `offset`; 0 when none.
    pub fn page_index_for_offset(&self, offset: usize) -> usize {
        self.pages.partition_point(|p| p.start_offset <= offset).saturating_sub(1)
    }

    /// The reading position after landing on `page`. If that page still contains `saved_offset` the
    /// reader has not moved, so the exact offset is kept: snapping to the page start would let every
    /// re-layout drift the position back by up to a page.
    pub fn offset_for_settled_page(&self, page: usize, saved_offset: usize) -> usize {
        let index = page.min(self.pages.len() - 1);
        if self.page_index_for_offset(saved_offset) == index { saved_offset } else { self.pages[index].start_offset }
    }
}

/// Characters a block occupies in the chapter's offset space.
pub fn block_length(block: &ContentBlock) -> usize {
    match block {
        ContentBlock::Paragraph(t) | ContentBlock::Heading { text: t, .. } => t.text.chars().count() + 1,
        ContentBlock::Image(_) | ContentBlock::Separator => 1,
    }
}

struct Builder {
    pages: Vec<Page>,
    current: Vec<Fragment>,
    page_start: usize,
    y: f32,
    spacing: f32,
}

impl Builder {
    fn new_page(&mut self) {
        if !self.current.is_empty() {
            self.pages.push(Page { fragments: std::mem::take(&mut self.current), start_offset: self.page_start });
        }
        self.y = 0.0;
    }

    fn gap(&self) -> f32 {
        if self.current.is_empty() { 0.0 } else { self.spacing }
    }

    fn add(&mut self, fragment: Fragment, offset: usize, height: f32) {
        let gap = self.gap();
        if self.current.is_empty() {
            self.page_start = offset;
        }
        self.current.push(fragment);
        self.y += gap + height;
    }
}

pub fn paginate(
    chapter: usize,
    blocks: Vec<ContentBlock>,
    m: &dyn BlockMeasurer,
    page_height: f32,
    block_spacing: f32,
) -> PaginatedChapter {
    let measured: Vec<Measured> = blocks.iter().enumerate().map(|(i, b)| m.measure(i, b)).collect();
    let mut block_start = Vec::with_capacity(blocks.len());
    let mut total = 0;
    for b in &blocks {
        block_start.push(total);
        total += block_length(b);
    }
    let first_unit_height = |m: &Measured| match m {
        Measured::Text(t) => {
            if t.line_count() == 0 { 0.0 } else { t.bottoms[0] - t.tops[0] }
        }
        other => other.height().min(page_height),
    };

    let mut b = Builder { pages: Vec::new(), current: Vec::new(), page_start: 0, y: 0.0, spacing: block_spacing };
    for (bi, mb) in measured.iter().enumerate() {
        if matches!(blocks[bi], ContentBlock::Heading { .. }) && !b.current.is_empty() {
            let next = measured.get(bi + 1).map(|n| block_spacing + first_unit_height(n)).unwrap_or(0.0);
            if b.y + block_spacing + mb.height() + next > page_height {
                b.new_page();
            }
        }
        match mb {
            Measured::Text(t) => {
                let mut line = 0;
                while line < t.line_count() {
                    let gap = b.gap();
                    let top = t.tops[line];
                    // `last` is one past the last line that fits; `line` means none fit.
                    let mut last = line;
                    while last < t.line_count() && b.y + gap + (t.bottoms[last] - top) <= page_height {
                        last += 1;
                    }
                    if last == line {
                        if !b.current.is_empty() {
                            b.new_page();
                            continue;
                        }
                        last = line + 1;
                    }
                    let last = last - 1;
                    b.add(
                        Fragment::Text { block: bi, first_line: line, last_line: last },
                        block_start[bi] + t.starts[line],
                        t.bottoms[last] - top,
                    );
                    line = last + 1;
                    if line < t.line_count() {
                        b.new_page();
                    }
                }
            }
            other => {
                let height = other.height().min(page_height);
                if !b.current.is_empty() && b.y + b.gap() + height > page_height {
                    b.new_page();
                }
                let fragment = match other {
                    Measured::Image { .. } => Fragment::Image { block: bi, height },
                    _ => Fragment::Separator { block: bi },
                };
                b.add(fragment, block_start[bi], height);
            }
        }
    }
    b.new_page();
    if b.pages.is_empty() {
        b.pages.push(Page { fragments: Vec::new(), start_offset: 0 });
    }
    PaginatedChapter { chapter, blocks, measured, pages: b.pages, text_length: total }
}
