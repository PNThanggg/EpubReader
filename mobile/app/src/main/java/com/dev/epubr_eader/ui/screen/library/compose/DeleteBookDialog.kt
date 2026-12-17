package com.dev.epubr_eader.ui.screen.library.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import com.dev.epubr_eader.R
import com.dev.epubr_eader.ui.component.ink.InkButton
import com.dev.epubr_eader.ui.component.ink.InkButtonTone
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme

@Composable
internal fun DeleteBookDialog(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0.4f) }
        DeleteBookPanel(
            title = title,
            onConfirm = onConfirm,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun DeleteBookPanel(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Ink.colors
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.panel, shape)
            .border(
                width = 1.dp,
                color = c.panelBorder,
                shape = shape,
            )
            .padding(20.dp),
    ) {
        Text(
            text = stringResource(R.string.library_delete_title),
            style = Ink.type.sheetTitle,
            color = c.text,
        )
        Spacer(
            modifier = Modifier.height(8.dp),
        )
        Text(
            text = stringResource(R.string.library_delete_body, title),
            style = Ink.type.body,
            color = c.dimmed,
        )
        Spacer(
            modifier = Modifier.height(20.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, androidx.compose.ui.Alignment.End),
        ) {
            InkButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
                tone = InkButtonTone.Outline,
            )
            InkButton(
                text = stringResource(R.string.action_delete),
                onClick = onConfirm,
                tone = InkButtonTone.Danger,
            )
        }
    }
}

@Preview(showBackground = true, name = "DeleteBookDialog – Ngày")
@Composable
private fun DeleteBookDayPreview() {
    InkTheme(night = false) {
        Box(
            modifier = Modifier.padding(16.dp),
        ) {
            DeleteBookPanel(
                title = "Trận Vấn Trường Sinh",
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "DeleteBookDialog – Đêm")
@Composable
private fun DeleteBookNightPreview() {
    InkTheme(night = true) {
        Box(
            modifier = Modifier.padding(16.dp),
        ) {
            DeleteBookPanel(
                title = "Trận Vấn Trường Sinh",
                onConfirm = {},
                onDismiss = {},
            )
        }
    }
}
