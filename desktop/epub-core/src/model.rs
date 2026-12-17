use serde::{Deserialize, Serialize};

/// One file in reading order. `path` is the full zip entry path, e.g. "OEBPS/Text/C1.xhtml".
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct SpineItem {
    pub path: String,
    pub size_bytes: u64,
}

/// A chapter starts at `start_spine` (optionally at the element with id `start_anchor`)
/// and runs until the next chapter starts.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ChapterRef {
    pub title: String,
    pub start_spine: usize,
    pub start_anchor: Option<String>,
}

/// `end_spine` is inclusive; `end_anchor` is the id to stop before (exclusive), None = to the end of `end_spine`.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ChapterRange {
    pub start_spine: usize,
    pub start_anchor: Option<String>,
    pub end_spine: usize,
    pub end_anchor: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct BookStructure {
    pub title: String,
    pub author: Option<String>,
    pub cover_path: Option<String>,
    pub spine: Vec<SpineItem>,
    pub chapters: Vec<ChapterRef>,
}

impl BookStructure {
    pub fn range_of(&self, chapter: usize) -> ChapterRange {
        let start = &self.chapters[chapter];
        let (end_spine, end_anchor) = match self.chapters.get(chapter + 1) {
            None => (self.spine.len() - 1, None),
            Some(next) if next.start_anchor.is_none() => (next.start_spine - 1, None),
            Some(next) => (next.start_spine, next.start_anchor.clone()),
        };
        ChapterRange { start_spine: start.start_spine, start_anchor: start.start_anchor.clone(), end_spine, end_anchor }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum InlineStyle {
    Bold,
    Italic,
    Underline,
    Superscript,
    Subscript,
}

/// `start..end` are char indices into the owning text.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct StyleSpan {
    pub start: usize,
    pub end: usize,
    pub style: InlineStyle,
}

#[derive(Debug, Clone, PartialEq, Default, Serialize, Deserialize)]
pub struct StyledText {
    pub text: String,
    pub spans: Vec<StyleSpan>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub enum ContentBlock {
    Heading { level: u8, text: StyledText },
    Paragraph(StyledText),
    /// Full zip entry path.
    Image(String),
    Separator,
}
