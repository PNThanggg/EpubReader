package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dev.epubr_eader.R
import com.dev.epubr_eader.data.settings.ReaderFont
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.ui.component.ink.InkPageHeader
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.fontFamily
import com.dev.epubr_eader.ui.theme.label
import com.dev.epubr_eader.ui.theme.palette
import java.util.Locale

@Composable
internal fun SettingsSheet(
    settings: ReaderSettings,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    InkSheet(
        onDismiss = onDismiss,
    ) {
        SettingsSheetContent(
            settings = settings,
            onChange = onChange,
        )
    }
}

@Composable
internal fun SettingsSheetContent(
    settings: ReaderSettings,
    onChange: ((ReaderSettings) -> ReaderSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 20.dp),
    ) {
        InkPageHeader(
            title = stringResource(R.string.reader_settings),
            glyph = "靜",
        )
        SectionLabel(
            text = stringResource(R.string.reader_font),
        )
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ReaderFont.entries.forEach { font ->
                FontChip(
                    font = font,
                    selected = font == settings.font,
                    onClick = { onChange { it.copy(font = font) } },
                )
            }
        }
        StepperRow(
            label = stringResource(R.string.reader_font_size),
            value = settings.fontSizeSp.toString(),
            canDecrease = settings.fontSizeSp > ReaderSettings.FONT_SIZE_RANGE.first,
            canIncrease = settings.fontSizeSp < ReaderSettings.FONT_SIZE_RANGE.last,
            onDecrease = { onChange { it.copy(fontSizeSp = it.fontSizeSp - 1) } },
            onIncrease = { onChange { it.copy(fontSizeSp = it.fontSizeSp + 1) } },
        )
        StepperRow(
            label = stringResource(R.string.reader_line_height),
            value = String.format(Locale.US, "%.1f", settings.lineHeight),
            canDecrease = settings.lineHeight > ReaderSettings.LINE_HEIGHT_MIN + 0.001f,
            canIncrease = settings.lineHeight < ReaderSettings.LINE_HEIGHT_MAX - 0.001f,
            onDecrease = { onChange { it.copy(lineHeight = it.lineHeight - ReaderSettings.LINE_HEIGHT_STEP) } },
            onIncrease = { onChange { it.copy(lineHeight = it.lineHeight + ReaderSettings.LINE_HEIGHT_STEP) } },
        )
        StepperRow(
            label = stringResource(R.string.reader_margin),
            value = settings.marginDp.toString(),
            canDecrease = settings.marginDp > ReaderSettings.MARGIN_RANGE.first,
            canIncrease = settings.marginDp < ReaderSettings.MARGIN_RANGE.last,
            onDecrease = { onChange { it.copy(marginDp = it.marginDp - ReaderSettings.MARGIN_STEP) } },
            onIncrease = { onChange { it.copy(marginDp = it.marginDp + ReaderSettings.MARGIN_STEP) } },
        )
        SectionLabel(
            text = stringResource(R.string.reader_background),
        )
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ReaderTheme.entries.forEach { theme ->
                ThemeSwatch(
                    theme = theme,
                    selected = theme == settings.theme,
                    onClick = { onChange { it.copy(theme = theme) } },
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(
            start = 20.dp,
            top = 16.dp,
            bottom = 8.dp,
        ),
        style = Ink.type.label,
        color = Ink.colors.dimmed,
    )
}

/** Pill showing the font's name in that font; filled with ink when selected. */
@Composable
private fun FontChip(
    font: ReaderFont,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = Modifier
            .clickable(
                role = Role.RadioButton,
                onClick = onClick,
            )
            .then(
                if (selected) {
                    Modifier.background(
                        color = Ink.colors.text,
                        shape = shape,
                    )
                } else {
                    Modifier.border(
                        width = 1.dp,
                        color = Ink.colors.border,
                        shape = shape,
                    )
                },
            )
            .padding(
                horizontal = 14.dp,
                vertical = 8.dp,
            ),
    ) {
        Text(
            text = font.label,
            style = TextStyle(
                fontFamily = font.fontFamily(),
                fontSize = 14.sp,
            ),
            color = if (selected) Ink.colors.paper else Ink.colors.text,
        )
    }
}

