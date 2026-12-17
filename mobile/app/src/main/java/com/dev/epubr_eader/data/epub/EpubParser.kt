package com.dev.epubr_eader.data.epub

import com.dev.epubr_eader.data.epub.model.BookStructure
import com.dev.epubr_eader.data.epub.model.ChapterRef
import com.dev.epubr_eader.data.epub.model.SpineItem
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.parser.Parser
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

class InvalidEpubException(message: String, cause: Throwable? = null) : Exception(message, cause)

class EpubParser {

    fun parse(file: File): BookStructure {
        val zip = try {
            ZipFile(file)
        } catch (e: IOException) {
            throw InvalidEpubException("Not a zip file", e)
        }
        return zip.use { parse(it, file.nameWithoutExtension) }
    }

    private class ManifestItem(val id: String, val path: String, val mediaType: String, val properties: String)

    private class TocEntry(val title: String, val path: String, val anchor: String?)

    private fun parse(zip: ZipFile, fallbackTitle: String): BookStructure {
        val container = zip.readXml("META-INF/container.xml") ?: throw InvalidEpubException("Missing container.xml")
        val opfPath = container.selectFirst("rootfile")?.attr("full-path")?.takeIf { it.isNotBlank() }
            ?: throw InvalidEpubException("No rootfile in container.xml")
        val opf = zip.readXml(opfPath) ?: throw InvalidEpubException("Missing OPF $opfPath")

        val manifest = opf.select("manifest > item").map {
            ManifestItem(
                id = it.attr("id"),
                path = EpubPaths.resolve(opfPath, it.attr("href")).first,
                mediaType = it.attr("media-type"),
                properties = it.attr("properties"),
            )
        }
        val byId = manifest.associateBy { it.id }
        val spine = opf.select("spine > itemref").mapNotNull { ref ->
            val item = byId[ref.attr("idref")] ?: return@mapNotNull null
            val entry = zip.getEntry(item.path) ?: return@mapNotNull null
            SpineItem(item.path, entry.size.coerceAtLeast(0))
        }
        if (spine.isEmpty()) throw InvalidEpubException("Empty spine")

        val title = opf.selectFirst("metadata > dc|title")?.text()?.trim()?.takeIf { it.isNotEmpty() } ?: fallbackTitle
        val author = opf.selectFirst("metadata > dc|creator")?.text()?.trim()?.takeIf { it.isNotEmpty() }

        val toc = readNav(zip, manifest) ?: readNcx(zip, opf, manifest, byId) ?: emptyList()
        return BookStructure(
            title = title,
            author = author,
            coverPath = findCover(opf, manifest, byId),
            spine = spine,
            chapters = buildChapters(toc, spine, title),
        )
    }

    private fun readNav(zip: ZipFile, manifest: List<ManifestItem>): List<TocEntry>? {
        val navItem = manifest.firstOrNull { "nav" in it.properties.split(' ') } ?: return null
        val doc = zip.readXml(navItem.path) ?: return null
        val nav = doc.select("nav").firstOrNull { it.attr("epub:type") == "toc" } ?: doc.selectFirst("nav") ?: return null
        return nav.select("a[href]").map { a ->
            val (path, anchor) = EpubPaths.resolve(navItem.path, a.attr("href"))
            TocEntry(a.text().trim(), path, anchor)
        }.takeIf { it.isNotEmpty() }
    }

    private fun readNcx(zip: ZipFile, opf: Document, manifest: List<ManifestItem>, byId: Map<String, ManifestItem>): List<TocEntry>? {
        val ncxItem = opf.selectFirst("spine")?.attr("toc")?.let { byId[it] }
            ?: manifest.firstOrNull { it.mediaType == "application/x-dtbncx+xml" }
            ?: return null
        val doc = zip.readXml(ncxItem.path) ?: return null
        return doc.select("navPoint").mapNotNull { point ->
            val src = point.selectFirst("> content")?.attr("src") ?: return@mapNotNull null
            val label = point.selectFirst("> navLabel > text")?.text()?.trim().orEmpty()
            val (path, anchor) = EpubPaths.resolve(ncxItem.path, src)
            TocEntry(label, path, anchor)
        }.takeIf { it.isNotEmpty() }
    }

    private fun buildChapters(toc: List<TocEntry>, spine: List<SpineItem>, bookTitle: String): List<ChapterRef> {
        val spineIndex = spine.withIndex().associate { (i, s) -> s.path to i }
        val kept = mutableListOf<ChapterRef>()
        for (entry in toc) {
            val index = spineIndex[entry.path] ?: continue
            val prev = kept.lastOrNull()
            val after = prev == null ||
                index > prev.startSpine ||
                (index == prev.startSpine && entry.anchor != null && entry.anchor != prev.startAnchor)
            if (after) kept += ChapterRef(entry.title, index, entry.anchor)
        }
        if (kept.isEmpty()) return spine.indices.map { ChapterRef("Chương ${it + 1}", it, null) }
        val first = kept.first()
        if (first.startSpine != 0 || first.startAnchor != null) kept.add(0, ChapterRef(bookTitle, 0, null))
        return kept
    }

    private fun findCover(opf: Document, manifest: List<ManifestItem>, byId: Map<String, ManifestItem>): String? {
        val metaId = opf.select("metadata > meta").firstOrNull { it.attr("name") == "cover" }?.attr("content")
        metaId?.let { byId[it] }?.let { return it.path }
        manifest.firstOrNull { "cover-image" in it.properties.split(' ') }?.let { return it.path }
        return manifest.firstOrNull {
            it.mediaType.startsWith("image/") && ("cover" in it.id.lowercase() || "cover" in it.path.lowercase())
        }?.path
    }

    private fun ZipFile.readXml(path: String): Document? {
        val entry = getEntry(path) ?: return null
        return getInputStream(entry).use { Jsoup.parse(it, "UTF-8", "", Parser.xmlParser()) }
    }
}
