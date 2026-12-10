package com.dev.epubr_eader.ui.screen.library.compose

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.dev.epubr_eader.data.book.BookEntity
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.component.ink.Seal
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import java.io.File
import kotlin.math.roundToInt

/** Book in the library grid: framed cover, progress seal, serif title. Long-press asks to delete. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BookCard(
    book: BookEntity,
    cover: File?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Ink.colors
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(c.panel)
                    .border(
                        width = 1.dp,
                        color = c.panelBorder,
                        shape = shape,
                    )
                    .drawWithContent {
                        drawContent()
                        // Second "picture frame" line, inset 5dp.
                        val inset = 5.dp.toPx()
                        drawRoundRect(
                            color = c.paper.copy(alpha = 0.6f),
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - inset * 2, size.height - inset * 2),
                            cornerRadius = CornerRadius(2.dp.toPx()),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = cover,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Text(
                        text = book.title.take(1).uppercase(),
                        style = Ink.type.pageTitle.copy(fontSize = 44.sp, fontFamily = FontFamily.Serif),
                        color = c.dimmed,
                    )
                }
            }
            if (book.progressPercent > 0f) {
                Seal(
                    text = "${book.progressPercent.roundToInt().coerceIn(1, 100)}%",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 6.dp, y = 6.dp),
                    size = 34.dp,
                )
            }
        }
        Spacer(
            modifier = Modifier.height(8.dp),
        )
        Text(
            text = book.title,
            style = Ink.type.body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = c.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        book.author?.let {
            Text(
                text = it,
                style = Ink.type.caption,
                color = c.dimmed,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BookCardsPreviewContent() {
    PaperBackground {
        Row(
            modifier = Modifier.padding(16.dp),
        ) {
            BookCard(
                book = PreviewData.book,
                cover = null,
                onClick = {},
                onLongClick = {},
                modifier = Modifier.width(120.dp),
            )
            Spacer(
                modifier = Modifier.width(20.dp),
            )
            BookCard(
                book = PreviewData.books[1],
                cover = null,
                onClick = {},
                onLongClick = {},
                modifier = Modifier.width(120.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "BookCard – đang đọc / chưa đọc – Ngày")
@Composable
private fun BookCardDayPreview() {
    InkTheme(night = false) { BookCardsPreviewContent() }
}

@Preview(showBackground = true, name = "BookCard – đang đọc / chưa đọc – Đêm")
@Composable
private fun BookCardNightPreview() {
    InkTheme(night = true) { BookCardsPreviewContent() }
}
