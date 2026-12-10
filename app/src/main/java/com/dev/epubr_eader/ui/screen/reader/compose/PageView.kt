package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.domain.pagination.ImageFragment
import com.dev.epubr_eader.domain.pagination.PaginatedChapter
import com.dev.epubr_eader.domain.pagination.Paginator
import com.dev.epubr_eader.domain.pagination.SeparatorFragment
import com.dev.epubr_eader.domain.pagination.TextFragment
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.component.ink.drawBrushStroke
import com.dev.epubr_eader.ui.screen.reader.ComposeBlockMeasurer
import com.dev.epubr_eader.ui.screen.reader.MeasuredTextLayout
import com.dev.epubr_eader.ui.screen.reader.ZipImageLoader
import com.dev.epubr_eader.ui.screen.reader.blockSpacingPx
import com.dev.epubr_eader.ui.screen.reader.imageDisplayWidth
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.ReaderColors
import com.dev.epubr_eader.ui.theme.palette
import kotlin.math.roundToInt

/**
 * Draws one page of [chapter] exactly as the paginator laid it out: each text fragment re-uses the measured
 * layout and is clipped to its lines, so line breaks and justification match the pagination.
 */
@Composable
internal fun PageView(
    chapter: PaginatedChapter,
    pageIndex: Int,
    colors: ReaderColors,
    images: ZipImageLoader?,
    blockSpacingPx: Int,
    modifier: Modifier = Modifier,
) {
    val page = chapter.pages[pageIndex.coerceIn(0, chapter.pages.lastIndex)]
    val density = LocalDensity.current
    val pageText = remember(chapter, pageIndex) { pageText(chapter, pageIndex) }
    Canvas(
        modifier = modifier.semantics { contentDescription = pageText },
    ) {
        var y = 0f
        page.fragments.forEachIndexed { i, fragment ->
            if (i > 0) y += blockSpacingPx
            when (fragment) {
                is TextFragment -> {
                    val m = chapter.measured[fragment.blockIndex] as MeasuredTextLayout
                    val top = m.lineTop(fragment.firstLine).toFloat()
                    val height = m.lineBottom(fragment.lastLine) - top
                    clipRect(left = 0f, top = y, right = size.width, bottom = y + height) {
                        translate(top = y - top) {
                            drawText(textLayoutResult = m.layout, color = colors.text)
                        }
                    }
                    y += height
                }
                is ImageFragment -> {
                    val block = chapter.blocks[fragment.blockIndex] as ContentBlock.Image
                    val imageSize = images?.size(block.path)
                    val bitmap = images?.bitmap(block.path, size.width.roundToInt())
                    if (imageSize != null && bitmap != null) {
                        val naturalWidth = imageDisplayWidth(imageSize.width, size.width.roundToInt(), density)
                        val naturalHeight = imageSize.height * naturalWidth / imageSize.width
                        val scale = minOf(1f, fragment.height / naturalHeight)
                        val w = (naturalWidth * scale).roundToInt()
                        drawImage(
                            image = bitmap,
                            dstOffset = IntOffset(((size.width - w) / 2).roundToInt(), y.roundToInt()),
                            dstSize = IntSize(w, fragment.height),
                        )
                    }
                    y += fragment.height
                }
                is SeparatorFragment -> {
                    val h = chapter.measured[fragment.blockIndex].height.toFloat()
                    val w = 48.dp.toPx()
                    drawBrushStroke(
                        topLeft = Offset((size.width - w) / 2, y + (h - w / 12) / 2),
                        width = w,
                        color = colors.text.copy(alpha = 0.35f),
                    )
                    y += h
                }
            }
        }
    }
}

/** Plain text of a page, for accessibility. */
private fun pageText(chapter: PaginatedChapter, pageIndex: Int): String =
    chapter.pages[pageIndex.coerceIn(0, chapter.pages.lastIndex)].fragments.joinToString("\n") { f ->
        when (f) {
            is TextFragment -> {
                val m = chapter.measured[f.blockIndex] as MeasuredTextLayout
                m.layout.layoutInput.text.text.substring(m.lineStart(f.firstLine), m.lineEnd(f.lastLine))
            }
            else -> ""
        }
    }.trim()

@Composable
private fun PageViewPreviewContent(theme: ReaderTheme) {
    val palette = theme.palette()
    InkTheme(night = palette.chrome.isNight) {
        PaperBackground(
            color = palette.colors.background,
            grain = palette.grain,
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .size(width = 360.dp, height = 600.dp)
                    .padding(20.dp),
            ) {
                val measurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val settings = ReaderSettings(theme = theme)
                val widthPx = constraints.maxWidth
                val heightPx = constraints.maxHeight
                val spacing = blockSpacingPx(settings, density)
                val chapter = remember(widthPx, heightPx) {
                    Paginator.paginate(
                        chapterIndex = 0,
                        blocks = PreviewData.chapterBlocks,
                        measurer = ComposeBlockMeasurer(measurer, settings, widthPx, density, null),
                        pageHeight = heightPx,
                        blockSpacing = spacing,
                    )
                }
                PageView(
                    chapter = chapter,
                    pageIndex = 0,
                    colors = palette.colors,
                    images = null,
                    blockSpacingPx = spacing,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "PageView – Giấy")
@Composable
private fun PageViewPaperPreview() {
    PageViewPreviewContent(ReaderTheme.PAPER)
}

@Preview(showBackground = true, name = "PageView – Trà")
@Composable
private fun PageViewTeaPreview() {
    PageViewPreviewContent(ReaderTheme.TEA)
}

@Preview(showBackground = true, name = "PageView – Đêm Mực")
@Composable
private fun PageViewNightPreview() {
    PageViewPreviewContent(ReaderTheme.INK_NIGHT)
}
