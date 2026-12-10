package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.R
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.component.ink.Seal
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.palette
import kotlin.math.roundToInt

/** Chapter slider (thin ink track, seal thumb) and the TOC / settings / background buttons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderBottomBar(
    chapterIndex: Int,
    chapterCount: Int,
    chapterTitle: (Int) -> String,
    theme: ReaderTheme,
    onTocClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onThemeCycle: () -> Unit,
    onSeekChapter: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dragging by remember { mutableStateOf(false) }
    var sliderValue by remember(chapterIndex) { mutableFloatStateOf(chapterIndex.toFloat()) }
    val shownChapter = if (dragging) sliderValue.roundToInt() else chapterIndex
    val seekLabel = stringResource(R.string.reader_seek)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .readerPanel(
                panel = Ink.colors.panel,
                border = Ink.colors.panelBorder,
                borderAtTop = true,
            )
            .navigationBarsPadding()
            .padding(
                horizontal = 20.dp,
                vertical = 8.dp,
            ),
    ) {
        Text(
            text = chapterTitle(shownChapter),
            style = Ink.type.caption,
            color = if (dragging) Ink.colors.text else Ink.colors.dimmed,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (chapterCount > 1) {
            val last = (chapterCount - 1).toFloat()
            val trackDone = Ink.colors.text
            val trackRest = Ink.colors.border
            Slider(
                value = sliderValue,
                onValueChange = {
                    dragging = true
                    sliderValue = it.roundToInt().toFloat()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = seekLabel },
                onValueChangeFinished = {
                    dragging = false
                    onSeekChapter(sliderValue.roundToInt())
                },
                thumb = {
                    Seal(
                        text = "",
                        size = 16.dp,
                    )
                },
                track = { state ->
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp),
                    ) {
                        val y = size.height / 2
                        val stroke = 2.dp.toPx()
                        val done = size.width * (state.value / last).coerceIn(0f, 1f)
                        drawLine(
                            color = trackRest,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            color = trackDone,
                            start = Offset(0f, y),
                            end = Offset(done, y),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round,
                        )
                    }
                },
                valueRange = 0f..last,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BarIcon(
                icon = R.drawable.ic_lucide_list,
                label = stringResource(R.string.reader_toc),
                onClick = onTocClick,
            )
            BarIcon(
                icon = R.drawable.ic_lucide_type,
                label = stringResource(R.string.reader_settings),
                onClick = onSettingsClick,
            )
            BarIcon(
                icon = if (theme == ReaderTheme.INK_NIGHT) R.drawable.ic_lucide_moon else R.drawable.ic_lucide_sun,
                label = stringResource(R.string.reader_theme_cycle),
                onClick = onThemeCycle,
            )
        }
    }
}

@Composable
private fun BarIcon(
    icon: Int,
    label: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = label,
            modifier = Modifier.size(20.dp),
            tint = Ink.colors.text,
        )
    }
}

@Composable
private fun BottomBarPreviewContent(theme: ReaderTheme) {
    InkTheme(night = theme.palette().chrome.isNight) {
        ReaderBottomBar(
            chapterIndex = 12,
            chapterCount = PreviewData.chapterTitles.size,
            chapterTitle = { PreviewData.chapterTitles[it] },
            theme = theme,
            onTocClick = {},
            onSettingsClick = {},
            onThemeCycle = {},
            onSeekChapter = {},
        )
    }
}

@Preview(showBackground = true, name = "BottomBar – Giấy")
@Composable
private fun BottomBarPaperPreview() {
    BottomBarPreviewContent(ReaderTheme.PAPER)
}

@Preview(showBackground = true, name = "BottomBar – Trà")
@Composable
private fun BottomBarTeaPreview() {
    BottomBarPreviewContent(ReaderTheme.TEA)
}

@Preview(showBackground = true, name = "BottomBar – Đêm Mực")
@Composable
private fun BottomBarNightPreview() {
    BottomBarPreviewContent(ReaderTheme.INK_NIGHT)
}
