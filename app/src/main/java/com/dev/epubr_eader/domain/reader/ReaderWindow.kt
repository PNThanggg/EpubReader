package com.dev.epubr_eader.domain.reader

import com.dev.epubr_eader.domain.pagination.PaginatedChapter

data class PageLocation(val chapterIndex: Int, val pageInChapter: Int, val pageCountInChapter: Int)

/** A run of consecutive paginated chapters shown by one pager. Global page = index across all of them. */
class ReaderWindow(chapters: List<PaginatedChapter>) {
    val chapters: List<PaginatedChapter> = chapters.sortedBy { it.chapterIndex }

    private val firstGlobal: IntArray = IntArray(this.chapters.size).also { arr ->
        var acc = 0
        this.chapters.forEachIndexed { i, c ->
            arr[i] = acc
            acc += c.pages.size
        }
    }

    val pageCount: Int = this.chapters.sumOf { it.pages.size }
    val firstChapter: Int get() = chapters.first().chapterIndex
    val lastChapter: Int get() = chapters.last().chapterIndex

    fun locate(globalPage: Int): PageLocation {
        val page = globalPage.coerceIn(0, pageCount - 1)
        var i = firstGlobal.indexOfLast { it <= page }
        if (i < 0) i = 0
        val c = chapters[i]
        return PageLocation(c.chapterIndex, page - firstGlobal[i], c.pages.size)
    }

    fun globalPageOf(chapterIndex: Int, pageInChapter: Int): Int {
        val i = chapters.indexOfFirst { it.chapterIndex == chapterIndex }
        require(i >= 0) { "Chapter $chapterIndex not in window" }
        return firstGlobal[i] + pageInChapter.coerceIn(0, chapters[i].pages.size - 1)
    }

    /** Stable across window changes: identifies (chapter, page). */
    fun pageKey(globalPage: Int): Long {
        val loc = locate(globalPage)
        return (loc.chapterIndex.toLong() shl 32) or loc.pageInChapter.toLong()
    }

    /** Global index of the page with this [pageKey], or null when this window does not hold it. */
    fun globalPageOfKey(key: Long): Int? {
        val i = chapters.indexOfFirst { it.chapterIndex == (key shr 32).toInt() }
        val page = (key and 0xFFFFFFFFL).toInt()
        return if (i >= 0 && page < chapters[i].pages.size) firstGlobal[i] + page else null
    }

    fun chapter(chapterIndex: Int): PaginatedChapter? = chapters.firstOrNull { it.chapterIndex == chapterIndex }

    fun withChapters(newChapters: List<PaginatedChapter>): ReaderWindow = ReaderWindow(newChapters)
}
