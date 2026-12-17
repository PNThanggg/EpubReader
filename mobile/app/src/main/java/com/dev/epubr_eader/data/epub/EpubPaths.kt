package com.dev.epubr_eader.data.epub

import java.net.URLDecoder

object EpubPaths {
    /** Resolves [href] (relative to the file at [baseFilePath]) to a full zip path plus optional anchor. */
    fun resolve(baseFilePath: String, href: String): Pair<String, String?> {
        val hashAt = href.indexOf('#')
        val rawPath = if (hashAt >= 0) href.substring(0, hashAt) else href
        val anchor = if (hashAt >= 0) href.substring(hashAt + 1).takeIf { it.isNotEmpty() } else null
        // A literal % that is not an escape (e.g. "100%.xhtml") makes URLDecoder throw: keep the raw path then.
        val decoded = runCatching { URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8") }.getOrDefault(rawPath)
        val baseDir = baseFilePath.substringBeforeLast('/', missingDelimiterValue = "")
        val joined = if (decoded.startsWith("/")) decoded.drop(1)
        else if (baseDir.isEmpty()) decoded else "$baseDir/$decoded"
        val parts = ArrayDeque<String>()
        joined.split('/').forEach { seg ->
            when (seg) {
                "", "." -> Unit
                ".." -> parts.removeLastOrNull()
                else -> parts.addLast(seg)
            }
        }
        return parts.joinToString("/") to anchor
    }
}
