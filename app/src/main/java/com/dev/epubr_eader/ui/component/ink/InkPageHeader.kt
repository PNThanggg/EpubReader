package com.dev.epubr_eader.ui.component.ink

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme

/** Page title with a faint calligraphy glyph behind it and a brush stroke underneath. */
@Composable
fun InkPageHeader(
    title: String,
    glyph: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.padding(start = 20.dp, top = 12.dp, end = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = glyph,
                modifier = Modifier
                    .offset(x = (-10).dp, y = (-10).dp)
                    .clearAndSetSemantics {},
                style = TextStyle(fontFamily = FontFamily.Serif, fontSize = 60.sp, lineHeight = 1.em),
                color = Ink.colors.text.copy(alpha = 0.08f),
            )
            Column {
                Text(
                    text = title,
                    style = Ink.type.pageTitle,
                    color = Ink.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(
                    modifier = Modifier.height(2.dp),
                )
                BrushStroke()
            }
        }
        actions()
    }
}

@Preview(showBackground = true, name = "Header – Ngày")
@Composable
private fun HeaderDayPreview() {
    InkTheme(night = false) {
        PaperBackground {
            InkPageHeader(
                title = "Tủ sách",
                glyph = "書",
            )
        }
    }
}

@Preview(showBackground = true, name = "Header – Đêm")
@Composable
private fun HeaderNightPreview() {
    InkTheme(night = true) {
        PaperBackground {
            InkPageHeader(
                title = "Mục lục",
                glyph = "錄",
            )
        }
    }
}
