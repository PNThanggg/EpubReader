package com.dev.epubr_eader.ui.screen.reader

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.domain.pagination.BlockMeasurer
import com.dev.epubr_eader.domain.pagination.MeasuredBlock
import com.dev.epubr_eader.domain.pagination.MeasuredImage
import com.dev.epubr_eader.domain.pagination.MeasuredSeparator
import com.dev.epubr_eader.domain.pagination.MeasuredText
import com.dev.epubr_eader.ui.theme.fontFamily
import kotlin.math.roundToInt

/** A measured text block that keeps its layout so the page can draw exactly what was paginated. */
class MeasuredTextLayout(val layout: TextLayoutResult) : MeasuredText {
    override val height: Int get() = layout.size.height
    override val lineCount: Int get() = layout.lineCount
    override fun lineTop(line: Int): Int = layout.getLineTop(line).roundToInt()
    override fun lineBottom(line: Int): Int = layout.getLineBottom(line).roundToInt()
    override fun lineStart(line: Int): Int = layout.getLineStart(line)
    override fun lineEnd(line: Int): Int = layout.getLineEnd(line)
}

fun bodyTextStyle(settings: ReaderSettings): TextStyle {
    val size = settings.fontSizeSp.sp
    return TextStyle(
        fontFamily = settings.font.fontFamily(),
        fontSize = size,
        lineHeight = size * settings.lineHeight,
        textAlign = TextAlign.Justify,
    )
}

fun headingTextStyle(settings: ReaderSettings): TextStyle {
    val body = bodyTextStyle(settings)
    val size = settings.fontSizeSp.sp * 1.3f
    return body.copy(fontSize = size, lineHeight = size * settings.lineHeight, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

/** Gap between blocks: 0.6 × font size. */
fun blockSpacingPx(settings: ReaderSettings, density: Density): Int =
    with(density) { (settings.fontSizeSp.sp * 0.6f).roundToPx() }

/** Width an image is shown at: page width, but never enlarged past its own size (in dp). */
fun imageDisplayWidth(imageWidth: Int, pageWidth: Int, density: Density): Float =
    minOf(pageWidth.toFloat(), imageWidth * density.density)

class ComposeBlockMeasurer(
    private val textMeasurer: TextMeasurer,
    private val settings: ReaderSettings,
    private val widthPx: Int,
    private val density: Density,
    private val images: ZipImageLoader?,
) : BlockMeasurer {
    private val body = bodyTextStyle(settings)
    private val heading = headingTextStyle(settings)
    private val constraints = Constraints(maxWidth = widthPx)

    override fun measure(block: ContentBlock): MeasuredBlock = when (block) {
        is ContentBlock.Paragraph -> MeasuredTextLayout(
            textMeasurer.measure(text = block.text.toAnnotatedString(), style = body, constraints = constraints, density = density),
        )
        is ContentBlock.Heading -> MeasuredTextLayout(
            textMeasurer.measure(text = block.text.toAnnotatedString(), style = heading, constraints = constraints, density = density),
        )
        is ContentBlock.Image -> {
            val size = images?.size(block.path)
            if (size == null) {
                MeasuredSeparator(0)
            } else {
                val width = imageDisplayWidth(size.width, widthPx, density)
                MeasuredImage((size.height * width / size.width).roundToInt())
            }
        }
        ContentBlock.Separator -> MeasuredSeparator(with(density) { (settings.fontSizeSp.sp * 1.5f).roundToPx() })
    }
}
