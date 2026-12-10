package com.dev.epubr_eader.ui.component

import com.dev.epubr_eader.data.book.BookEntity

/** Fake data shared by @Preview functions. Never used at runtime. */
object PreviewData {
    val book = BookEntity(
        id = "a",
        title = "Trận Vấn Trường Sinh",
        author = "Quan Hư",
        hasCover = false,
        chapterCount = 2073,
        addedAt = 0,
        progressPercent = 42f,
    )

    val books = listOf(
        book,
        book.copy(id = "b", title = "Đạo Quỷ Dị Tiên", author = "Hồ Vĩ Đích Tịch Mịch", progressPercent = 0f),
        book.copy(id = "c", title = "Thâm Không Bỉ Ngạn", author = "Thần Đông", progressPercent = 100f),
        book.copy(id = "d", title = "Một cuốn sách có tên rất dài để thử xuống dòng", author = null, progressPercent = 7.5f),
    )
}
