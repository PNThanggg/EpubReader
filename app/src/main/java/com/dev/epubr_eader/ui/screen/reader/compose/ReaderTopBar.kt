package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.R
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.palette

/**
 * Panel look shared by both reader bars: panel at 98% (94% let page text show through the labels), a 1dp border only on the edge facing the page,
 * and taps on empty parts are swallowed so they never reach the page's tap zones.
 */
internal fun Modifier.readerPanel(panel: Color, border: Color, borderAtTop: Boolean): Modifier = this
    .clickable(
        interactionSource = null,
        indication = null,
        onClick = {},
    )
    .background(panel.copy(alpha = 0.98f))
    .drawBehind {
        val y = if (borderAtTop) 0f else size.height - 1.dp.toPx() / 2
        drawLine(
            color = border,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.dp.toPx(),
        )
    }

@Composable
internal fun ReaderTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .readerPanel(
                panel = Ink.colors.panel,
                border = Ink.colors.panelBorder,
                borderAtTop = false,
            )
            .statusBarsPadding()
            .padding(
                horizontal = 4.dp,
                vertical = 4.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lucide_arrow_left),
                contentDescription = stringResource(R.string.reader_back),
                modifier = Modifier.size(20.dp),
                tint = Ink.colors.text,
            )
        }
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = Ink.type.sheetTitle,
            color = Ink.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TopBarPreviewContent(theme: ReaderTheme) {
    InkTheme(night = theme.palette().chrome.isNight) {
        ReaderTopBar(
            title = PreviewData.book.title,
            onBack = {},
        )
    }
}

@Preview(showBackground = true, name = "TopBar – Giấy")
@Composable
private fun TopBarPaperPreview() {
    TopBarPreviewContent(ReaderTheme.PAPER)
}

@Preview(showBackground = true, name = "TopBar – Trà")
@Composable
private fun TopBarTeaPreview() {
    TopBarPreviewContent(ReaderTheme.TEA)
}

@Preview(showBackground = true, name = "TopBar – Đêm Mực")
@Composable
private fun TopBarNightPreview() {
    TopBarPreviewContent(ReaderTheme.INK_NIGHT)
}
