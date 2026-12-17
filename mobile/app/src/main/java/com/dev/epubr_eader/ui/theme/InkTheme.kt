package com.dev.epubr_eader.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Access to the ink-wash tokens of the nearest [InkTheme]. */
object Ink {
    val colors: InkColors
        @Composable @ReadOnlyComposable get() = LocalInkColors.current
    val type: InkType
        @Composable @ReadOnlyComposable get() = LocalInkType.current
}

/**
 * Ink-wash theme. The visible look comes from [Ink] tokens; the hand-built Material scheme exists only so
 * Material internals (bottom sheet, slider, snackbar, ripple) pick ink colours instead of Material defaults.
 */
@Composable
fun InkTheme(
    night: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (night) InkPalette.Night else InkPalette.Day
    val scheme = if (night) {
        darkColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.seal,
            onSecondary = colors.onPrimary,
            background = colors.paper,
            onBackground = colors.text,
            surface = colors.panel,
            onSurface = colors.text,
            surfaceVariant = colors.panel,
            onSurfaceVariant = colors.dimmed,
            surfaceTint = Color.Transparent,
            surfaceContainerLowest = colors.panel,
            surfaceContainerLow = colors.panel,
            surfaceContainer = colors.panel,
            surfaceContainerHigh = colors.panel,
            surfaceContainerHighest = colors.panel,
            outline = colors.border,
            outlineVariant = colors.panelBorder,
            error = colors.negative,
            inverseSurface = colors.text,
            inverseOnSurface = colors.paper,
        )
    } else {
        lightColorScheme(
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            secondary = colors.seal,
            onSecondary = colors.onPrimary,
            background = colors.paper,
            onBackground = colors.text,
            surface = colors.panel,
            onSurface = colors.text,
            surfaceVariant = colors.panel,
            onSurfaceVariant = colors.dimmed,
            surfaceTint = Color.Transparent,
            surfaceContainerLowest = colors.panel,
            surfaceContainerLow = colors.panel,
            surfaceContainer = colors.panel,
            surfaceContainerHigh = colors.panel,
            surfaceContainerHighest = colors.panel,
            outline = colors.border,
            outlineVariant = colors.panelBorder,
            error = colors.negative,
            inverseSurface = colors.text,
            inverseOnSurface = colors.paper,
        )
    }
    val corner = RoundedCornerShape(4.dp)
    MaterialTheme(
        colorScheme = scheme,
        shapes = Shapes(
            extraSmall = corner,
            small = corner,
            medium = corner,
            large = corner,
            extraLarge = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        ),
        typography = serifTypography(),
    ) {
        CompositionLocalProvider(
            LocalInkColors provides colors,
            LocalInkType provides InkType.Default,
            LocalContentColor provides colors.text,
            content = content,
        )
    }
}

@Composable
private fun PaletteSwatches() {
    val c = Ink.colors
    val tokens = listOf(
        "paper" to c.paper, "body" to c.body, "panel" to c.panel, "panelBorder" to c.panelBorder,
        "border" to c.border, "subtle" to c.subtle, "hover" to c.hover, "text" to c.text,
        "dimmed" to c.dimmed, "primary" to c.primary, "onPrimary" to c.onPrimary, "seal" to c.seal,
        "positive" to c.positive, "negative" to c.negative, "grain" to c.grain, "formation" to c.formation,
    )
    Column(
        modifier = Modifier
            .background(c.paper)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        tokens.forEach { (name, color) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .background(color, RoundedCornerShape(4.dp)),
                )
                Text(
                    text = "  $name  #%08X".format(color.toArgb()),
                    style = Ink.type.caption.copy(fontFamily = FontFamily.Monospace),
                    color = c.text,
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Palette – Ngày")
@Composable
private fun PaletteDayPreview() {
    InkTheme(night = false) { PaletteSwatches() }
}

@Preview(showBackground = true, name = "Palette – Đêm")
@Composable
private fun PaletteNightPreview() {
    InkTheme(night = true) { PaletteSwatches() }
}
