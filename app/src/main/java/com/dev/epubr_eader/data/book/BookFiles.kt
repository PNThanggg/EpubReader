package com.dev.epubr_eader.data.book

import java.io.File

/** Where a book's files live inside the app's private storage. */
class BookFiles(val root: File) {
    init {
        root.mkdirs()
    }

    fun epub(id: String) = File(root, "$id.epub")
    fun structure(id: String) = File(root, "$id.json")
    fun cover(id: String) = File(root, "$id.cover")
    fun tempFile(): File = File.createTempFile(".import-", ".tmp", root)

    fun deleteAll(id: String) {
        epub(id).delete()
        structure(id).delete()
        cover(id).delete()
    }
}
