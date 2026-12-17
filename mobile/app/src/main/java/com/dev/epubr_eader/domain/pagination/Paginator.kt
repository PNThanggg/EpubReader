package com.dev.epubr_eader.domain.pagination

import com.dev.epubr_eader.data.epub.model.ContentBlock

object Paginator {

    /** Characters a block occupies in the chapter's offset space. */
    fun blockLength(block: ContentBlock): Int = when (block) {
        is ContentBlock.Paragraph -> block.text.text.length + 1
        is ContentBlock.Heading -> block.text.text.length + 1
        is ContentBlock.Image, ContentBlock.Separator -> 1
    }

    fun paginate(
        chapterIndex: Int,
        blocks: List<ContentBlock>,
        measurer: BlockMeasurer,
        pageHeight: Int,
        blockSpacing: Int,
    ): PaginatedChapter {
        val measured = blocks.map(measurer::measure)
        val blockStart = IntArray(blocks.size)
        var total = 0
        blocks.forEachIndexed { i, b ->
            blockStart[i] = total
            total += blockLength(b)
        }

        val pages = mutableListOf<Page>()
        var current = mutableListOf<PageFragment>()
        var pageStart = 0
        var y = 0

        fun newPage() {
            if (current.isNotEmpty()) pages += Page(current, pageStart)
            current = mutableListOf()
            y = 0
        }

        fun add(fragment: PageFragment, offset: Int, height: Int) {
            val gap = if (current.isEmpty()) 0 else blockSpacing
            if (current.isEmpty()) pageStart = offset
            current += fragment
            y += gap + height
        }

        fun firstUnitHeight(m: MeasuredBlock): Int = when (m) {
            is MeasuredText -> if (m.lineCount == 0) 0 else m.lineBottom(0) - m.lineTop(0)
            else -> minOf(m.height, pageHeight)
        }

        measured.forEachIndexed { bi, m ->
            if (blocks[bi] is ContentBlock.Heading && current.isNotEmpty()) {
                val next = measured.getOrNull(bi + 1)
                val need =
                    blockSpacing + m.height + (next?.let { blockSpacing + firstUnitHeight(it) }
                        ?: 0)
                if (y + need > pageHeight) newPage()
            }
            when (m) {
                is MeasuredText -> {
                    var line = 0
                    while (line < m.lineCount) {
                        val gap = if (current.isEmpty()) 0 else blockSpacing
                        val top = m.lineTop(line)
                        var last = line - 1
                        while (last + 1 < m.lineCount && y + gap + (m.lineBottom(last + 1) - top) <= pageHeight) last++
                        if (last < line) {
                            if (current.isNotEmpty()) {
                                newPage()
                                continue
                            }
                            last = line
                        }
                        add(
                            TextFragment(bi, line, last),
                            blockStart[bi] + m.lineStart(line),
                            m.lineBottom(last) - top
                        )
                        line = last + 1
                        if (line < m.lineCount) newPage()
                    }
                }

                else -> {
                    val height = minOf(m.height, pageHeight)
                    val gap = if (current.isEmpty()) 0 else blockSpacing
                    if (current.isNotEmpty() && y + gap + height > pageHeight) newPage()
                    val fragment =
                        if (m is MeasuredImage) ImageFragment(bi, height) else SeparatorFragment(bi)
                    add(fragment, blockStart[bi], height)
                }
            }
        }
        newPage()
        if (pages.isEmpty()) pages += Page(emptyList(), 0)
        return PaginatedChapter(chapterIndex, blocks, measured, pages, total)
    }
}
