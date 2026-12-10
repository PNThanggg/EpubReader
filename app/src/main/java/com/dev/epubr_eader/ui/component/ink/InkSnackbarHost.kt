package com.dev.epubr_eader.ui.component.ink

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme

/** Snackbar host whose snackbars are ink blocks with paper text, corner 4dp, no shadow. */
@Composable
fun InkSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
    ) { data ->
        InkSnackbar(
            message = data.visuals.message,
        )
    }
}

@Composable
private fun InkSnackbar(
    message: String,
) {
    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .background(Ink.colors.text, RoundedCornerShape(4.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = message,
            style = Ink.type.body,
            color = Ink.colors.paper,
        )
    }
}

@Preview(showBackground = true, name = "Snackbar – Ngày")
@Composable
private fun SnackbarDayPreview() {
    InkTheme(night = false) {
        InkSnackbar(
            message = "Đã thêm 2 sách · 1 sách đã có trong tủ",
        )
    }
}

@Preview(showBackground = true, name = "Snackbar – Đêm")
@Composable
private fun SnackbarNightPreview() {
    InkTheme(night = true) {
        InkSnackbar(
            message = "Đã thêm 2 sách",
        )
    }
}
