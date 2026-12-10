package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.domain.pagination.PaginatedChapter
import com.dev.epubr_eader.domain.pagination.Paginator
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.screen.reader.ComposeBlockMeasurer
import com.dev.epubr_eader.ui.screen.reader.PageLayoutSpec
import com.dev.epubr_eader.ui.screen.reader.ZipImageLoader
import com.dev.epubr_eader.ui.screen.reader.blockSpacingPx
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.ReaderColors
import com.dev.epubr_eader.ui.theme.palette

private val PageVerticalPadding = 16.dp
private val StatusGap = 8.dp

/** Height of one status line (serif 12sp), in px. */
@Composable
internal fun rememberStatusLineHeightPx(): Int {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(density) { measurer.measure(text = "Ag", style = StatusLineStyle).size.height }
}

/** Text area of a page laid out by [ReaderPage] inside [constraints]. Must match [ReaderPage]'s layout. */
internal fun readerPageSpec(
    constraints: Constraints,
    settings: ReaderSettings,
    statusLineHeightPx: Int,
    density: Density,
    fontResolver: FontFamily.Resolver,
): PageLayoutSpec = with(density) {
    PageLayoutSpec(
        widthPx = (constraints.maxWidth - 2 * settings.marginDp.dp.roundToPx()).coerceAtLeast(1),
        heightPx = (
            constraints.maxHeight - 2 * PageVerticalPadding.roundToPx() - 2 * StatusGap.roundToPx() - 2 * statusLineHeightPx
            ).coerceAtLeast(1),
        density = density,
        fontResolver = fontResolver,
    )
}

/** One full page: chapter title, the page text, then "x/y" and "% · clock". */
@Composable
internal fun ReaderPage(
    chapter: PaginatedChapter,
    pageInChapter: Int,
    chapterTitle: String,
    percent: Float,
    clock: String,
    colors: ReaderColors,
    images: ZipImageLoader?,
    settings: ReaderSettings,
    spec: PageLayoutSpec,
    statusLineHeightPx: Int,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val statusHeight = with(density) { statusLineHeightPx.toDp() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(
                horizontal = settings.marginDp.dp,
                vertical = PageVerticalPadding,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusHeight),
        ) {
            PageStatusTop(
                chapterTitle = chapterTitle,
                colors = colors,
            )
        }
        Spacer(
            modifier = Modifier.height(StatusGap),
        )
        PageView(
            chapter = chapter,
            pageIndex = pageInChapter,
            colors = colors,
            images = images,
            blockSpacingPx = blockSpacingPx(settings, density),
            modifier = Modifier.size(
                width = with(density) { spec.widthPx.toDp() },
                height = with(density) { spec.heightPx.toDp() },
            ),
        )
        Spacer(
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(statusHeight),
        ) {
            PageStatusBottom(
                pageInChapter = pageInChapter,
                pageCount = chapter.pages.size,
                percent = percent,
                clock = clock,
                colors = colors,
            )
        }
    }
}

/** Preview-only: paginates [PreviewData.chapterBlocks] for the given text area. */
@Composable
internal fun rememberPreviewChapter(settings: ReaderSettings, spec: PageLayoutSpec): PaginatedChapter {
    val measurer = rememberTextMeasurer()
    return remember(settings, spec) {
        Paginator.paginate(
            chapterIndex = 0,
            blocks = PreviewData.chapterBlocks,
            measurer = ComposeBlockMeasurer(measurer, settings, spec.widthPx, spec.density, null),
            pageHeight = spec.heightPx,
            blockSpacing = blockSpacingPx(settings, spec.density),
        )
    }
}

@Composable
private fun ReaderPagePreviewContent(theme: ReaderTheme) {
    val palette = theme.palette()
    val settings = ReaderSettings(theme = theme)
    InkTheme(night = palette.chrome.isNight) {
        PaperBackground(
            modifier = Modifier.size(width = 360.dp, height = 640.dp),
            color = palette.colors.background,
            grain = palette.grain,
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
            ) {
                val statusPx = rememberStatusLineHeightPx()
                val spec = readerPageSpec(constraints, settings, statusPx, LocalDensity.current, LocalFontFamilyResolver.current)
                ReaderPage(
                    chapter = rememberPreviewChapter(settings, spec),
                    pageInChapter = 0,
                    chapterTitle = PreviewData.chapterTitles[0],
                    percent = 0.4f,
                    clock = "21:05",
                    colors = palette.colors,
                    images = null,
                    settings = settings,
                    spec = spec,
                    statusLineHeightPx = statusPx,
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "ReaderPage – Giấy")
@Composable
private fun ReaderPagePaperPreview() {
    ReaderPagePreviewContent(ReaderTheme.PAPER)
}

@Preview(showBackground = true, name = "ReaderPage – Trà")
@Composable
private fun ReaderPageTeaPreview() {
    ReaderPagePreviewContent(ReaderTheme.TEA)
}

@Preview(showBackground = true, name = "ReaderPage – Đêm Mực")
@Composable
private fun ReaderPageNightPreview() {
    ReaderPagePreviewContent(ReaderTheme.INK_NIGHT)
}
