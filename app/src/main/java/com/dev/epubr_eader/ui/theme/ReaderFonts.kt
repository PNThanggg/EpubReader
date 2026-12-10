package com.dev.epubr_eader.ui.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.dev.epubr_eader.R
import com.dev.epubr_eader.data.settings.ReaderFont

/** Literata is a variable font: pin the weight axis per declared weight. */
@OptIn(ExperimentalTextApi::class)
val Literata = FontFamily(
    Font(
        resId = R.font.literata,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.literata,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
        resId = R.font.literata_italic,
        weight = FontWeight.Normal,
        style = FontStyle.Italic,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        resId = R.font.literata_italic,
        weight = FontWeight.Bold,
        style = FontStyle.Italic,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

fun ReaderFont.fontFamily(): FontFamily = when (this) {
    ReaderFont.NOTO_SERIF -> NotoSerif
    ReaderFont.LITERATA -> Literata
    ReaderFont.SYSTEM -> FontFamily.Serif
}

/** Name shown in the settings sheet, written in its own font. */
val ReaderFont.label: String
    get() = when (this) {
        ReaderFont.NOTO_SERIF -> "Noto Serif"
        ReaderFont.LITERATA -> "Literata"
        ReaderFont.SYSTEM -> "Hệ thống"
    }
