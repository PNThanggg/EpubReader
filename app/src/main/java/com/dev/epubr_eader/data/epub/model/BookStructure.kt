package com.dev.epubr_eader.data.epub.model

import kotlinx.serialization.Serializable

/** One file in reading order. [path] is the full zip entry path, e.g. "OEBPS/Text/C1.xhtml". */
@Serializable
data class SpineItem(val path: String, val sizeBytes: Long)

/** A chapter starts at [startSpine] (optionally at the element with id [startAnchor]) and runs until the next chapter starts. */
@Serializable
data class ChapterRef(val title: String, val startSpine: Int, val startAnchor: String?)

/** [endSpine] is inclusive; [endAnchor] is the id to stop before (exclusive), null = to the end of [endSpine]. */
data class ChapterRange(val startSpine: Int, val startAnchor: String?, val endSpine: Int, val endAnchor: String?)

@Serializable
data class BookStructure(
    val title: String,
    val author: String?,
    val coverPath: String?,
    val spine: List<SpineItem>,
    val chapters: List<ChapterRef>,
) {
    fun rangeOf(chapterIndex: Int): ChapterRange {
        val start = chapters[chapterIndex]
        val next = chapters.getOrNull(chapterIndex + 1)
        return when {
            next == null -> ChapterRange(start.startSpine, start.startAnchor, spine.lastIndex, null)
            next.startAnchor == null -> ChapterRange(start.startSpine, start.startAnchor, next.startSpine - 1, null)
            else -> ChapterRange(start.startSpine, start.startAnchor, next.startSpine, next.startAnchor)
        }
    }
}
