package com.dev.epubr_eader.ui.screen.reader.compose

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.data.settings.ReaderTheme
import com.dev.epubr_eader.ui.component.ink.FormationArray
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.theme.InkTheme
import com.dev.epubr_eader.ui.theme.ReaderPalette
import com.dev.epubr_eader.ui.theme.palette

/** Shown while the target chapter is being paginated: the reading background with a slow formation, no spinner. */
@Composable
internal fun LoadingPage(
    palette: ReaderPalette,
    modifier: Modifier = Modifier,
) {
    PaperBackground(
        modifier = modifier.fillMaxSize(),
        color = palette.colors.background,
        grain = palette.grain,
    ) {
        FormationArray(
            modifier = Modifier
                .size(160.dp)
                .align(Alignment.Center),
            color = palette.chrome.formation,
            glow = palette.chrome.isNight,
        )
    }
}

@Preview(showBackground = true, name = "LoadingPage – Giấy")
@Composable
private fun LoadingPagePaperPreview() {
    InkTheme(night = false) {
        LoadingPage(
            palette = ReaderTheme.PAPER.palette(),
        )
    }
}

@Preview(showBackground = true, name = "LoadingPage – Đêm Mực")
@Composable
private fun LoadingPageNightPreview() {
    InkTheme(night = true) {
        LoadingPage(
            palette = ReaderTheme.INK_NIGHT.palette(),
        )
    }
}
