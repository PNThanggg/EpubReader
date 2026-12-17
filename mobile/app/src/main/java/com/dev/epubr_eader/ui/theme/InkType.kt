package com.dev.epubr_eader.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.dev.epubr_eader.R

val NotoSerif = FontFamily(
    Font(R.font.noto_serif_regular, FontWeight.Normal),
    Font(R.font.noto_serif_medium, FontWeight.Medium),
    Font(R.font.noto_serif_semibold, FontWeight.SemiBold),
    Font(R.font.noto_serif_bold, FontWeight.Bold),
    Font(R.font.noto_serif_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.noto_serif_bold_italic, FontWeight.Bold, FontStyle.Italic),
)

@Immutable
data class InkType(
    val pageTitle: TextStyle,
    val sheetTitle: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val number: TextStyle,
) {
    companion object {
        val Default = InkType(
            pageTitle = TextStyle(fontFamily = NotoSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 1.2.em),
            sheetTitle = TextStyle(fontFamily = NotoSerif, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 1.3.em),
            body = TextStyle(fontFamily = NotoSerif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 1.45.em),
            label = TextStyle(fontFamily = NotoSerif, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 0.6.sp),
            caption = TextStyle(fontFamily = NotoSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 1.35.em),
            number = TextStyle(
                fontFamily = NotoSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                fontFeatureSettings = "tnum, lnum",
            ),
        )
    }
}

val LocalInkType = staticCompositionLocalOf { InkType.Default }

/** Material typography with every style switched to Noto Serif, for Material internals. */
internal fun serifTypography(): Typography {
    val t = Typography()
    fun TextStyle.serif() = copy(fontFamily = NotoSerif)
    return Typography(
        displayLarge = t.displayLarge.serif(),
        displayMedium = t.displayMedium.serif(),
        displaySmall = t.displaySmall.serif(),
        headlineLarge = t.headlineLarge.serif(),
        headlineMedium = t.headlineMedium.serif(),
        headlineSmall = t.headlineSmall.serif(),
        titleLarge = t.titleLarge.serif(),
        titleMedium = t.titleMedium.serif(),
        titleSmall = t.titleSmall.serif(),
        bodyLarge = t.bodyLarge.serif(),
        bodyMedium = t.bodyMedium.serif(),
        bodySmall = t.bodySmall.serif(),
        labelLarge = t.labelLarge.serif(),
        labelMedium = t.labelMedium.serif(),
        labelSmall = t.labelSmall.serif(),
    )
}
