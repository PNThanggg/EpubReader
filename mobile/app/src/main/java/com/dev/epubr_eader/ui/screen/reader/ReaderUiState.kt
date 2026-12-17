package com.dev.epubr_eader.ui.screen.reader

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.domain.reader.ReaderWindow

/** Size of the text area of one page (status lines and margins already removed). */
data class PageLayoutSpec(val widthPx: Int, val heightPx: Int, val density: Density, val fontResolver: FontFamily.Resolver)

/** A jump the pager must make once it shows [ReaderUiState.window]. [id] makes repeated jumps to the same page distinct. */
data class ScrollTarget(val page: Int, val id: Long)

@Immutable
data class ReaderUiState(
    val title: String = "",
    val chapterTitles: List<String> = emptyList(),
    val window: ReaderWindow? = null,
    val settings: ReaderSettings = ReaderSettings(),
    val controlsVisible: Boolean = false,
    val currentChapter: Int = 0,
    val loading: Boolean = true,
    val scrollTarget: ScrollTarget? = null,
)
