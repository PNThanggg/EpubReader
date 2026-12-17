use crate::archive::EpubArchive;
use crate::extract::extract_blocks;
use crate::model::{BookStructure, ContentBlock};

/// Blocks of one chapter (a TOC entry), across every spine file it spans. Missing files or an
/// out-of-range chapter give fewer (possibly zero) blocks, never an error.
pub fn load_chapter(archive: &mut EpubArchive, structure: &BookStructure, chapter: usize) -> Vec<ContentBlock> {
    if chapter >= structure.chapters.len() {
        return Vec::new();
    }
    let range = structure.range_of(chapter);
    let mut blocks = Vec::new();
    for i in range.start_spine..=range.end_spine.min(structure.spine.len().saturating_sub(1)) {
        let path = &structure.spine[i].path;
        let Some(html) = archive.read_string(path) else { continue };
        let start = range.start_anchor.as_deref().filter(|_| i == range.start_spine);
        let stop = range.end_anchor.as_deref().filter(|_| i == range.end_spine);
        let exists = |p: &str| archive.has(p);
        blocks.extend(extract_blocks(&html, path, &exists, start, stop));
    }
    blocks
}
