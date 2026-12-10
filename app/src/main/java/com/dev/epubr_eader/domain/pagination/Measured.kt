package com.dev.epubr_eader.domain.pagination

import com.dev.epubr_eader.data.epub.model.ContentBlock

/** Result of measuring one [ContentBlock] at the page width. Not sealed so test fakes can implement it. */
interface MeasuredBlock {
    val height: Int
}

interface MeasuredText : MeasuredBlock {
    val lineCount: Int
    fun lineTop(line: Int): Int
    fun lineBottom(line: Int): Int
    /** Character offsets inside the block's own text. */
    fun lineStart(line: Int): Int
    fun lineEnd(line: Int): Int
}

/** Height already scaled to the page width. */
data class MeasuredImage(override val height: Int) : MeasuredBlock

data class MeasuredSeparator(override val height: Int) : MeasuredBlock

fun interface BlockMeasurer {
    fun measure(block: ContentBlock): MeasuredBlock
}
