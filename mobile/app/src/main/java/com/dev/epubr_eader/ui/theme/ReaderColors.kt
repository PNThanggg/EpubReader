package com.dev.epubr_eader.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.dev.epubr_eader.data.settings.ReaderTheme

@Immutable
data class ReaderColors(val background: Color, val text: Color, val secondaryText: Color)

/** Everything a reading background decides: page colours, grain, and which ink chrome (day/night) the bars use. */
@Immutable
data class ReaderPalette(val colors: ReaderColors, val grain: Color, val chrome: InkColors)

fun ReaderTheme.palette(): ReaderPalette = when (this) {
    ReaderTheme.PAPER -> ReaderPalette(
        colors = ReaderColors(Color(0xFFF1EBDF), Color(0xFF1F1D1A), Color(0xFF6B655C)),
        grain = Color(0x17735F47),
        chrome = InkPalette.Day,
    )
    ReaderTheme.TEA -> ReaderPalette(
        colors = ReaderColors(Color(0xFFE6D9BF), Color(0xFF3A3631), Color(0xFF6F695E)),
        grain = Color(0x17735F47),
        chrome = InkPalette.Day.copy(paper = Color(0xFFE6D9BF)),
    )
    ReaderTheme.INK_NIGHT -> ReaderPalette(
        colors = ReaderColors(Color(0xFF181614), Color(0xFFE9E2D3), Color(0xFFA39B8B)),
        grain = Color(0x0AE9E2D3),
        chrome = InkPalette.Night,
    )
}
