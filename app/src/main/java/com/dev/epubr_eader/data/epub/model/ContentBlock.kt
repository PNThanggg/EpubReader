package com.dev.epubr_eader.data.epub.model

enum class InlineStyle { BOLD, ITALIC, UNDERLINE, SUPERSCRIPT, SUBSCRIPT }

data class StyleSpan(val start: Int, val end: Int, val style: InlineStyle)

data class StyledText(val text: String, val spans: List<StyleSpan> = emptyList())

sealed interface ContentBlock {
    data class Heading(val level: Int, val text: StyledText) : ContentBlock
    data class Paragraph(val text: StyledText) : ContentBlock
    /** [path] is the full zip entry path. */
    data class Image(val path: String) : ContentBlock
    data object Separator : ContentBlock
}