@Composable
private fun StepperRow(
    label: String,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 20.dp,
                end = 8.dp,
                top = 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = Ink.type.body,
            color = Ink.colors.text,
        )
        StepButton(
            icon = R.drawable.ic_lucide_minus,
            label = stringResource(R.string.reader_decrease, label),
            enabled = canDecrease,
            onClick = onDecrease,
        )
        Text(
            text = value,
            modifier = Modifier.width(48.dp),
            style = Ink.type.number,
            color = Ink.colors.text,
            textAlign = TextAlign.Center,
        )
        StepButton(
            icon = R.drawable.ic_lucide_plus,
            label = stringResource(R.string.reader_increase, label),
            enabled = canIncrease,
            onClick = onIncrease,
        )
    }
}

@Composable
private fun StepButton(
    icon: Int,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            modifier = Modifier
                .size(20.dp)
                .alpha(if (enabled) 1f else 0.3f),
            tint = Ink.colors.text,
        )
    }
}

/** A scrap of paper in the background's own colours, "Aa" in its text colour; seal border when selected. */
@Composable
private fun ThemeSwatch(
    theme: ReaderTheme,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = theme.palette().colors
    val shape = RoundedCornerShape(4.dp)
    val name = stringResource(
        when (theme) {
            ReaderTheme.PAPER -> R.string.reader_theme_paper
            ReaderTheme.TEA -> R.string.reader_theme_tea
            ReaderTheme.INK_NIGHT -> R.string.reader_theme_ink_night
        },
    )
    Column(
        modifier = Modifier.clickable(
            role = Role.RadioButton,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(
                    width = 72.dp,
                    height = 52.dp,
                )
                .background(
                    color = colors.background,
                    shape = shape,
                )
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) Ink.colors.seal else Ink.colors.border,
                    shape = shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Aa",
                style = Ink.type.sheetTitle,
                color = colors.text,
            )
        }
        Spacer(
            modifier = Modifier.height(4.dp),
        )
        Text(
            text = name,
            style = Ink.type.caption,
            color = if (selected) Ink.colors.text else Ink.colors.dimmed,
        )
    }
}

@Preview(showBackground = true, name = "SettingsSheet – mặc định")
@Composable
private fun SettingsDefaultPreview() {
    InkTheme(night = false) {
        SettingsSheetContent(
            settings = ReaderSettings(),
            onChange = {},
            modifier = Modifier.background(Ink.colors.panel),
        )
    }
}

@Preview(showBackground = true, name = "SettingsSheet – chạm min")
@Composable
private fun SettingsMinPreview() {
    InkTheme(night = false) {
        SettingsSheetContent(
            settings = ReaderSettings(
                font = ReaderFont.LITERATA,
                fontSizeSp = ReaderSettings.FONT_SIZE_RANGE.first,
                lineHeight = ReaderSettings.LINE_HEIGHT_MIN,
                marginDp = ReaderSettings.MARGIN_RANGE.first,
                theme = ReaderTheme.TEA,
            ),
            onChange = {},
            modifier = Modifier.background(Ink.colors.panel),
        )
    }
}

@Preview(showBackground = true, name = "SettingsSheet – chạm max (Đêm)")
@Composable
private fun SettingsMaxPreview() {
    InkTheme(night = true) {
        SettingsSheetContent(
            settings = ReaderSettings(
                font = ReaderFont.SYSTEM,
                fontSizeSp = ReaderSettings.FONT_SIZE_RANGE.last,
                lineHeight = ReaderSettings.LINE_HEIGHT_MAX,
                marginDp = ReaderSettings.MARGIN_RANGE.last,
                theme = ReaderTheme.INK_NIGHT,
            ),
            onChange = {},
            modifier = Modifier.background(Ink.colors.panel),
        )
    }
}
