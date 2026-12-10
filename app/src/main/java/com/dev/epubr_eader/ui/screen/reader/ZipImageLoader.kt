package com.dev.epubr_eader.ui.screen.reader

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import java.util.zip.ZipFile

/** Reads image sizes and down-sampled bitmaps straight from the EPUB zip. Thread-safe. */
class ZipImageLoader(private val zip: ZipFile) {
    private val sizes = HashMap<String, IntSize?>()
    private val bitmaps = LruCache<String, ImageBitmap>(8)

    @Synchronized
    fun size(path: String): IntSize? = sizes.getOrPut(path) {
        val entry = zip.getEntry(path) ?: return@getOrPut null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        zip.getInputStream(entry).use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth > 0 && options.outHeight > 0) IntSize(options.outWidth, options.outHeight) else null
    }

    @Synchronized
    fun bitmap(path: String, maxWidth: Int): ImageBitmap? {
        val key = "$path@$maxWidth"
        bitmaps.get(key)?.let { return it }
        val size = size(path) ?: return null
        val entry = zip.getEntry(path) ?: return null
        var sample = 1
        while (size.width / (sample * 2) >= maxWidth) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap = zip.getInputStream(entry).use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        return bitmap.asImageBitmap().also { bitmaps.put(key, it) }
    }
}
