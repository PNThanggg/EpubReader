package com.dev.epubr_eader.ui.screen.library.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.dev.epubr_eader.R
import com.dev.epubr_eader.ui.component.ink.PaperBackground
import com.dev.epubr_eader.ui.theme.InkPalette
import com.dev.epubr_eader.ui.theme.InkTheme

/** Cinnabar "add book" FAB, corner 10dp, no shadow. */
@Composable
internal fun AddBookButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .size(56.dp)
            .clip(shape)
            .background(InkPalette.Cinnabar)
            .clickable(
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_lucide_plus),
            contentDescription = stringResource(R.string.library_add),
            modifier = Modifier.size(24.dp),
            tint = InkPalette.SealPaper,
        )
    }
}

@Preview(showBackground = true, name = "AddBookButton – Ngày")
@Composable
private fun AddBookDayPreview() {
    InkTheme(night = false) {
        PaperBackground {
            AddBookButton(
                onClick = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(showBackground = true, name = "AddBookButton – Đêm")
@Composable
private fun AddBookNightPreview() {
    InkTheme(night = true) {
        PaperBackground {
            AddBookButton(
                onClick = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
