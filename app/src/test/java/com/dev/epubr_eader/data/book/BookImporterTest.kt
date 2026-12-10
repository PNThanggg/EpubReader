package com.dev.epubr_eader.data.book

import com.dev.epubr_eader.data.epub.EpubParser
import com.dev.epubr_eader.data.epub.model.BookStructure
import com.dev.epubr_eader.testutil.SAMPLE_EPUB
import com.dev.epubr_eader.testutil.TestEpub
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private class FakeBookDao : BookDao {
    val books = MutableStateFlow<Map<String, BookEntity>>(emptyMap())
    override fun observeAll(): Flow<List<BookEntity>> = books.map { it.values.toList() }
    override suspend fun get(id: String) = books.value[id]
    override suspend fun insert(book: BookEntity) { books.value += book.id to book }
    override suspend fun delete(id: String) { books.value -= id }
    override suspend fun updateProgress(id: String, chapterIndex: Int, charOffset: Int, progressPercent: Float, openedAt: Long) {
        books.value[id]?.let { books.value += id to it.copy(chapterIndex = chapterIndex, charOffset = charOffset, progressPercent = progressPercent, lastOpenedAt = openedAt) }
    }
}

class BookImporterTest {
    @get:Rule val tmp = TemporaryFolder()

    private lateinit var files: BookFiles
    private val dao = FakeBookDao()
    private lateinit var importer: BookImporter

    @Before fun setUp() {
        files = BookFiles(tmp.newFolder("books"))
        importer = BookImporter(files, dao, EpubParser()) { 1_000L }
    }

    @Test fun importsSampleBook() = runTest {
        assumeTrue(SAMPLE_EPUB.exists())
        val result = SAMPLE_EPUB.inputStream().use { importer.import(it) }
        assertEquals(ImportResult.Added("Trận Vấn Trường Sinh"), result)
        val book = dao.books.value.values.single()
        assertTrue(files.epub(book.id).exists())
        assertTrue(files.structure(book.id).exists())
        assertTrue(files.cover(book.id).exists())
        assertTrue(book.hasCover)
        assertEquals(1_000L, book.addedAt)
        assertEquals(EpubParser().parse(SAMPLE_EPUB).chapters.size, book.chapterCount)
        assertEquals(64, book.id.length) // sha-256 hex
    }

    @Test fun duplicateIsDetected() = runTest {
        assumeTrue(SAMPLE_EPUB.exists())
        SAMPLE_EPUB.inputStream().use { importer.import(it) }
        val second = SAMPLE_EPUB.inputStream().use { importer.import(it) }
        assertEquals(ImportResult.Duplicate("Trận Vấn Trường Sinh"), second)
        assertEquals(3, files.root.listFiles()!!.size)
        assertEquals(1, dao.books.value.size)
    }

    @Test fun invalidFileLeavesNoFiles() = runTest {
        assertEquals(ImportResult.Invalid, importer.import("hello".byteInputStream()))
        assertEquals(0, files.root.listFiles()!!.size)
        assertEquals(0, dao.books.value.size)
    }

    @Test fun failureAfterFilesAreWrittenIsInvalidAndLeavesNoFiles() = runTest {
        val failingDao = object : BookDao by dao {
            override suspend fun insert(book: BookEntity) = throw IllegalStateException("disk full")
        }
        val failing = BookImporter(files, failingDao, EpubParser()) { 1_000L }
        val epub = TestEpub.build(
            tmp.newFolder("src"),
            mapOf(
                "OEBPS/content.opf" to TestEpub.opf(listOf("a" to "a.xhtml"), listOf("a")),
                "OEBPS/a.xhtml" to TestEpub.xhtml("<p>x</p>"),
            ),
        )
        assertEquals(ImportResult.Invalid, epub.inputStream().use { failing.import(it) })
        assertEquals(0, files.root.listFiles()!!.size)
    }

    @Test fun structureJsonRoundTrips() = runTest {
        assumeTrue(SAMPLE_EPUB.exists())
        SAMPLE_EPUB.inputStream().use { importer.import(it) }
        val id = dao.books.value.keys.single()
        val decoded = Json.decodeFromString<BookStructure>(files.structure(id).readText())
        assertEquals(EpubParser().parse(files.epub(id)), decoded)
    }

    @Test fun deleteAllRemovesBookFiles() = runTest {
        assumeTrue(SAMPLE_EPUB.exists())
        SAMPLE_EPUB.inputStream().use { importer.import(it) }
        files.deleteAll(dao.books.value.keys.single())
        assertEquals(0, files.root.listFiles()!!.size)
    }
}
