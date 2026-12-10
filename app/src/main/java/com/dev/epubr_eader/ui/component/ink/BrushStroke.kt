package com.dev.epubr_eader.ui.component.ink

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme

/** The shared brush path, in a 120×10 box: heavy head, thin tail. */
private val brushPath = Path().apply {
    moveTo(2f, 6f)
    cubicTo(20f, 2f, 50f, 3f, 80f, 4.5f)
    cubicTo(95f, 5.2f, 108f, 5f, 118f, 3.8f)
    cubicTo(108f, 6.5f, 92f, 7.6f, 70f, 7.6f)
    cubicTo(45f, 7.6f, 18f, 8.4f, 3f, 8.6f)
    close()
}

/** Draws the brush stroke inside a Canvas, [width] px wide with its top-left at [topLeft]. */
fun DrawScope.drawBrushStroke(
    topLeft: Offset,
    width: Float,
    color: Color,
) {
    translate(left = topLeft.x, top = topLeft.y) {
        scale(
            scaleX = width / 120f,
            scaleY = width / 120f,
            pivot = Offset.Zero,
        ) {
            drawPath(
                path = brushPath,
                color = color,
                alpha = 0.85f,
            )
        }
    }
}

/** Cinnabar brush stroke drawn under a title. Decorative only. */
@Composable
fun BrushStroke(
    modifier: Modifier = Modifier,
    width: Dp = 120.dp,
    color: Color = Ink.colors.seal,
) {
    Canvas(
        modifier = modifier
            .size(width = width, height = width / 12)
            .clearAndSetSemantics {},
    ) {
        scale(
            scaleX = size.width / 120f,
            scaleY = size.height / 10f,
            pivot = Offset.Zero,
        ) {
            drawPath(
                path = brushPath,
                color = color,
                alpha = 0.85f,
            )
        }
    }
}

@Preview(showBackground = true, name = "Brush – Ngày")
@Composable
private fun BrushDayPreview() {
    InkTheme(night = false) {
        PaperBackground {
            BrushStroke(
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "Brush – Đêm")
@Composable
private fun BrushNightPreview() {
    InkTheme(night = true) {
        PaperBackground {
            BrushStroke(
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
