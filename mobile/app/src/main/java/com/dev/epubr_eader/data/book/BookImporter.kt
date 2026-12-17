package com.dev.epubr_eader.data.book

import com.dev.epubr_eader.data.epub.EpubParser
import com.dev.epubr_eader.data.epub.InvalidEpubException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest
import java.util.zip.ZipFile

sealed interface ImportResult {
    data class Added(val title: String) : ImportResult
    data class Duplicate(val title: String) : ImportResult
    data object Invalid : ImportResult
}

class BookImporter(
    private val files: BookFiles,
    private val dao: BookDao,
    private val parser: EpubParser,
    private val now: () -> Long,
) {
    suspend fun import(input: InputStream): ImportResult = withContext(Dispatchers.IO) {
        val tmp = files.tempFile()
        var written: String? = null
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            DigestInputStream(input, digest).use { src -> tmp.outputStream().use { src.copyTo(it) } }
            val id = digest.digest().joinToString("") { "%02x".format(it) }

            dao.get(id)?.let { return@withContext ImportResult.Duplicate(it.title) }

            val structure = try {
                parser.parse(tmp)
            } catch (e: InvalidEpubException) {
                return@withContext ImportResult.Invalid
            }

            written = id
            val epub = files.epub(id)
            if (!tmp.renameTo(epub)) tmp.copyTo(epub, overwrite = true)
            files.structure(id).writeText(Json.encodeToString(structure))
            val hasCover = structure.coverPath?.let { path ->
                ZipFile(epub).use { zip ->
                    zip.getEntry(path)?.let { entry ->
                        zip.getInputStream(entry).use { src -> files.cover(id).outputStream().use { src.copyTo(it) } }
                        true
                    }
                }
            } ?: false

            dao.insert(
                BookEntity(
                    id = id,
                    title = structure.title,
                    author = structure.author,
                    hasCover = hasCover,
                    chapterCount = structure.chapters.size,
                    addedAt = now(),
                ),
            )
            ImportResult.Added(structure.title)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Any failure (bad zip, odd href, full disk, DB error) is "invalid", never a crash; drop what was written.
            written?.let { files.deleteAll(it) }
            ImportResult.Invalid
        } finally {
            tmp.delete()
        }
    }
}
