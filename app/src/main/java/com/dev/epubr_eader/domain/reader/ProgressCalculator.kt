package com.dev.epubr_eader.domain.reader

import com.dev.epubr_eader.data.epub.model.BookStructure

object ProgressCalculator {

    /** Uncompressed bytes each chapter spans; a file shared by several chapters is split evenly between them. */
    fun chapterWeights(structure: BookStructure): LongArray {
        val ranges = structure.chapters.indices.map(structure::rangeOf)
        val sharers = IntArray(structure.spine.size)
        ranges.forEach { r -> for (f in r.startSpine..r.endSpine) sharers[f]++ }
        val seen = IntArray(structure.spine.size)
        return LongArray(ranges.size) { c ->
            val r = ranges[c]
            var sum = 0L
            for (f in r.startSpine..r.endSpine) {
                val size = structure.spine[f].sizeBytes
                val n = sharers[f]
                // The first sharer also takes the remainder so totals stay exact.
                sum += size / n + if (seen[f] == 0) size % n else 0
                seen[f]++
            }
            sum
        }
    }

    fun percent(weights: LongArray, chapterIndex: Int, charOffset: Int, chapterTextLength: Int): Float {
        val total = weights.sum()
        if (total <= 0L) return 0f
        var before = 0L
        for (i in 0 until chapterIndex) before += weights[i]
        val within = weights[chapterIndex].toDouble() * charOffset.coerceAtLeast(0) / maxOf(1, chapterTextLength)
        return ((before + within) / total * 100.0).toFloat().coerceIn(0f, 100f)
    }
}
