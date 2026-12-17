package com.dev.epubr_eader.data.settings

import kotlin.math.roundToInt

data class ReaderSettings(
    val font: ReaderFont = ReaderFont.NOTO_SERIF,
    val fontSizeSp: Int = 18,
    val lineHeight: Float = 1.5f,
    val marginDp: Int = 20,
    val theme: ReaderTheme = ReaderTheme.PAPER,
) {
    /** Values snapped into their allowed ranges and steps. */
    fun clamped(): ReaderSettings = copy(
        fontSizeSp = fontSizeSp.coerceIn(FONT_SIZE_RANGE),
        lineHeight = ((lineHeight * 10).roundToInt() / 10f).coerceIn(LINE_HEIGHT_MIN, LINE_HEIGHT_MAX),
        marginDp = ((marginDp / MARGIN_STEP.toFloat()).roundToInt() * MARGIN_STEP).coerceIn(MARGIN_RANGE),
    )

    companion object {
        val FONT_SIZE_RANGE = 14..30
        const val LINE_HEIGHT_MIN = 1.2f
        const val LINE_HEIGHT_MAX = 2.0f
        const val LINE_HEIGHT_STEP = 0.1f
        val MARGIN_RANGE = 8..40
        const val MARGIN_STEP = 4
    }
}
