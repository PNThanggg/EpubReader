use crate::model::BookStructure;

/// Uncompressed bytes each chapter spans; a file shared by several chapters is split evenly between
/// them, the remainder going to the first.
pub fn chapter_weights(s: &BookStructure) -> Vec<u64> {
    let ranges: Vec<_> = (0..s.chapters.len()).map(|c| s.range_of(c)).collect();
    let mut sharers = vec![0u64; s.spine.len()];
    for r in &ranges {
        for n in &mut sharers[r.start_spine..=r.end_spine] {
            *n += 1;
        }
    }
    let mut seen = vec![false; s.spine.len()];
    ranges
        .iter()
        .map(|r| {
            (r.start_spine..=r.end_spine)
                .map(|f| {
                    let size = s.spine[f].size_bytes;
                    let n = sharers[f];
                    let w = size / n + if seen[f] { 0 } else { size % n };
                    seen[f] = true;
                    w
                })
                .sum()
        })
        .collect()
}

/// Percent of the book read, 0..=100.
pub fn percent(weights: &[u64], chapter: usize, char_offset: usize, chapter_text_length: usize) -> f32 {
    let total: u64 = weights.iter().sum();
    if total == 0 || chapter >= weights.len() {
        return 0.0;
    }
    let before: u64 = weights[..chapter].iter().sum();
    let within = weights[chapter] as f64 * char_offset as f64 / chapter_text_length.max(1) as f64;
    (((before as f64 + within) / total as f64) * 100.0).clamp(0.0, 100.0) as f32
}
