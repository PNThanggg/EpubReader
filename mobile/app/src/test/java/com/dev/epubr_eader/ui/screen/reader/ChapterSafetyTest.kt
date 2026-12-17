package com.dev.epubr_eader.ui.screen.reader

import com.dev.epubr_eader.domain.pagination.Page
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.zip.ZipException
import kotlin.concurrent.thread

class ChapterSafetyTest {
    @Test fun closeWaitsForTheReadInProgress() {
        var closed = 0
        val zip = CloseWhenIdle { closed++ }
        val reading = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val reader = thread {
            zip.use {
                reading.countDown()
                finish.await()
            }
        }
        reading.await()
        zip.close() // the ViewModel is cleared while a chapter is still being paginated
        assertEquals(0, closed)
        finish.countDown()
        reader.join()
        assertEquals(1, closed)
    }

    @Test fun closeIsImmediateWhenNothingReads() {
        var closed = 0
        val zip = CloseWhenIdle { closed++ }
        zip.use { }
        zip.close()
        assertEquals(1, closed)
    }

    @Test fun unreadableChapterBecomesOneBlankPage() = runTest {
        val chapter = paginateOrBlank(12) { throw ZipException("invalid entry CRC") }
        assertEquals(12, chapter.chapterIndex)
        assertEquals(listOf(Page(emptyList(), 0)), chapter.pages)
    }

    @Test fun cancellationIsNotSwallowed() {
        assertThrows(CancellationException::class.java) {
            kotlinx.coroutines.runBlocking { paginateOrBlank(0) { throw CancellationException("left the reader") } }
        }
    }
}
