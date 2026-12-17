package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.R
import com.dev.epubr_eader.ui.component.PreviewData
import com.dev.epubr_eader.ui.component.ink.InkPageHeader
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme
import kotlinx.coroutines.launch

/** Ink-styled bottom sheet frame shared by the TOC and settings sheets. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun InkSheet(
    onDismiss: () -> Unit,
    content: @Composable (hide: (() -> Unit) -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        containerColor = Ink.colors.panel,
        contentColor = Ink.colors.text,
        tonalElevation = 0.dp,
        scrimColor = Color.Black.copy(alpha = 0.4f),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp)
                    .size(
                        width = 32.dp,
                        height = 3.dp,
                    )
                    .background(
                        color = Ink.colors.border,
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
        },
    ) {
        content { after ->
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                after()
                onDismiss()
            }
        }
    }
}

@Composable
internal fun TocSheet(
    titles: List<String>,
    currentChapter: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    InkSheet(
        onDismiss = onDismiss,
    ) { hide ->
        TocSheetContent(
            titles = titles,
            currentChapter = currentChapter,
            onSelect = { index -> hide { onSelect(index) } },
        )
    }
}

@Composable
internal fun TocSheetContent(
    titles: List<String>,
    currentChapter: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (currentChapter - 3).coerceAtLeast(0))
    Column(
        modifier = modifier.navigationBarsPadding(),
    ) {
        InkPageHeader(
            title = stringResource(R.string.reader_toc),
            glyph = "錄",
        )
        LazyColumn(
            state = listState,
        ) {
            items(
                count = titles.size,
                key = { it },
            ) { index ->
                TocRow(
                    title = titles[index],
                    selected = index == currentChapter,
                    onClick = { onSelect(index) },
                )
            }
        }
    }
}

@Composable
private fun TocRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val wash = Ink.colors.inkWash
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clickable(onClick = onClick)
            .then(
                if (selected) {
                    Modifier.background(
                        Brush.horizontalGradient(
                            0f to wash.copy(alpha = 0.14f),
                            0.5f to wash.copy(alpha = 0.05f),
                            1f to Color.Transparent,
                        ),
                    )
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(if (selected) Ink.colors.seal else Color.Transparent),
        )
        Text(
            text = title,
            modifier = Modifier.padding(
                start = 17.dp,
                end = 20.dp,
            ),
            style = Ink.type.body,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = Ink.colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Preview(showBackground = true, name = "TocSheet – Ngày", heightDp = 640)
@Composable
private fun TocSheetDayPreview() {
    InkTheme(night = false) {
        TocSheetContent(
            titles = PreviewData.chapterTitles,
            currentChapter = 12,
            onSelect = {},
            modifier = Modifier.background(Ink.colors.panel),
        )
    }
}

@Preview(showBackground = true, name = "TocSheet – Đêm", heightDp = 640)
@Composable
private fun TocSheetNightPreview() {
    InkTheme(night = true) {
        TocSheetContent(
            titles = PreviewData.chapterTitles,
            currentChapter = 12,
            onSelect = {},
            modifier = Modifier.background(Ink.colors.panel),
        )
    }
}
