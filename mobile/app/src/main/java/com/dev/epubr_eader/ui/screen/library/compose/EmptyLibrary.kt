package com.dev.epubr_eader.ui.screen.library.compose

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.R
import com.dev.epubr_eader.ui.component.ink.FormationArray
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme

/** Shown when the library has no books; sits on top of the page's formation. */
@Composable
internal fun EmptyLibrary(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.library_empty_title),
            style = Ink.type.sheetTitle,
            color = Ink.colors.text,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.library_empty_hint),
            style = Ink.type.body,
            color = Ink.colors.dimmed,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyLibraryPreviewContent() {
    PaperBackground(
        modifier = Modifier.size(360.dp),
    ) {
        FormationArray(
            modifier = Modifier.fillMaxSize(),
        )
        EmptyLibrary(
            modifier = Modifier.align(Alignment.Center),
        )
    }
}

@Preview(showBackground = true, name = "EmptyLibrary – Ngày")
@Composable
private fun EmptyLibraryDayPreview() {
    InkTheme(night = false) { EmptyLibraryPreviewContent() }
}

@Preview(showBackground = true, name = "EmptyLibrary – Đêm")
@Composable
private fun EmptyLibraryNightPreview() {
    InkTheme(night = true) { EmptyLibraryPreviewContent() }
}
