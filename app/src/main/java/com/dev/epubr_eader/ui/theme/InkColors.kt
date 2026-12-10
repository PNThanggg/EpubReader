package com.dev.epubr_eader.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Semantic ink-wash tokens (hex identical to ink-wash-ui references/tokens.md §2). */
@Immutable
data class InkColors(
    val paper: Color,
    val body: Color,
    val panel: Color,
    val panelBorder: Color,
    val border: Color,
    val subtle: Color,
    val hover: Color,
    val inkWash: Color,
    val text: Color,
    val dimmed: Color,
    val primary: Color,
    val onPrimary: Color,
    val seal: Color,
    val positive: Color,
    val negative: Color,
    val grain: Color,
    val formation: Color,
    val isNight: Boolean,
)

object InkPalette {
    /** Chu sa used for seals, brush strokes and the FAB in both modes. */
    val Cinnabar = Color(0xFFA8382A)

    /** Paper colour engraved into seals. */
    val SealPaper = Color(0xFFFAF3E6)

    val Day = InkColors(
        paper = Color(0xFFF1EBDF),
        body = Color(0xFFFAF7F0),
        panel = Color(0xFFFBF8F2),
        panelBorder = Color(0x1F1F1D1A),
        border = Color(0xFFD9D1C1),
        subtle = Color(0x091F1D1A),
        hover = Color(0x0D1F1D1A),
        inkWash = Color(0xFF1F1D1A),
        text = Color(0xFF1F1D1A),
        dimmed = Color(0xFF6B655C),
        primary = Color(0xFF26231F),
        onPrimary = Color(0xFFFAF7F0),
        seal = Cinnabar,
        positive = Color(0xFF2F6654),
        negative = Color(0xFF8E2D22),
        grain = Color(0x17735F47),
        formation = Color(0x1426231F),
        isNight = false,
    )

    val Night = InkColors(
        paper = Color(0xFF181614),
        body = Color(0xFF181614),
        panel = Color(0xFF22201C),
        panelBorder = Color(0x1AE9E2D3),
        border = Color(0xFF3A3630),
        subtle = Color(0x08E9E2D3),
        hover = Color(0x0DE9E2D3),
        inkWash = Color(0xFFE9E2D3),
        text = Color(0xFFE9E2D3),
        dimmed = Color(0xFFA39B8B),
        primary = Cinnabar,
        onPrimary = Color(0xFFE9E2D3),
        seal = Cinnabar,
        positive = Color(0xFF7DB39F),
        negative = Color(0xFFCB5E4E),
        grain = Color(0x0AE9E2D3),
        formation = Color(0x2EBF4836),
        isNight = true,
    )
}

val LocalInkColors = staticCompositionLocalOf { InkPalette.Day }
