package com.dev.epubr_eader.ui.screen.reader

import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.epub.model.StyledText
import com.dev.epubr_eader.data.settings.ReaderFont
import com.dev.epubr_eader.data.settings.ReaderSettings
import com.dev.epubr_eader.domain.pagination.MeasuredText
import com.dev.epubr_eader.domain.pagination.Paginator
import com.dev.epubr_eader.domain.pagination.TextFragment
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class ComposeBlockMeasurerTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val density = Density(context)
    private val textMeasurer = TextMeasurer(createFontFamilyResolver(context), density, LayoutDirection.Ltr)
    private lateinit var zipFile: File
    private lateinit var zip: ZipFile

    private val sentence = "Mặc Họa mười tuổi bắt chước vỗ ngực như người lớn, nói xong từ trong túi trữ vật lấy ra mấy phần trận pháp. "

    @Before fun setUp() {
        zipFile = File(context.cacheDir, "empty.zip")
        ZipOutputStream(zipFile.outputStream()).use { it.putNextEntry(java.util.zip.ZipEntry("x")); it.closeEntry() }
        zip = ZipFile(zipFile)
    }

    @After fun tearDown() {
        zip.close()
        zipFile.delete()
    }

    private fun measurer(settings: ReaderSettings = ReaderSettings(), width: Int = 1000) =
        ComposeBlockMeasurer(textMeasurer, settings, width, density, ZipImageLoader(zip))

    @Test fun linesCoverWholeText() {
        val text = sentence.repeat(20).take(2000)
        val m = measurer().measure(ContentBlock.Paragraph(StyledText(text))) as MeasuredText
        assertTrue(m.lineCount > 1)
        assertEquals(0, m.lineStart(0))
        assertEquals(text.length, m.lineEnd(m.lineCount - 1))
    }

    @Test fun paginatedPagesFitHeight() {
        val blocks = List(80) { ContentBlock.Paragraph(StyledText(sentence + sentence.take(40))) }
        val measurer = measurer()
        val spacing = blockSpacingPx(ReaderSettings(), density)
        val chapter = Paginator.paginate(0, blocks, measurer, 1600, spacing)
        assertTrue(chapter.pages.size > 1)
        val seen = mutableMapOf<Int, MutableList<Int>>()
        chapter.pages.forEach { page ->
            var y = 0
            page.fragments.forEachIndexed { i, f ->
                f as TextFragment
                val m = chapter.measured[f.blockIndex] as MeasuredText
                if (i > 0) y += spacing
                y += m.lineBottom(f.lastLine) - m.lineTop(f.firstLine)
                seen.getOrPut(f.blockIndex) { mutableListOf() }.addAll(f.firstLine..f.lastLine)
            }
            assertTrue("page height $y", y <= 1600)
        }
        blocks.indices.forEach { b ->
            val m = chapter.measured[b] as MeasuredText
            assertEquals((0 until m.lineCount).toList(), seen.getValue(b))
        }
    }

    @Test fun vietnameseGlyphsRender() {
        listOf(ReaderFont.NOTO_SERIF, ReaderFont.LITERATA, ReaderFont.SYSTEM).forEach { font ->
            val m = measurer(ReaderSettings(font = font)).measure(ContentBlock.Paragraph(StyledText("Mặc Hoạ ữ ỵ"))) as MeasuredTextLayout
            assertTrue(m.layout.size.width > 0)
            assertEquals(1, m.lineCount)
        }
    }
}
