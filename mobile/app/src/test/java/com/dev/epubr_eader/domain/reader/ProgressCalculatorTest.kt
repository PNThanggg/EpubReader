package com.dev.epubr_eader.domain.reader

import com.dev.epubr_eader.data.epub.EpubParser
import com.dev.epubr_eader.data.epub.model.BookStructure
import com.dev.epubr_eader.data.epub.model.ChapterRef
import com.dev.epubr_eader.data.epub.model.SpineItem
import com.dev.epubr_eader.testutil.SAMPLE_EPUB
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class ProgressCalculatorTest {
    @Test
    fun percentAtChapterStartAndMiddle() {
        val w = longArrayOf(100, 100)
        assertEquals(50f, ProgressCalculator.percent(w, 1, 0, 10), 0.001f)
        assertEquals(75f, ProgressCalculator.percent(w, 1, 5, 10), 0.001f)
        assertEquals(0f, ProgressCalculator.percent(w, 0, 0, 0), 0.001f)
    }

    @Test
    fun sharedFileWeightSplitEvenly() {
        val s = BookStructure(
            "t",
            null,
            null,
            listOf(SpineItem("a", 300)),
            listOf(ChapterRef("1", 0, null), ChapterRef("2", 0, "b"), ChapterRef("3", 0, "c"))
        )
        assertArrayEquals(longArrayOf(100, 100, 100), ProgressCalculator.chapterWeights(s))
    }

    @Test
    fun multiFileChapterSumsItsFiles() {
        val s = BookStructure(
            "t",
            null,
            null,
            listOf(SpineItem("a", 10), SpineItem("b", 20), SpineItem("c", 5)),
            listOf(ChapterRef("1", 0, null), ChapterRef("2", 2, null))
        )
        assertArrayEquals(longArrayOf(30, 5), ProgressCalculator.chapterWeights(s))
    }

    @Test
    fun sampleWeightsSumToSpineBytes() {
        assumeTrue(SAMPLE_EPUB.exists())
        val s = EpubParser().parse(SAMPLE_EPUB)
        assertEquals(s.spine.sumOf { it.sizeBytes }, ProgressCalculator.chapterWeights(s).sum())
    }
}
