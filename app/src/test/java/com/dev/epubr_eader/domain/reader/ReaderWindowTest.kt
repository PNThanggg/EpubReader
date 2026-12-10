package com.dev.epubr_eader.domain.reader

import com.dev.epubr_eader.domain.pagination.Page
import com.dev.epubr_eader.domain.pagination.PaginatedChapter
import org.junit.Assert.assertEquals
import org.junit.Test

internal fun chapter(index: Int, pages: Int) =
    PaginatedChapter(index, emptyList(), emptyList(), List(pages) { Page(emptyList(), it * 10) }, pages * 10)

class ReaderWindowTest {
    @Test fun locateAcrossChapters() {
        val w = ReaderWindow(listOf(chapter(4, 3), chapter(5, 2)))
        assertEquals(5, w.pageCount)
        assertEquals(4, w.firstChapter)
        assertEquals(5, w.lastChapter)
        assertEquals(PageLocation(4, 2, 3), w.locate(2))
        assertEquals(PageLocation(5, 0, 2), w.locate(3))
        assertEquals(4, w.globalPageOf(5, 1))
    }

    @Test fun prependShiftsGlobalIndexButKeepsKey() {
        val w = ReaderWindow(listOf(chapter(5, 2)))
        val key = w.pageKey(w.globalPageOf(5, 0))
        val w2 = w.withChapters(listOf(chapter(4, 3)) + w.chapters)
        assertEquals(3, w2.globalPageOf(5, 0))
        assertEquals(key, w2.pageKey(w2.globalPageOf(5, 0)))
    }

    @Test fun globalPageOfKeyFindsThePageAfterAWindowChange() {
        val w = ReaderWindow(listOf(chapter(5, 2)))
        val key = w.pageKey(1)
        val w2 = w.withChapters(listOf(chapter(4, 150)) + w.chapters)
        assertEquals(151, w2.globalPageOfKey(key))
        assertEquals(null, ReaderWindow(listOf(chapter(6, 3))).globalPageOfKey(key))
        assertEquals(null, ReaderWindow(listOf(chapter(5, 1))).globalPageOfKey(key)) // page 1 no longer exists
    }

    @Test fun withChaptersSortsAndReplaces() {
        val w = ReaderWindow(listOf(chapter(5, 2))).withChapters(listOf(chapter(6, 1), chapter(4, 1), chapter(5, 2)))
        assertEquals(listOf(4, 5, 6), w.chapters.map { it.chapterIndex })
        assertEquals(null, w.chapter(7))
        assertEquals(2, w.chapter(5)!!.pages.size)
    }
}
