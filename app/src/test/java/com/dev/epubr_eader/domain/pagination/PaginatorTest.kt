package com.dev.epubr_eader.domain.pagination

import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.epub.model.StyledText
import org.junit.Assert.assertEquals
import org.junit.Test

/** Every line is [lineHeight] px tall and holds 10 characters; images use [imageHeights]; separators are 4 px. */
private class FakeMeasurer(
    private val lineHeight: Int = 10,
    private val imageHeights: Map<String, Int> = emptyMap(),
) : BlockMeasurer {
    override fun measure(block: ContentBlock): MeasuredBlock = when (block) {
        is ContentBlock.Paragraph -> FakeText(block.text.text.length, lineHeight)
        is ContentBlock.Heading -> FakeText(block.text.text.length, lineHeight)
        is ContentBlock.Image -> MeasuredImage(imageHeights.getValue(block.path))
        ContentBlock.Separator -> MeasuredSeparator(4)
    }
}

private class FakeText(private val length: Int, private val lineHeight: Int) : MeasuredText {
    override val lineCount = (length + 9) / 10
    override val height get() = lineCount * lineHeight
    override fun lineTop(line: Int) = line * lineHeight
    override fun lineBottom(line: Int) = (line + 1) * lineHeight
    override fun lineStart(line: Int) = line * 10
    override fun lineEnd(line: Int) = minOf(length, (line + 1) * 10)
}

private fun p(chars: Int) = ContentBlock.Paragraph(StyledText("x".repeat(chars)))
private fun h(chars: Int) = ContentBlock.Heading(1, StyledText("x".repeat(chars)))

class PaginatorTest {
    private fun paginate(
        blocks: List<ContentBlock>,
        pageHeight: Int,
        spacing: Int = 0,
        measurer: BlockMeasurer = FakeMeasurer()
    ) = Paginator.paginate(7, blocks, measurer, pageHeight, spacing)

    @Test
    fun paragraphsFillPagesInOrder() {
        val c = paginate(listOf(p(25), p(25), p(25)), pageHeight = 65)
        assertEquals(2, c.pages.size)
        assertEquals(listOf(TextFragment(0, 0, 2), TextFragment(1, 0, 2)), c.pages[0].fragments)
        assertEquals(listOf(TextFragment(2, 0, 2)), c.pages[1].fragments)
        assertEquals(52, c.pages[1].startOffset) // (25+1) * 2
        assertEquals(7, c.chapterIndex)
    }

    @Test
    fun paragraphSplitAcrossPages() {
        val c = paginate(listOf(p(100)), pageHeight = 40)
        assertEquals(3, c.pages.size)
        assertEquals(listOf(TextFragment(0, 4, 7)), c.pages[1].fragments)
        assertEquals(40, c.pages[1].startOffset)
        assertEquals(101, c.textLength)
    }

    @Test
    fun pageIndexForOffsetInsideSplitParagraph() {
        val c = paginate(listOf(p(100)), pageHeight = 40)
        assertEquals(1, c.pageIndexForOffset(55))
        assertEquals(2, c.pageIndexForOffset(80))
        assertEquals(0, c.pageIndexForOffset(0))
        assertEquals(0, c.pageIndexForOffset(-3))
        assertEquals(2, c.pageIndexForOffset(9999))
    }

    @Test
    fun settledPageKeepsTheSavedOffsetItContains() {
        // Pages start at 0, 40, 80, 120, 160; the reader's place is offset 95, on page 2.
        val c = paginate(listOf(p(200)), pageHeight = 40)
        assertEquals(95, c.offsetForSettledPage(page = 2, savedOffset = 95))
        assertEquals(120, c.offsetForSettledPage(page = 3, savedOffset = 95))
        assertEquals(40, c.offsetForSettledPage(page = 1, savedOffset = 95))
        // A second re-layout with a bigger font (shorter pages: 0, 30, 60, 90, …) must still open on 95,
        // not on the old page start 80, which now lies on the page before.
        val bigger = paginate(listOf(p(200)), pageHeight = 30)
        assertEquals(3, bigger.pageIndexForOffset(c.offsetForSettledPage(page = 2, savedOffset = 95)))
    }

    @Test
    fun emptyChapterHasOnePage() {
        val c = paginate(emptyList(), pageHeight = 100)
        assertEquals(listOf(Page(emptyList(), 0)), c.pages)
        assertEquals(0, c.textLength)
    }

    @Test
    fun tallImageIsScaledToPage() {
        val m = FakeMeasurer(imageHeights = mapOf("a.jpg" to 500))
        val c = paginate(
            listOf(p(10), ContentBlock.Image("a.jpg"), p(10)), pageHeight = 100, measurer = m
        )
        assertEquals(listOf(ImageFragment(1, 100)), c.pages[1].fragments)
        assertEquals(3, c.pages.size)
        assertEquals(11, c.pages[1].startOffset)
    }

    @Test
    fun headingNotOrphanedAtPageBottom() {
        val c = paginate(listOf(p(70), h(5), p(30)), pageHeight = 80)
        assertEquals(listOf(TextFragment(0, 0, 6)), c.pages[0].fragments)
        assertEquals(listOf(TextFragment(1, 0, 0), TextFragment(2, 0, 2)), c.pages[1].fragments)
    }

    @Test
    fun spacingNotAddedAtTopOfPage() {
        val fits = paginate(listOf(p(40), p(40)), pageHeight = 85, spacing = 5)
        assertEquals(1, fits.pages.size)
        val split = paginate(listOf(p(40), p(40)), pageHeight = 84, spacing = 5)
        assertEquals(2, split.pages.size)
        assertEquals(listOf(TextFragment(0, 0, 3), TextFragment(1, 0, 2)), split.pages[0].fragments)
        assertEquals(listOf(TextFragment(1, 3, 3)), split.pages[1].fragments)
    }

    @Test
    fun lineTallerThanPageDoesNotLoop() {
        val c = paginate(listOf(p(30)), pageHeight = 5)
        assertEquals(3, c.pages.size)
        assertEquals(listOf(TextFragment(0, 2, 2)), c.pages[2].fragments)
    }

    @Test
    fun separatorAndImageAreOneCharacterEach() {
        val m = FakeMeasurer(imageHeights = mapOf("a.jpg" to 10))
        val c = paginate(
            listOf(ContentBlock.Separator, ContentBlock.Image("a.jpg"), p(5)),
            pageHeight = 100,
            measurer = m
        )
        assertEquals(1 + 1 + 6, c.textLength)
        assertEquals(
            listOf(SeparatorFragment(0), ImageFragment(1, 10), TextFragment(2, 0, 0)),
            c.pages[0].fragments
        )
    }
}
