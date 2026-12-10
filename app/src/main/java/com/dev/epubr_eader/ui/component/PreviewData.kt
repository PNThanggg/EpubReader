package com.dev.epubr_eader.ui.component

import com.dev.epubr_eader.data.book.BookEntity
import com.dev.epubr_eader.data.epub.model.ContentBlock
import com.dev.epubr_eader.data.epub.model.InlineStyle
import com.dev.epubr_eader.data.epub.model.StyleSpan
import com.dev.epubr_eader.data.epub.model.StyledText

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

    val chapterTitles = List(30) { "Chương ${it + 1}: " + listOf("Mặc Hoạ", "Đạo Bia", "Trận Sư", "Phá trận", "Thông Tiên")[it % 5] }

    val chapterBlocks: List<ContentBlock> = listOf(
        ContentBlock.Heading(1, StyledText("Chương 1: Mặc Hoạ")),
        ContentBlock.Paragraph(StyledText("Đạo Lịch ngày mùng 10 tháng 9 năm 20022.")),
        ContentBlock.Paragraph(StyledText("Thông Tiên thành, ngoại sơn Thông Tiên môn.")),
        ContentBlock.Paragraph(
            StyledText(
                "Mặc Hoạ mười tuổi, mặc đạo bào mộc mạc của đệ tử ngoại môn, đang buồn chán ngồi xổm ở dưới một tảng đá lớn, " +
                    "cầm cây cỏ trong tay, vùi đầu vẽ những đường vân phức tạp trên mặt đất.",
                listOf(StyleSpan(0, 7, InlineStyle.BOLD)),
            ),
        ),
        ContentBlock.Paragraph(StyledText("Đến giờ Mão, các đệ tử của tông môn lần lượt lên núi, tốp năm tốp ba kết bạn, vừa nói vừa cười.")),
        ContentBlock.Separator,
        ContentBlock.Paragraph(
            StyledText(
                "Tên mập đè thấp giọng nói: \"Đã làm xong chưa?\"",
                listOf(StyleSpan(26, 47, InlineStyle.ITALIC)),
            ),
        ),
        ContentBlock.Paragraph(
            StyledText(
                "Mặc Họa mười tuổi bắt chước vỗ ngực như người lớn, \"Ta làm việc, ngươi yên tâm\", nói xong từ trong túi trữ vật " +
                    "phía sau lấy ra mấy phần trận pháp, giấy trắng mực đỏ, đưa cho tiểu mập mạp.",
            ),
        ),
    )

    val books = listOf(
        book,
        book.copy(id = "b", title = "Đạo Quỷ Dị Tiên", author = "Hồ Vĩ Đích Tịch Mịch", progressPercent = 0f),
        book.copy(id = "c", title = "Thâm Không Bỉ Ngạn", author = "Thần Đông", progressPercent = 100f),
        book.copy(id = "d", title = "Một cuốn sách có tên rất dài để thử xuống dòng", author = null, progressPercent = 7.5f),
    )
}
