package com.dev.epubr_eader.ui.component.ink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.dev.epubr_eader.ui.theme.InkPalette
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.NotoSerif

/**
 * Cinnabar seal: rounded block, paper-coloured inner border, text engraved in paper colour, tilted -4°.
 * A single CJK glyph is drawn large; anything longer (e.g. "42%") is drawn smaller with tabular digits.
 */
@Composable
fun Seal(
    text: String,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    tilt: Float = -4f,
) {
    val density = LocalDensity.current
    val single = text.codePointCount(0, text.length) <= 1
    val fontSize = with(density) { (size * if (single) 0.55f else 0.3f).toSp() }
    Box(
        modifier = modifier
            .size(size)
            .rotate(tilt)
            .background(
                color = InkPalette.Cinnabar,
                shape = RoundedCornerShape(size * 0.06f),
            )
            .padding(size * 0.07f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = maxOf(1.dp, size * 0.025f),
                    color = InkPalette.SealPaper,
                    shape = RoundedCornerShape(size * 0.03f),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (text.isNotEmpty()) {
                Text(
                    text = text,
                    style = TextStyle(
                        fontFamily = if (single) FontFamily.Serif else NotoSerif,
                        fontWeight = FontWeight.Bold,
                        fontSize = fontSize,
                        lineHeight = 1.em,
                        fontFeatureSettings = "tnum, lnum",
                        textAlign = TextAlign.Center,
                    ),
                    color = InkPalette.SealPaper,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Seal – Ngày")
@Composable
private fun SealDayPreview() {
    InkTheme(night = false) {
        PaperBackground {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Seal(
                    text = "42%",
                )
                Seal(
                    text = "書",
                    modifier = Modifier.padding(start = 16.dp),
                    size = 56.dp,
                )
                Seal(
                    text = "",
                    modifier = Modifier.padding(start = 16.dp),
                    size = 16.dp,
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Seal – Đêm")
@Composable
private fun SealNightPreview() {
    InkTheme(night = true) {
        PaperBackground {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Seal(
                    text = "100%",
                )
                Seal(
                    text = "書",
                    modifier = Modifier.padding(start = 16.dp),
                    size = 56.dp,
                )
            }
        }
    }
}
