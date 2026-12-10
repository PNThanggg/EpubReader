package com.dev.epubr_eader.data.epub

import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.epub.model.InlineStyle
import com.dev.epubr_eader.data.epub.model.StyleSpan
import com.dev.epubr_eader.data.epub.model.StyledText
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Walks one XHTML body in document order and turns it into [ContentBlock]s.
 * Content is collected only between [startAnchor] (inclusive) and [stopAnchor] (exclusive) when given.
 */
internal class XhtmlBlockExtractor(
    private val filePath: String,
    private val imageExists: (String) -> Boolean,
    startAnchor: String?,
    private val stopAnchor: String?,
) {
    private val startAnchor = startAnchor
    private var active = startAnchor == null
    private var stopped = false
    private val out = mutableListOf<ContentBlock>()

    private val text = StringBuilder()
    private val spans = mutableListOf<StyleSpan>()
    private val kinds = ArrayDeque<Kind>().apply { addLast(Kind.Paragraph) }
    private var pendingPrefix: String? = null
    private var preDepth = 0

    private sealed interface Kind {
        data object Paragraph : Kind
        data class Heading(val level: Int) : Kind
    }

    fun extract(body: Element): List<ContentBlock> {
        body.childNodes().forEach { visit(it, emptySet()) }
        flush()
        return out
    }

    private fun visit(node: Node, styles: Set<InlineStyle>) {
        if (stopped) return
        when (node) {
            is TextNode -> if (active) appendText(node.wholeText, styles)
            is Element -> visitElement(node, styles)
        }
    }

    private fun visitElement(el: Element, styles: Set<InlineStyle>) {
        val id = el.id()
        if (stopAnchor != null && id == stopAnchor) {
            stopped = true
            return
        }
        if (!active && id.isNotEmpty() && id == startAnchor) active = true
        val tag = el.normalName().substringAfter(':')
        when (tag) {
            in SKIPPED -> return
            in BLOCKS -> {
                flush()
                val kind = HEADING_LEVEL[tag]?.let { Kind.Heading(it) } ?: kinds.last()
                kinds.addLast(kind)
                if (tag == "li") pendingPrefix = "• "
                if (tag == "pre") preDepth++
                children(el, styles)
                flush()
                if (tag == "pre") preDepth--
                kinds.removeLast()
            }
            "br" -> if (active) appendNewline()
            "hr" -> {
                flush()
                if (active) out += ContentBlock.Separator
            }
            "img", "image" -> {
                flush()
                val src = el.attr("src").ifEmpty { el.attr("xlink:href") }.ifEmpty { el.attr("href") }
                if (active && src.isNotEmpty()) {
                    val path = EpubPaths.resolve(filePath, src).first
                    if (imageExists(path)) out += ContentBlock.Image(path)
                }
            }
            else -> children(el, INLINE[tag]?.let { styles + it } ?: styles)
        }
    }

    private fun children(el: Element, styles: Set<InlineStyle>) {
        for (child in el.childNodes()) {
            if (stopped) return
            visit(child, styles)
        }
    }

    private fun appendText(raw: String, styles: Set<InlineStyle>) {
        var s = if (preDepth > 0) raw else WHITESPACE.replace(raw, " ")
        if (preDepth == 0 && (text.isEmpty() || text.last() == ' ' || text.last() == '\n')) s = s.trimStart(' ')
        if (s.isEmpty()) return
        pendingPrefix?.let { text.append(it); pendingPrefix = null }
        val start = text.length
        text.append(s)
        styles.forEach { spans += StyleSpan(start, text.length, it) }
    }

    private fun appendNewline() {
        trimEnd()
        if (text.isNotEmpty() && text.last() != '\n') text.append('\n')
    }

    private fun trimEnd() {
        var end = text.length
        while (end > 0 && (text[end - 1] == ' ' || text[end - 1] == '\n')) end--
        text.setLength(end)
    }

    private fun flush() {
        trimEnd()
        if (text.isNotEmpty()) {
            val styled = StyledText(text.toString(), mergeSpans(text.length))
            out += when (val kind = kinds.last()) {
                Kind.Paragraph -> ContentBlock.Paragraph(styled)
                is Kind.Heading -> ContentBlock.Heading(kind.level, styled)
            }
        }
        text.setLength(0)
        spans.clear()
        pendingPrefix = null
    }

    private fun mergeSpans(length: Int): List<StyleSpan> {
        val clipped = spans.mapNotNull { sp ->
            val end = minOf(sp.end, length)
            if (sp.start < end) sp.copy(end = end) else null
        }
        val merged = mutableListOf<StyleSpan>()
        clipped.groupBy { it.style }.forEach { (_, list) ->
            list.sortedBy { it.start }.forEach { sp ->
                val last = merged.lastOrNull()
                if (last != null && last.style == sp.style && sp.start <= last.end) {
                    merged[merged.lastIndex] = last.copy(end = maxOf(last.end, sp.end))
                } else {
                    merged += sp
                }
            }
        }
        return merged.sortedWith(compareBy({ it.start }, { it.style.ordinal }))
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
        val SKIPPED = setOf("script", "style", "head", "title", "noscript")
        val HEADING_LEVEL = (1..6).associateBy { "h$it" }
        val BLOCKS = setOf(
            "p", "div", "li", "blockquote", "section", "article", "td", "th", "dd", "dt", "pre", "figure", "figcaption",
        ) + HEADING_LEVEL.keys
        val INLINE = mapOf(
            "b" to InlineStyle.BOLD, "strong" to InlineStyle.BOLD,
            "i" to InlineStyle.ITALIC, "em" to InlineStyle.ITALIC, "cite" to InlineStyle.ITALIC,
            "u" to InlineStyle.UNDERLINE,
            "sup" to InlineStyle.SUPERSCRIPT, "sub" to InlineStyle.SUBSCRIPT,
        )
    }
}
