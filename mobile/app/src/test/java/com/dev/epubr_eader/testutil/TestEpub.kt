package com.dev.epubr_eader.testutil

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

val SAMPLE_EPUB = File("../../samples/Trận Vấn Trường Sinh - Quan Hư.epub")

object TestEpub {
    private const val CONTAINER = """<?xml version="1.0"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
</container>"""

    fun build(dir: File, files: Map<String, String>, name: String = "t.epub"): File {
        val out = File(dir, name)
        ZipOutputStream(out.outputStream()).use { zip ->
            val all = linkedMapOf("mimetype" to "application/epub+zip")
            if ("META-INF/container.xml" !in files) all["META-INF/container.xml"] = CONTAINER
            all.putAll(files)
            all.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return out
    }

    /** OPF with manifest items (id -> href, media-type guessed) and a spine of the given ids. */
    fun opf(
        items: List<Pair<String, String>>,
        spine: List<String>,
        title: String = "Test Book",
        extraManifest: String = "",
        extraMeta: String = "",
        tocId: String? = null,
    ): String {
        val manifest = items.joinToString("\n") { (id, href) ->
            val type = when {
                href.endsWith(".ncx") -> "application/x-dtbncx+xml"
                href.endsWith(".jpg") -> "image/jpeg"
                href.endsWith(".png") -> "image/png"
                else -> "application/xhtml+xml"
            }
            """<item id="$id" href="$href" media-type="$type"/>"""
        }
        val refs = spine.joinToString("\n") { """<itemref idref="$it"/>""" }
        val tocAttr = tocId?.let { """ toc="$it"""" } ?: ""
        return """<?xml version="1.0"?>
<package xmlns="http://www.idpf.org/2007/opf" version="2.0">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:title>$title</dc:title>$extraMeta</metadata>
  <manifest>$manifest
$extraManifest</manifest>
  <spine$tocAttr>$refs</spine>
</package>"""
    }

    fun ncx(points: List<Pair<String, String>>): String {
        val body = points.joinToString("\n") { (label, src) ->
            """<navPoint><navLabel><text>$label</text></navLabel><content src="$src"/></navPoint>"""
        }
        return """<?xml version="1.0"?>
<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><navMap>$body</navMap></ncx>"""
    }

    fun xhtml(body: String) = """<?xml version="1.0" encoding="utf-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"><head><title>t</title></head><body>$body</body></html>"""
}
