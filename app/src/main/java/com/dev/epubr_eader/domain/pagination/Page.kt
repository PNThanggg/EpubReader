package com.dev.epubr_eader.domain.pagination

import com.dev.epubr_eader.data.epub.model.ContentBlock

sealed interface PageFragment {
    val blockIndex: Int
}

/** Lines [firstLine]..[lastLine] (inclusive) of a text block. */
data class TextFragment(override val blockIndex: Int, val firstLine: Int, val lastLine: Int) : PageFragment

data class ImageFragment(override val blockIndex: Int, val height: Int) : PageFragment

data class SeparatorFragment(override val blockIndex: Int) : PageFragment

/** [startOffset] is the chapter character offset of the first thing on the page. */
data class Page(val fragments: List<PageFragment>, val startOffset: Int)

class PaginatedChapter(
    val chapterIndex: Int,
    val blocks: List<ContentBlock>,
    val measured: List<MeasuredBlock>,
    val pages: List<Page>,
    val textLength: Int,
) {
    /** Index of the last page whose start is at or before [offset]; 0 when none. */
    fun pageIndexForOffset(offset: Int): Int {
        var lo = 0
        var hi = pages.lastIndex
        var found = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (pages[mid].startOffset <= offset) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }
}
