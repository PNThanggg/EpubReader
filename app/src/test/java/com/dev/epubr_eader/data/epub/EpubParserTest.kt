package com.dev.epubr_eader.data.epub

import com.dev.epubr_eader.data.epub.model.ChapterRef
import com.dev.epubr_eader.testutil.SAMPLE_EPUB
import com.dev.epubr_eader.testutil.TestEpub
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class EpubParserTest {
    @get:Rule val tmp = TemporaryFolder()

    private val parser = EpubParser()

    @Test fun parsesSampleBook() {
        assumeTrue(SAMPLE_EPUB.exists())
        val b = parser.parse(SAMPLE_EPUB)
        assertEquals("Trận Vấn Trường Sinh", b.title)
        assertEquals("Quan Hư", b.author)
        assertEquals(2073, b.spine.size)
        assertTrue(b.coverPath!!.endsWith("cover.jpg"))
        val c1 = b.chapters.indexOfFirst { it.title == "Chương 1: Mặc Hoạ" }
        assertEquals("OEBPS/Text/C1.xhtml", b.spine[b.chapters[c1].startSpine].path)
        assertEquals("Chương 2070: Thật hay giả (3)", b.chapters.last().title)
        assertEquals(0, b.chapters.first().startSpine)
    }

    @Test fun ncxAnchorsSplitOneFileIntoChapters() {
        val f = TestEpub.build(tmp.root, mapOf(
            "OEBPS/content.opf" to TestEpub.opf(listOf("a" to "a.xhtml", "ncx" to "toc.ncx"), listOf("a"), tocId = "ncx"),
            "OEBPS/toc.ncx" to TestEpub.ncx(listOf("A" to "a.xhtml#c1", "B" to "a.xhtml#c2")),
            "OEBPS/a.xhtml" to TestEpub.xhtml("""<h2 id="c1">A</h2><p>1</p><h2 id="c2">B</h2><p>2</p>"""),
        ))
        val b = parser.parse(f)
        // first entry is (0,"c1") != (0,null) -> leading book-title chapter inserted
        assertEquals(listOf("Test Book", "A", "B"), b.chapters.map { it.title })
        assertEquals("c2", b.rangeOf(1).endAnchor)
        assertEquals(0, b.rangeOf(1).endSpine)
        assertEquals("c1", b.rangeOf(0).endAnchor)
        assertEquals(null, b.rangeOf(2).endAnchor)
    }

    @Test fun navXhtmlPreferredOverNcx() {
        val nav = TestEpub.xhtml("""<nav xmlns:epub="http://www.idpf.org/2007/ops" epub:type="toc"><ol>
            <li><a href="a.xhtml">Nav A</a></li><li><a href="b.xhtml">Nav B</a></li></ol></nav>""")
        val f = TestEpub.build(tmp.root, mapOf(
            "OEBPS/content.opf" to TestEpub.opf(
                listOf("a" to "a.xhtml", "b" to "b.xhtml", "ncx" to "toc.ncx"), listOf("a", "b"), tocId = "ncx",
                extraManifest = """<item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""",
            ),
            "OEBPS/nav.xhtml" to nav,
            "OEBPS/toc.ncx" to TestEpub.ncx(listOf("Ncx A" to "a.xhtml", "Ncx B" to "b.xhtml")),
            "OEBPS/a.xhtml" to TestEpub.xhtml("<p>a</p>"),
            "OEBPS/b.xhtml" to TestEpub.xhtml("<p>b</p>"),
        ))
        assertEquals(listOf("Nav A", "Nav B"), parser.parse(f).chapters.map { it.title })
    }

    @Test fun noTocFallsBackToSpine() {
        val f = TestEpub.build(tmp.root, mapOf(
            "OEBPS/content.opf" to TestEpub.opf(listOf("a" to "a.xhtml", "b" to "b.xhtml", "c" to "c.xhtml"), listOf("a", "b", "c")),
            "OEBPS/a.xhtml" to TestEpub.xhtml("<p>a</p>"),
            "OEBPS/b.xhtml" to TestEpub.xhtml("<p>b</p>"),
            "OEBPS/c.xhtml" to TestEpub.xhtml("<p>c</p>"),
        ))
        val b = parser.parse(f)
        assertEquals(listOf("Chương 1", "Chương 2", "Chương 3"), b.chapters.map { it.title })
        assertEquals(listOf(0, 1, 2), b.chapters.map { it.startSpine })
    }

    @Test fun leadingSpineItemsGetBookTitleChapter() {
        val f = TestEpub.build(tmp.root, mapOf(
            "OEBPS/content.opf" to TestEpub.opf(
                listOf("cover" to "cover.xhtml", "c1" to "c1.xhtml", "ncx" to "toc.ncx"), listOf("cover", "c1"),
                title = "Sách", tocId = "ncx",
            ),
            "OEBPS/toc.ncx" to TestEpub.ncx(listOf("Chương 1" to "c1.xhtml")),
            "OEBPS/cover.xhtml" to TestEpub.xhtml("<p>cover</p>"),
            "OEBPS/c1.xhtml" to TestEpub.xhtml("<p>1</p>"),
        ))
        val b = parser.parse(f)
        assertEquals(ChapterRef("Sách", 0, null), b.chapters[0])
        assertEquals(ChapterRef("Chương 1", 1, null), b.chapters[1])
    }

    @Test fun hrefWithSpacesAndDotDotResolves() {
        assertEquals("OEBPS/Text/b c.xhtml" to "x", EpubPaths.resolve("OEBPS/Text/a.xhtml", "../Text/b%20c.xhtml#x"))
        assertEquals("OEBPS/a.xhtml" to null, EpubPaths.resolve("OEBPS/content.opf", "a.xhtml"))
        assertEquals("a.xhtml" to null, EpubPaths.resolve("content.opf", "a.xhtml"))
    }

    @Test fun malformedPercentEscapeIsKeptLiterally() {
        // URLDecoder throws on "%.x"; a literal % in a file name must not break parsing or a chapter.
        assertEquals("OEBPS/100%.xhtml" to null, EpubPaths.resolve("OEBPS/content.opf", "100%.xhtml"))
    }

    @Test fun notAZipThrowsInvalidEpub() {
        val f = tmp.newFile("x.epub").apply { writeText("hello") }
        assertThrows(InvalidEpubException::class.java) { parser.parse(f) }
    }

    @Test fun missingOpfThrowsInvalidEpub() {
        val f = TestEpub.build(tmp.root, mapOf("OEBPS/a.xhtml" to TestEpub.xhtml("<p>a</p>")))
        assertThrows(InvalidEpubException::class.java) { parser.parse(f) }
    }
}
