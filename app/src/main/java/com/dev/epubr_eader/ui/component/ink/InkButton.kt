package com.dev.epubr_eader.ui.component.ink

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dev.epubr_eader.ui.theme.Ink
import com.dev.epubr_eader.ui.theme.InkTheme

/** Flat ink button: Primary = solid ink (day) / cinnabar (night); Outline = ink border; Danger = negative text. */
@Composable
fun InkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: InkButtonTone = InkButtonTone.Primary,
) {
    val c = Ink.colors
    val shape = RoundedCornerShape(4.dp)
    val (background, foreground, border) = when (tone) {
        InkButtonTone.Primary -> Triple(c.primary, c.onPrimary, Color.Transparent)
        InkButtonTone.Outline -> Triple(Color.Transparent, c.text, c.border)
        InkButtonTone.Danger -> Triple(Color.Transparent, c.negative, c.negative.copy(alpha = 0.4f))
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(
                width = 1.dp,
                color = border,
                shape = shape,
            )
            .clickable(
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = Ink.type.body.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
            color = foreground,
        )
    }
}

@Composable
private fun ButtonRow() {
    PaperBackground {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InkButton(
                text = "Lưu",
                onClick = {},
            )
            InkButton(
                text = "Huỷ",
                onClick = {},
                tone = InkButtonTone.Outline,
            )
            InkButton(
                text = "Xoá",
                onClick = {},
                tone = InkButtonTone.Danger,
            )
        }
    }
}

@Preview(showBackground = true, name = "Buttons – Ngày")
@Composable
private fun ButtonsDayPreview() {
    InkTheme(night = false) { ButtonRow() }
}

@Preview(showBackground = true, name = "Buttons – Đêm")
@Composable
private fun ButtonsNightPreview() {
    InkTheme(night = true) { ButtonRow() }
}
