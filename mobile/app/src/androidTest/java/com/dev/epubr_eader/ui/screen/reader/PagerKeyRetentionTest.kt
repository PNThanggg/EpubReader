package com.dev.epubr_eader.ui.screen.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/**
 * The reader relies on HorizontalPager keeping the visible page by key when pages are inserted or removed
 * in front of it (chapter window grows/shrinks). If these fail, the reader must re-scroll explicitly.
 */
class PagerKeyRetentionTest {
    @get:Rule val rule = createComposeRule()

    private fun key(chapter: Int, page: Int) = (chapter.toLong() shl 32) or page.toLong()
    private fun label(key: Long) = "(${key shr 32},${key and 0xFFFFFFFF})"

    private fun runSwap(before: List<Long>, startPage: Int, after: List<Long>): PagerState {
        val keys = mutableStateOf(before)
        lateinit var pager: PagerState
        rule.setContent {
            pager = rememberPagerState(initialPage = startPage) { keys.value.size }
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                key = { keys.value[it] },
            ) { index ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Text(text = label(keys.value[index]))
                }
            }
        }
        rule.onNodeWithText("(5,1)").assertIsDisplayed()
        rule.runOnIdle { keys.value = after }
        rule.waitForIdle()
        return pager
    }

    @Test
    fun prependKeepsVisiblePage() {
        val pager = runSwap(
            before = listOf(key(5, 0), key(5, 1)),
            startPage = 1,
            after = listOf(key(4, 0), key(4, 1), key(4, 2), key(5, 0), key(5, 1)),
        )
        rule.runOnIdle { assertEquals(4, pager.currentPage) }
        rule.onNodeWithText("(5,1)").assertIsDisplayed()
    }

    @Test
    fun trimFrontKeepsVisiblePage() {
        val pager = runSwap(
            before = listOf(key(4, 0), key(4, 1), key(4, 2), key(5, 0), key(5, 1)),
            startPage = 4,
            after = listOf(key(5, 0), key(5, 1)),
        )
        rule.runOnIdle { assertEquals(1, pager.currentPage) }
        rule.onNodeWithText("(5,1)").assertIsDisplayed()
    }
}
