package com.dev.epubr_eader.ui.screen.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * A tap turn animates to an absolute page index. If the chapter window gains or loses chapters in front of the
 * current one while that animation runs, every index shifts; the reader must still land on the page that was
 * tapped to, not one a whole chapter away.
 */
class WindowChangeDuringTurnTest {
    @get:Rule val rule = createComposeRule()

    private fun key(chapter: Int, page: Int) = (chapter.toLong() shl 32) or page.toLong()
    private fun chapter(c: Int, pages: Int) = (0 until pages).map { key(c, it) }

    @Test
    fun prependDuringTapTurnLandsOnTappedPage() =
        turnWhileWindowChanges(chapter(5, 10), 8, chapter(4, 20) + chapter(5, 10), key(5, 9))

    @Test
    fun trimFrontDuringTapTurnLandsOnTappedPage() =
        turnWhileWindowChanges(chapter(4, 20) + chapter(5, 10), 28, chapter(5, 10) + chapter(6, 5), key(5, 9))

    @Test
    fun largePrependDuringTapTurnLandsOnTappedPage() =
        turnWhileWindowChanges(chapter(5, 10), 8, chapter(4, 150) + chapter(5, 10), key(5, 9))

    private fun turnWhileWindowChanges(before: List<Long>, startPage: Int, after: List<Long>, expected: Long) {
        val window = mutableStateOf(before)
        lateinit var pager: PagerState
        lateinit var scope: CoroutineScope
        lateinit var shownKeys: () -> List<Long>
        rule.setContent {
            // Same wiring as ReaderScreen: the pager counts pages of the window it is showing, not the newest one.
            val shown = remember { mutableStateOf<List<Long>>(emptyList()) }
            pager = rememberPagerState(initialPage = startPage) { shown.value.size }
            shown.value = rememberShownWindow(
                window = window.value,
                pagerState = pager,
                release = false,
                keyAt = { getOrNull(it) },
                indexOfKey = { key -> indexOf(key).takeIf { it >= 0 } },
            )
            scope = rememberCoroutineScope()
            shownKeys = { shown.value }
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                key = { shown.value[it] },
            ) { index ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Text(text = "${shown.value[index]}")
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { scope.launch { pager.animateScrollToPage(pager.targetPage + 1) } }
        rule.mainClock.advanceTimeBy(64)
        // A neighbour load lands mid-turn.
        rule.runOnIdle {
            assertTrue("turn must still be animating when the window changes", pager.isScrollInProgress)
            window.value = after
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(after.size, shownKeys().size)
            assertEquals(expected, shownKeys()[pager.settledPage])
        }
    }
}
