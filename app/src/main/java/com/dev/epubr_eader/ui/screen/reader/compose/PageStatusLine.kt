package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.NotoSerif
import com.dev.epubr_eader.ui.theme.ReaderColors
import com.dev.epubr_eader.ui.theme.palette
import java.util.Locale

/** Style of both status lines: serif 12sp, tabular digits. Also used to reserve their height. */
val StatusLineStyle = TextStyle(fontFamily = NotoSerif, fontSize = 12.sp, fontFeatureSettings = "tnum, lnum")

/** Top status line: current chapter title. */
@Composable
internal fun PageStatusTop(
    chapterTitle: String,
    colors: ReaderColors,
    modifier: Modifier = Modifier,
) {
    Text(
        text = chapterTitle,
        modifier = modifier.fillMaxWidth(),
        style = StatusLineStyle,
        color = colors.secondaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Bottom status line: "x/y" on the left, "42.1% · 21:05" on the right. */
@Composable
internal fun PageStatusBottom(
    pageInChapter: Int,
    pageCount: Int,
    percent: Float,
    clock: String,
    colors: ReaderColors,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = "${pageInChapter + 1}/$pageCount",
            style = StatusLineStyle,
            color = colors.secondaryText,
        )
        Spacer(
            modifier = Modifier.weight(1f),
        )
        Text(
            text = String.format(Locale.US, "%.1f%% · %s", percent, clock),
            style = StatusLineStyle,
            color = colors.secondaryText,
        )
    }
}

@Composable
private fun StatusPreviewContent(theme: ReaderTheme) {
    val palette = theme.palette()
    InkTheme(night = palette.chrome.isNight) {
        PaperBackground(
            color = palette.colors.background,
            grain = palette.grain,
        ) {
            Column(
                modifier = Modifier
                    .width(360.dp)
                    .padding(20.dp),
            ) {
                PageStatusTop(
                    chapterTitle = "Chương 128: Phá trận — một tên chương rất dài để thử cắt chữ",
                    colors = palette.colors,
                )
                Spacer(
                    modifier = Modifier.height(24.dp),
                )
                PageStatusBottom(
                    pageInChapter = 2,
                    pageCount = 14,
                    percent = 42.08f,
                    clock = "21:05",
                    colors = palette.colors,
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Status – Giấy")
@Composable
private fun StatusPaperPreview() {
    StatusPreviewContent(ReaderTheme.PAPER)
}

@Preview(showBackground = true, name = "Status – Đêm Mực")
@Composable
private fun StatusNightPreview() {
    StatusPreviewContent(ReaderTheme.INK_NIGHT)
}
