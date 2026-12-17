package com.dev.epubr_eader.data.epub

import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.epub.model.InlineStyle
import com.dev.epubr_eader.data.epub.model.StyleSpan
import com.dev.epubr_eader.data.epub.model.StyledText
import com.dev.epubr_eader.testutil.SAMPLE_EPUB
import com.dev.epubr_eader.testutil.TestEpub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipFile

class ChapterContentLoaderTest {
    @get:Rule
    val tmp = TemporaryFolder()

    /** Single-chapter book whose only file is OEBPS/Text/a.xhtml with [body]. */
    private fun single(body: String, extra: Map<String, String> = emptyMap()): List<ContentBlock> {
        val f = TestEpub.build(
            tmp.root, mapOf(
                "OEBPS/content.opf" to TestEpub.opf(listOf("a" to "Text/a.xhtml"), listOf("a")),
                "OEBPS/Text/a.xhtml" to TestEpub.xhtml(body),
            ) + extra
        )
        return load(f, 0)
    }

    private fun load(f: File, chapter: Int): List<ContentBlock> {
        val structure = EpubParser().parse(f)
        return ZipFile(f).use { ChapterContentLoader(it, structure).load(chapter) }
    }

    private fun texts(blocks: List<ContentBlock>) = blocks.map {
        when (it) {
            is ContentBlock.Paragraph -> it.text.text
            is ContentBlock.Heading -> "H:" + it.text.text
            is ContentBlock.Image -> "IMG:" + it.path
            ContentBlock.Separator -> "HR"
        }
    }

    @Test
    fun sampleChapterOneBlocks() {
        assumeTrue(SAMPLE_EPUB.exists())
        val structure = EpubParser().parse(SAMPLE_EPUB)
        val c1 = structure.chapters.indexOfFirst { it.title == "Chương 1: Mặc Hoạ" }
        val blocks = ZipFile(SAMPLE_EPUB).use { ChapterContentLoader(it, structure).load(c1) }
        assertEquals(ContentBlock.Heading(1, StyledText("Chương 1: Mặc Hoạ")), blocks[0])
        assertEquals(
            "Đạo Lịch ngày mùng 10 tháng 9 năm 20022.",
            (blocks[1] as ContentBlock.Paragraph).text.text
        )
        assertTrue(blocks.size > 50)
    }

    @Test
    fun inlineStylesBecomeSpans() {
        val p = single("<p>a <b>bc</b> <i>d</i></p>").single() as ContentBlock.Paragraph
        assertEquals("a bc d", p.text.text)
        assertEquals(
            listOf(StyleSpan(2, 4, InlineStyle.BOLD), StyleSpan(5, 6, InlineStyle.ITALIC)),
            p.text.spans
        )
    }

    @Test
    fun brInsideParagraphIsNewline() {
        assertEquals(listOf("x\ny", "z"), texts(single("<p>x<br/>y</p><br/><p>z</p>")))
    }

    @Test
    fun whitespaceCollapsedAndEmptyDropped() {
        assertEquals(listOf("a b"), texts(single("<p>  a \n  b </p><p>   </p>")))
    }

    @Test
    fun headingsListsAndRules() {
        assertEquals(
            listOf("H:T", "• one", "HR", "after"),
            texts(single("<h2>T</h2><ul><li>one</li></ul><hr/><div>after</div>"))
        )
    }

    @Test
    fun anchorsCutChapters() {
        val f = TestEpub.build(
            tmp.root, mapOf(
                "OEBPS/content.opf" to TestEpub.opf(
                    listOf("a" to "a.xhtml", "ncx" to "toc.ncx"), listOf("a"), tocId = "ncx"
                ),
                "OEBPS/toc.ncx" to TestEpub.ncx(listOf("A" to "a.xhtml#c1", "B" to "a.xhtml#c2")),
                "OEBPS/a.xhtml" to TestEpub.xhtml("""<p>intro</p><h2 id="c1">A</h2><p>1</p><h2 id="c2">B</h2><p>2</p>"""),
            )
        )
        // chapter 0 = leading book-title chapter, 1 = A, 2 = B
        assertEquals(listOf("intro"), texts(load(f, 0)))
        assertEquals(listOf("H:A", "1"), texts(load(f, 1)))
        assertEquals(listOf("H:B", "2"), texts(load(f, 2)))
    }

    @Test
    fun chapterSpanningTwoFiles() {
        val f = TestEpub.build(
            tmp.root, mapOf(
                "OEBPS/content.opf" to TestEpub.opf(
                    listOf(
                        "a" to "a.xhtml", "b" to "b.xhtml", "c" to "c.xhtml", "ncx" to "toc.ncx"
                    ),
                    listOf("a", "b", "c"), tocId = "ncx",
                ),
                "OEBPS/toc.ncx" to TestEpub.ncx(listOf("One" to "a.xhtml", "Two" to "c.xhtml")),
                "OEBPS/a.xhtml" to TestEpub.xhtml("<p>a</p>"),
                "OEBPS/b.xhtml" to TestEpub.xhtml("<p>b</p>"),
                "OEBPS/c.xhtml" to TestEpub.xhtml("<p>c</p>"),
            )
        )
        assertEquals(listOf("a", "b"), texts(load(f, 0)))
        assertEquals(listOf("c"), texts(load(f, 1)))
    }

    @Test
    fun missingImageIsSkipped() {
        assertEquals(listOf("x"), texts(single("""<p>x</p><img src="nope.png"/>""")))
    }

    @Test
    fun imagePathResolvedRelativeToFile() {
        val blocks = single(
            """<p>x<img src="../Images/x.jpg"/>y</p>""", mapOf("OEBPS/Images/x.jpg" to "jpg")
        )
        assertEquals(listOf("x", "IMG:OEBPS/Images/x.jpg", "y"), texts(blocks))
    }

    @Test
    fun svgCoverImage() {
        val body =
            """<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink"><image xlink:href="../cover.jpg"/></svg>"""
        assertEquals(
            listOf("IMG:OEBPS/cover.jpg"), texts(single(body, mapOf("OEBPS/cover.jpg" to "jpg")))
        )
    }
}
