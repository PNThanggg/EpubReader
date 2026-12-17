package com.dev.epubr_eader.data.book

import android.content.Context
import android.net.Uri
import com.dev.epubr_eader.data.epub.EpubParser
import com.dev.epubr_eader.data.epub.model.BookStructure
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BookRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: BookDao,
    private val files: BookFiles,
    parser: EpubParser,
) {
    private val importer = BookImporter(files, dao, parser, System::currentTimeMillis)
    private val structures = ConcurrentHashMap<String, BookStructure>()

    fun observeBooks(): Flow<List<BookEntity>> = dao.observeAll()

    suspend fun importUris(uris: List<Uri>): List<ImportResult> = uris.map { uri ->
        withContext(Dispatchers.IO) {
            // openInputStream can throw for a revoked or cloud-only document: that file is invalid, the batch goes on.
            try {
                context.contentResolver.openInputStream(uri)?.use { importer.import(it) } ?: ImportResult.Invalid
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ImportResult.Invalid
            }
        }
    }

    suspend fun book(id: String): BookEntity? = dao.get(id)

    suspend fun structure(id: String): BookStructure = structures[id] ?: withContext(Dispatchers.IO) {
        Json.decodeFromString<BookStructure>(files.structure(id).readText()).also { structures[id] = it }
    }

    fun openZip(id: String): ZipFile = ZipFile(files.epub(id))

    fun coverFile(id: String): File? = files.cover(id).takeIf { it.exists() }

    suspend fun delete(id: String) {
        dao.delete(id)
        structures.remove(id)
        withContext(Dispatchers.IO) { files.deleteAll(id) }
    }

    suspend fun saveProgress(id: String, chapterIndex: Int, charOffset: Int, percent: Float) {
        dao.updateProgress(id, chapterIndex, charOffset, percent, System.currentTimeMillis())
    }
}
