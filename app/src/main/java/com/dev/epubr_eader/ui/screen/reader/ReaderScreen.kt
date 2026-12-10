package com.dev.epubr_eader.ui.screen.reader

import android.content.pm.ActivityInfo
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.domain.reader.ReaderWindow
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.screen.reader.compose.LoadingPage
import com.dev.epubr_eader.ui.screen.reader.compose.ReaderPage
import com.dev.epubr_eader.ui.screen.reader.compose.readerPageSpec
import com.dev.epubr_eader.ui.screen.reader.compose.rememberPreviewChapter
import com.dev.epubr_eader.ui.screen.reader.compose.rememberStatusLineHeightPx
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.palette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
fun ReaderScreen(
    onBack: () -> Unit,
    viewModel: ReaderViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val latest by rememberUpdatedState(state)
    val pagerState = rememberPagerState { latest.window?.pageCount ?: 0 }
    val scope = rememberCoroutineScope()
    val palette = state.settings.theme.palette()

    // Jump in the same frame the new window is composed, so the pager never shows the wrong page.
    val target = state.scrollTarget
    if (target != null && !state.loading && state.window != null) {
        SideEffect {
            pagerState.requestScrollToPage(target.page)
            viewModel.onScrollTargetApplied(target)
        }
    }

    // Report the settled page by key, and only once the pager's last layout matches the current window:
    // right after the window changes, settledPage is still an index into the old one.
    LaunchedEffect(pagerState) {
        snapshotFlow {
            val window = latest.window ?: return@snapshotFlow null
            if (latest.scrollTarget != null || pagerState.pageCount != window.pageCount) return@snapshotFlow null
            val page = pagerState.settledPage
            val key = window.pageKey(page)
            key.takeIf { pagerState.layoutInfo.visiblePagesInfo.any { it.index == page && it.key == key } }
        }.filterNotNull().distinctUntilChanged().collect(viewModel::onPageSettled)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.saveNow() }
    ReaderSystemUi(
        showBars = state.controlsVisible,
        lightBars = !palette.chrome.isNight,
    )

    // While a tap-driven turn animates, the pager must not take the next press as "stop scrolling": that
    // interrupts the turn and blocks the new one, losing every other quick tap. Quick taps add up via targetPage.
    var tapTurns by remember { mutableIntStateOf(0) }
    fun turnPage(delta: Int) {
        val target = pagerState.targetPage + delta
        scope.launch {
            tapTurns++
            try {
                pagerState.animateScrollToPage(target)
            } finally {
                tapTurns--
            }
        }
    }

    var clock by remember { mutableStateOf(nowClock()) }
    LaunchedEffect(Unit) {
        while (true) {
            clock = nowClock()
            delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }

    InkTheme(night = palette.chrome.isNight) {
        ReaderContent(
            state = state,
            pagerState = pagerState,
            images = viewModel.images,
            clock = clock,
            percentFor = viewModel::percentFor,
            userScrollEnabled = tapTurns == 0,
            onTapLeft = { turnPage(-1) },
            onTapRight = { turnPage(1) },
            onTapCenter = viewModel::toggleControls,
            onLayout = viewModel::onLayout,
        )
    }
}

@Composable
fun ReaderContent(
    state: ReaderUiState,
    pagerState: PagerState,
    images: ZipImageLoader?,
    clock: String,
    percentFor: (Int, Int) -> Float,
    userScrollEnabled: Boolean,
    onTapLeft: () -> Unit,
    onTapRight: () -> Unit,
    onTapCenter: () -> Unit,
    onLayout: (PageLayoutSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = state.settings.theme.palette()
    PaperBackground(
        modifier = modifier
            .fillMaxSize()
            .keepScreenOn(),
        color = palette.colors.background,
        grain = palette.grain,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.displayCutout)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        when {
                            offset.x < size.width / 3f -> onTapLeft()
                            offset.x > size.width * 2f / 3f -> onTapRight()
                            else -> onTapCenter()
                        }
                    }
                },
        ) {
            val statusPx = rememberStatusLineHeightPx()
            val spec = readerPageSpec(constraints, state.settings, statusPx, LocalDensity.current, LocalFontFamilyResolver.current)
            LaunchedEffect(spec) { onLayout(spec) }
            val window = state.window
            if (state.loading || window == null) {
                LoadingPage(
                    palette = palette,
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                    userScrollEnabled = userScrollEnabled,
                    key = { window.pageKey(it) },
                ) { page ->
                    val loc = window.locate(page)
                    ReaderPage(
                        chapter = window.chapter(loc.chapterIndex)!!,
                        pageInChapter = loc.pageInChapter,
                        chapterTitle = state.chapterTitles.getOrElse(loc.chapterIndex) { "" },
                        percent = percentFor(loc.chapterIndex, loc.pageInChapter),
                        clock = clock,
                        colors = palette.colors,
                        images = images,
                        settings = state.settings,
                        spec = spec,
                        statusLineHeightPx = statusPx,
                    )
                }
            }
        }
    }
}

/** Immersive reading: bars hidden (swipe shows them briefly), portrait only; all restored on leave. */
@Composable
private fun ReaderSystemUi(showBars: Boolean, lightBars: Boolean) {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    val controller = remember(activity, view) { WindowCompat.getInsetsController(activity.window, view) }
    DisposableEffect(controller) {
        val wasLight = controller.isAppearanceLightStatusBars
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = wasLight
            controller.isAppearanceLightNavigationBars = wasLight
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    LaunchedEffect(controller, showBars, lightBars) {
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
        if (showBars) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm")

private fun nowClock(): String = LocalTime.now().format(ClockFormat)

@Composable
private fun ReaderContentPreview(theme: ReaderTheme, loading: Boolean = false) {
    val settings = ReaderSettings(theme = theme)
    InkTheme(night = theme.palette().chrome.isNight) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
        ) {
            val spec = readerPageSpec(
                constraints,
                settings,
                rememberStatusLineHeightPx(),
                LocalDensity.current,
                LocalFontFamilyResolver.current,
            )
            val window = ReaderWindow(listOf(rememberPreviewChapter(settings, spec)))
            ReaderContent(
                state = ReaderUiState(
                    title = PreviewData.book.title,
                    chapterTitles = PreviewData.chapterTitles,
                    window = window.takeUnless { loading },
                    settings = settings,
                    loading = loading,
                ),
                pagerState = rememberPagerState { window.pageCount },
                images = null,
                clock = "21:05",
                percentFor = { _, page -> page * 0.1f },
                userScrollEnabled = true,
                onTapLeft = {},
                onTapRight = {},
                onTapCenter = {},
                onLayout = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Reader – đang tải", widthDp = 360, heightDp = 720)
@Composable
private fun ReaderLoadingPreview() {
    ReaderContentPreview(ReaderTheme.PAPER, loading = true)
}

@Preview(showBackground = true, name = "Reader – Giấy", widthDp = 360, heightDp = 720)
@Composable
private fun ReaderPaperPreview() {
    ReaderContentPreview(ReaderTheme.PAPER)
}

@Preview(showBackground = true, name = "Reader – Trà", widthDp = 360, heightDp = 720)
@Composable
private fun ReaderTeaPreview() {
    ReaderContentPreview(ReaderTheme.TEA)
}

@Preview(showBackground = true, name = "Reader – Đêm Mực", widthDp = 360, heightDp = 720)
@Composable
private fun ReaderNightPreview() {
    ReaderContentPreview(ReaderTheme.INK_NIGHT)
}
