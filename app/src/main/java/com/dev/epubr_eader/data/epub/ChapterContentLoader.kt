package com.dev.epubr_eader.data.epub

import com.dev.epubr_eader.data.epub.model.BookStructure
import com.dev.epubr_eader.data.epub.model.ContentBlock
import org.jsoup.Jsoup
import java.util.zip.ZipFile

class ChapterContentLoader(
    private val zip: ZipFile, private val structure: BookStructure,
) {

    fun load(chapterIndex: Int): List<ContentBlock> {
        val range = structure.rangeOf(chapterIndex)
        val blocks = mutableListOf<ContentBlock>()
        for (i in range.startSpine..range.endSpine) {
            val path = structure.spine[i].path
            val entry = zip.getEntry(path) ?: continue
            val doc = zip.getInputStream(entry).use {
                Jsoup.parse(it, "UTF-8", "")
            }
            val start = range.startAnchor.takeIf {
                i == range.startSpine && it != null && doc.getElementById(it) != null
            }
            val stop = range.endAnchor.takeIf {
                i == range.endSpine && it != null && doc.getElementById(it) != null
            }
            blocks += XhtmlBlockExtractor(path, { zip.getEntry(it) != null }, start, stop).extract(
                doc.body()
            )
        }
        return blocks
    }
}
