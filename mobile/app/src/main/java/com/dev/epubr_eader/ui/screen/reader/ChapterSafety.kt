package com.dev.epubr_eader.ui.screen.reader

import com.dev.epubr_eader.domain.pagination.Page
import com.dev.epubr_eader.domain.pagination.PaginatedChapter
import kotlinx.coroutines.CancellationException

/**
 * Runs [close] once no [use] block is running. Pagination reads the book's zip on a background thread, and
 * cancelling its coroutine does not stop that blocking read: closing the zip under it would throw.
 */
internal class CloseWhenIdle(private val close: () -> Unit) {
    private var users = 0
    private var closeRequested = false
    private var closed = false

    fun <T> use(block: () -> T): T {
        synchronized(this) { users++ }
        try {
            return block()
        } finally {
            synchronized(this) {
                users--
                closeIfIdle()
            }
        }
    }

    fun close() = synchronized(this) {
        closeRequested = true
        closeIfIdle()
    }

    private fun closeIfIdle() {
        if (closeRequested && users == 0 && !closed) {
            closed = true
            runCatching(close)
        }
    }
}

/** Paginates a chapter; a chapter that cannot be read or laid out becomes one blank page instead of an exception. */
internal suspend fun paginateOrBlank(chapterIndex: Int, paginate: suspend () -> PaginatedChapter): PaginatedChapter =
    try {
        paginate()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PaginatedChapter(chapterIndex, emptyList(), emptyList(), listOf(Page(emptyList(), 0)), 0)
    }
