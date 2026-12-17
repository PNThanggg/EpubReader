package com.dev.epubr_eader.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderSettingsTest {
    @Test fun clampedSnapsIntoRangesAndSteps() {
        val s = ReaderSettings(fontSizeSp = 99, lineHeight = 2.34f, marginDp = 3).clamped()
        assertEquals(30, s.fontSizeSp)
        assertEquals(2.0f, s.lineHeight)
        assertEquals(8, s.marginDp)
        val t = ReaderSettings(fontSizeSp = 2, lineHeight = 1.26f, marginDp = 21).clamped()
        assertEquals(14, t.fontSizeSp)
        assertEquals(1.3f, t.lineHeight)
        assertEquals(20, t.marginDp)
    }
}
