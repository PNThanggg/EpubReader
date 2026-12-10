# EPUB Reader Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** App Android đọc EPUB cá nhân cho truyện dài nhiều chương, lật trang mượt, nhớ vị trí đọc.

**Architecture:** Tự parse EPUB (ZipFile + Jsoup) thành các khối nội dung thuần Kotlin. Mỗi chương được chia trang bằng một `Paginator` thuần (không phụ thuộc Android), đo chữ qua interface `BlockMeasurer`; bản thật dùng `TextMeasurer` của Compose. Màn đọc là một `HorizontalPager` có key ổn định, chạy trên một "cửa sổ" gồm 3 chương (trước, hiện tại, sau). Room lưu tủ sách và tiến độ; cấu trúc sách được lưu thành file JSON; DataStore lưu cài đặt đọc.

**Tech Stack:** Kotlin 2.4.20, AGP 9.2.0, Gradle 9.5.1, Jetpack Compose (BOM 2026.02.01) với hệ thiết kế thủy mặc tự dựng (Material 3 chỉ là phần ruột, không dùng look), Hilt + KSP, Room, DataStore Preferences, Navigation Compose (type-safe routes), kotlinx.serialization, Jsoup, Coil 3, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-10-epub-reader-design.md`

## Global Constraints

- Package gốc `com.dev.epubr_eader`, code ở `app/src/main/java/com/dev/epubr_eader/`; minSdk 26.
- **Không đổi AGP (9.2.0) và Gradle (9.5.1).** Nếu thư viện không tương thích thì đổi version thư viện.
- Quy ước Compose theo `~/.claude/CLAUDE.md`:
  - Màn hình gồm `ui/screen/<feature>/XxxScreen.kt` và `XxxViewModel.kt`; composable con nằm trong `compose/` (`internal`); enum của màn hình nằm trong `enums/`, mỗi enum một file.
  - Mọi composable trong `compose/` đều có `@Preview` (`private`, `showBackground = true`, bọc theme), mỗi trạng thái một preview.
  - Screen được tách thành `XxxScreen` (lấy ViewModel) và `XxxContent` (stateless, có preview). Fake data dùng chung đặt ở `ui/component/PreviewData.kt`.
  - Format: mọi call có modifier dùng `modifier =` có tên, mỗi argument một dòng, có trailing comma, mọi argument đều đặt tên.
- Chữ hiển thị trong UI là tiếng Việt, khai báo trong `res/values/strings.xml`.
- **Giao diện thủy mặc** theo spec §5.8 và skill `~/.claude/skills/ink-wash-ui/`:
  - token đúng hex trong `references/tokens.md`;
  - bo góc 4dp, không elevation, shadow hay surface tint;
  - không dùng `dynamicColor`, `material-icons`, hay màu mặc định của Material;
  - icon Lucide nét mảnh;
  - trang trí phải bọc `clearAndSetSemantics {}` và không bắt chạm.
- Nền đọc: **Giấy** `#F1EBDF`/chữ `#1F1D1A`/phụ `#6B655C`; **Trà** `#E6D9BF`/`#3A3631`/`#6F695E`; **Đêm Mực** `#181614`/`#E9E2D3`/`#A39B8B`.
- Cài đặt mặc định *(quyết định của kế hoạch)*:
  - Cỡ chữ 18sp (14–30, bước 1); giãn dòng 1.5 (1.2–2.0, bước 0.1); lề 20dp (8–40, bước 4).
  - Font đọc Noto Serif; nền Giấy; khoảng cách đoạn bằng 0.6 × cỡ chữ.
- File mẫu `samples/Trận Vấn Trường Sinh - Quan Hư.epub` được unit test đọc qua `File("../samples/...")`; nếu không có file thì test dùng `assumeTrue` để bỏ qua. `samples/` nằm trong `.gitignore`.
- Lệnh chạy unit test: `./gradlew :app:testDebugUnitTest --tests "<FQN>"`.

## Review Focus

1. **Vuốt lùi từ trang đầu chương sang chương trước.** Chương trước được chèn vào đầu cửa sổ, và trang đang xem không được nhảy. Test ở Task 5 (`prependShiftsGlobalIndexButKeepsKey`) và Task 10 (`prependKeepsVisiblePage`, instrumented).
2. **Đổi cỡ chữ khi đang ở giữa một đoạn văn bị cắt qua hai trang.** Sau khi chia lại phải mở đúng trang chứa offset. Test ở Task 4 (`pageIndexForOffsetInsideSplitParagraph`).
3. **Chương rỗng** (trang bìa chỉ có ảnh hỏng, file trắng). Chương phải có ít nhất một trang, nếu 0 trang thì pager hỏng. Test ở Task 4 (`emptyChapterHasOnePage`).
4. **Ảnh cao hơn trang, hoặc thẻ `<img>` trỏ tới file không có trong ZIP.** Ảnh phải được thu nhỏ hoặc bỏ qua, không được crash. Test ở Task 3 (`missingImageIsSkipped`) và Task 4 (`tallImageIsScaledToPage`).
5. **Nhập file hỏng, file không phải EPUB, hoặc sách trùng.** Phải trả kết quả lỗi hoặc trùng, và không để lại file rác. Test ở Task 6 (`invalidFileLeavesNoFiles`, `duplicateIsDetected`).

## File Structure

```
app/src/main/java/com/dev/epubr_eader/
  EpubReaderApp.kt                       @HiltAndroidApp
  MainActivity.kt                        (sửa) @AndroidEntryPoint, AppNavHost
  di/AppModule.kt                        Room, DataStore, BookFiles, EpubParser
  data/epub/model/BookStructure.kt       SpineItem, ChapterRef, ChapterRange, BookStructure
  data/epub/model/ContentBlock.kt        ContentBlock, StyledText, StyleSpan, InlineStyle
  data/epub/EpubParser.kt                parse(File): BookStructure, InvalidEpubException
  data/epub/EpubPaths.kt                 resolve href tương đối, URL-decode, tách anchor
  data/epub/ChapterContentLoader.kt      ZipFile + BookStructure -> List<ContentBlock>
  data/epub/XhtmlBlockExtractor.kt       Jsoup Element -> blocks (dùng bởi loader)
  data/book/BookEntity.kt, BookDao.kt, AppDatabase.kt
  data/book/BookFiles.kt                 đường dẫn epub/json/cover theo id
  data/book/BookImporter.kt              InputStream -> ImportResult
  data/book/BookRepository.kt
  data/settings/ReaderFont.kt, ReaderTheme.kt, ReaderSettings.kt, SettingsRepository.kt
  domain/pagination/Measured.kt          MeasuredBlock, MeasuredText, MeasuredImage, MeasuredSeparator, BlockMeasurer
  domain/pagination/Page.kt              PageFragment, Page, PaginatedChapter
  domain/pagination/Paginator.kt
  domain/reader/ReaderWindow.kt          PageLocation, ReaderWindow
  domain/reader/ProgressCalculator.kt
  ui/navigation/AppNavHost.kt            LibraryRoute, ReaderRoute
  ui/component/PreviewData.kt
  ui/theme/InkColors.kt, InkTheme.kt, InkType.kt  token Ngày/Đêm, CompositionLocal, MaterialTheme dựng tay
  ui/theme/ReaderColors.kt, ReaderFonts.kt
  ui/component/ink/PaperBackground.kt, BrushStroke.kt, InkPageHeader.kt, Seal.kt, FormationArray.kt, InkButton.kt
  ui/screen/library/LibraryScreen.kt, LibraryViewModel.kt
  ui/screen/library/compose/BookCard.kt, EmptyLibrary.kt, DeleteBookDialog.kt
  ui/screen/reader/ReaderScreen.kt, ReaderViewModel.kt, ReaderUiState.kt
  ui/screen/reader/ComposeBlockMeasurer.kt, ZipImageLoader.kt
  ui/screen/reader/compose/PageView.kt, PageStatusLine.kt, ReaderTopBar.kt, ReaderBottomBar.kt,
                           TocSheet.kt, SettingsSheet.kt, LoadingPage.kt
app/src/main/res/font/                   noto_serif_{regular,medium,semibold,bold,italic,bold_italic}.ttf, literata.ttf, literata_italic.ttf
app/src/main/res/drawable/               ic_lucide_*.xml (plus, arrow_left, list, type, sun, moon, trash_2)
app/src/test/java/com/dev/epubr_eader/   testutil/TestEpub.kt + test theo từng task
```

---

### Task 1: Build setup, Hilt app, git

**Files:**
- Modify: `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `.gitignore`
- Create: `app/src/main/java/com/dev/epubr_eader/EpubReaderApp.kt`

**Interfaces:**
- Produces: `@HiltAndroidApp class EpubReaderApp : Application()`, khai báo trong manifest qua `android:name=".EpubReaderApp"`.

- [ ] **Step 1: Khởi tạo git.** Chạy `git init`. Thêm `samples/` và `.codegraph/` vào `.gitignore`. Commit trạng thái hiện tại với message `chore: initial template with AGP 9.2.0 / Gradle 9.5.1`.
- [ ] **Step 2: Thêm dependencies vào version catalog.**
  - Plugin: `com.google.dagger.hilt.android`, `com.google.devtools.ksp`, `org.jetbrains.kotlin.plugin.serialization` (cùng version Kotlin), `androidx.room`.
  - Lib: `hilt-android`, `hilt-compiler` (ksp), `androidx.hilt:hilt-navigation-compose`, `room-runtime`, `room-ktx`, `room-compiler` (ksp), `datastore-preferences`, `navigation-compose`, `kotlinx-serialization-json`, `org.jsoup:jsoup`, `io.coil-kt.coil3:coil-compose`, `lifecycle-runtime-compose`, `lifecycle-viewmodel-compose`, `kotlinx-coroutines-test` (test).
  - Mỗi lib lấy bản stable mới nhất chạy được với Kotlin 2.4.20 và AGP 9.2.0. Project dùng Kotlin tích hợp sẵn của AGP 9, không thêm plugin `kotlin-android`.
  - Room: dùng `room { schemaDirectory("$projectDir/schemas") }`.
- [ ] **Step 3: Tạo `EpubReaderApp`** và khai báo trong manifest.
- [ ] **Step 4: Verify.** Chạy `./gradlew :app:assembleDebug :app:testDebugUnitTest`. Kết quả mong đợi: `BUILD SUCCESSFUL`.
- [ ] **Step 5: Commit.** `build: add hilt, room, datastore, navigation, jsoup, coil`

---

### Task 2: Model sách + EpubParser

**Files:**
- Create: `data/epub/model/BookStructure.kt`, `data/epub/EpubPaths.kt`, `data/epub/EpubParser.kt`
- Test: `app/src/test/.../testutil/TestEpub.kt`, `app/src/test/.../data/epub/EpubParserTest.kt`

**Interfaces:**
- Produces:
```kotlin
@Serializable data class SpineItem(val path: String, val sizeBytes: Long)          // path = full zip entry, vd "OEBPS/Text/C1.xhtml"
@Serializable data class ChapterRef(val title: String, val startSpine: Int, val startAnchor: String?)
data class ChapterRange(val startSpine: Int, val startAnchor: String?, val endSpine: Int, val endAnchor: String?) // endAnchor = id dừng (không gồm); null = hết file endSpine
@Serializable data class BookStructure(val title: String, val author: String?, val coverPath: String?, val spine: List<SpineItem>, val chapters: List<ChapterRef>) {
    fun rangeOf(chapterIndex: Int): ChapterRange
}
class InvalidEpubException(message: String, cause: Throwable? = null) : Exception(message, cause)
class EpubParser { fun parse(file: File): BookStructure }   // ném InvalidEpubException
object EpubPaths { fun resolve(baseFilePath: String, href: String): Pair<String, String?> } // (zipPath, anchor), URL-decode, chuẩn hoá "../"
```
- `TestEpub.build(dir: File, files: Map<String, String>, name: String = "t.epub"): File` tạo ZIP; tự thêm `mimetype` và `META-INF/container.xml` trỏ tới `OEBPS/content.opf` nếu `files` chưa có.

Cách `rangeOf(i)` tính điểm kết thúc của chương i, dựa vào chương kế (k = `startSpine` của chương i+1):
- Chương kế có `startAnchor == null` → chương i kết thúc ở `endSpine = k - 1`, `endAnchor = null`.
- Chương kế có anchor → `endSpine = k`, `endAnchor` = anchor đó.
- Chương cuối → `endSpine = spine.lastIndex`, `endAnchor = null`.

Quy tắc dựng danh sách `chapters` (đây là quyết định của kế hoạch):
1. **Đọc mục lục:**
   - Ưu tiên nav EPUB3: item trong manifest có `properties` chứa `nav`; lấy các thẻ `nav[epub:type=toc] a[href]` theo thứ tự trong tài liệu.
   - Không có thì dùng NCX: `spine[toc]` hoặc item có media-type `application/x-dtbncx+xml`; lấy tất cả `navPoint` theo thứ tự tài liệu (làm phẳng cây). Tên chương = `navLabel/text`, trim.
   - Đọc mọi file XML bằng `Jsoup.parse(..., Parser.xmlParser())`.
2. **Chuyển mỗi mục thành vị trí:** mỗi mục thành `(spineIndex, anchor)`. Bỏ các mục trỏ tới file không có trong spine.
3. **Lọc trùng/lùi:** giữ một mục nếu `spineIndex > prev.spineIndex`, hoặc nếu cùng spine nhưng `anchor != null && anchor != prev.anchor`.
4. **Không còn mục nào** → mỗi file spine là một chương, tên `"Chương ${i + 1}"`.
5. **Có file đứng trước mục đầu tiên:** nếu mục đầu tiên không phải `(0, null)`, chèn thêm `ChapterRef(title = <tên sách>, 0, null)` vào đầu danh sách.
6. **Bìa** được tìm theo thứ tự:
   - `<meta name="cover" content=ID>` → href của item đó;
   - không có thì item có `properties~=cover-image`;
   - không có thì item ảnh có id hoặc href chứa `cover`;
   - không có thì `null`.
7. **Tên sách** = `dc:title`; nếu thiếu thì lấy tên file bỏ đuôi. Tác giả = `dc:creator` đầu tiên, hoặc `null`.
8. **Kích thước** `sizeBytes` = `ZipEntry.size` của từng file spine.

- [ ] **Step 1: Viết test fail.**
```kotlin
@Test fun parsesSampleBook() {
    val f = File("../samples/Trận Vấn Trường Sinh - Quan Hư.epub"); assumeTrue(f.exists())
    val b = EpubParser().parse(f)
    assertEquals("Trận Vấn Trường Sinh", b.title); assertEquals("Quan Hư", b.author)
    assertEquals(2073, b.spine.size)
    assertTrue(b.coverPath!!.endsWith("cover.jpg"))
    val c1 = b.chapters.indexOfFirst { it.title == "Chương 1: Mặc Hoạ" }
    assertEquals("OEBPS/Text/C1.xhtml", b.spine[b.chapters[c1].startSpine].path)
    assertEquals("Chương 2070: Thật hay giả (3)", b.chapters.last().title)
    assertEquals(0, b.chapters.first().startSpine)
}
@Test fun ncxAnchorsSplitOneFileIntoChapters()   // 1 file a.xhtml, NCX trỏ a.xhtml#c1, a.xhtml#c2 -> 2 chapters (+ chương đầu nếu c1 không ở (0,null)); rangeOf(last-1).endAnchor == "c2"
@Test fun navXhtmlPreferredOverNcx()             // có cả nav lẫn ncx với tên khác nhau -> dùng tên từ nav
@Test fun noTocFallsBackToSpine()                // 3 file, không toc -> titles ["Chương 1","Chương 2","Chương 3"]
@Test fun leadingSpineItemsGetBookTitleChapter() // spine [cover.xhtml, c1.xhtml], toc chỉ c1 -> chapters[0] == ChapterRef(<title>, 0, null)
@Test fun hrefWithSpacesAndDotDotResolves()      // EpubPaths.resolve("OEBPS/Text/a.xhtml", "../Text/b%20c.xhtml#x") == ("OEBPS/Text/b c.xhtml", "x")
@Test fun notAZipThrowsInvalidEpub()             // file text thường -> assertThrows<InvalidEpubException>
@Test fun missingOpfThrowsInvalidEpub()          // zip có container.xml trỏ file không tồn tại
```
- [ ] **Step 2: Chạy test.** `./gradlew :app:testDebugUnitTest --tests "com.dev.epubr_eader.data.epub.EpubParserTest"`. Mong đợi: FAIL (chưa có class).
- [ ] **Step 3: Implement** theo các Interfaces và quy tắc ở trên.
- [ ] **Step 4: Chạy lại test.** Mong đợi: PASS.
- [ ] **Step 5: Commit.** `feat: parse epub structure (opf, ncx, nav, chapter mapping)`

---

### Task 3: Nội dung chương → khối

**Files:**
- Create: `data/epub/model/ContentBlock.kt`, `data/epub/XhtmlBlockExtractor.kt`, `data/epub/ChapterContentLoader.kt`
- Test: `app/src/test/.../data/epub/ChapterContentLoaderTest.kt`

**Interfaces:**
- Consumes: `BookStructure.rangeOf`, `EpubPaths.resolve` (Task 2).
- Produces:
```kotlin
enum class InlineStyle { BOLD, ITALIC, UNDERLINE, SUPERSCRIPT, SUBSCRIPT }
data class StyleSpan(val start: Int, val end: Int, val style: InlineStyle)
data class StyledText(val text: String, val spans: List<StyleSpan> = emptyList())
sealed interface ContentBlock {
    data class Heading(val level: Int, val text: StyledText) : ContentBlock
    data class Paragraph(val text: StyledText) : ContentBlock
    data class Image(val path: String) : ContentBlock        // full zip entry path
    data object Separator : ContentBlock
}
class ChapterContentLoader(private val zip: ZipFile, private val structure: BookStructure) {
    fun load(chapterIndex: Int): List<ContentBlock>
}
```
*(Khác spec: spec dùng `AnnotatedString`, kế hoạch dùng `StyledText` thuần Kotlin để test chạy được trên JVM. Bước đổi sang `AnnotatedString` làm ở Task 9.)*

Quy tắc trích nội dung, đi cây `body` theo thứ tự tài liệu:
- **Thẻ khối:** `p, div, li, blockquote, section, article, td, th, dd, dt, pre, figure, figcaption, h1..h6`. Gặp thẻ khối thì kết thúc đoạn đang gom.
- **Thẻ inline:**
  - `b/strong` → BOLD; `i/em/cite` → ITALIC; `u` → UNDERLINE; `sup` → SUPERSCRIPT; `sub` → SUBSCRIPT.
  - `br` trong đoạn → `\n`.
  - Bỏ qua `script, style, head`.
- **`h1..h6`** → `Heading(level)`. **`li`** → thêm tiền tố `"• "`. **`hr`** → `Separator`.
- **Ảnh:** `img[src]` và `svg image[xlink:href | href]` → kết thúc đoạn đang gom rồi tạo `Image`. Nếu entry không có trong zip thì bỏ qua.
- **Khoảng trắng:**
  - Ngoài `pre`, gộp mọi chuỗi khoảng trắng thành một dấu cách.
  - Trim đầu/cuối mỗi đoạn, và trim quanh `\n`.
  - Bỏ đoạn rỗng.
- **Cắt theo anchor:**
  - Ở file `startSpine`, nếu có `startAnchor` thì chỉ lấy từ phần tử có `id == startAnchor` trở đi.
  - Ở file `endSpine`, nếu có `endAnchor` thì dừng ngay trước phần tử có `id == endAnchor`.
  - Nếu không tìm thấy anchor thì lấy cả file.

- [ ] **Step 1: Viết test fail.**
```kotlin
@Test fun sampleChapterOneBlocks() {          // sample, chương "Chương 1: Mặc Hoạ"
    val blocks = loaderFor(sample).load(c1)
    assertEquals(ContentBlock.Heading(1, StyledText("Chương 1: Mặc Hoạ")), blocks[0])
    assertEquals("Đạo Lịch ngày mùng 10 tháng 9 năm 20022.", (blocks[1] as ContentBlock.Paragraph).text.text)
    assertTrue(blocks.size > 50)
}
@Test fun inlineStylesBecomeSpans()           // <p>a <b>bc</b> <i>d</i></p> -> "a bc d", spans [BOLD 2..4, ITALIC 5..6]
@Test fun brInsideParagraphIsNewline()        // <p>x<br/>y</p> -> "x\ny"; <br/> đứng riêng giữa các <p> -> không tạo block
@Test fun whitespaceCollapsedAndEmptyDropped() // <p>  a \n  b </p><p>   </p> -> ["a b"]
@Test fun anchorsCutChapters()                // a.xhtml: <h2 id="c1">A</h2><p>1</p><h2 id="c2">B</h2><p>2</p>; chương c1 -> [Heading A, "1"]; chương c2 -> [Heading B, "2"]
@Test fun chapterSpanningTwoFiles()           // toc trỏ a.xhtml và c.xhtml, spine a,b,c -> chương 1 gồm nội dung a + b
@Test fun missingImageIsSkipped()             // <img src="nope.png"/> -> không có Image block, không throw
@Test fun imagePathResolvedRelativeToFile()   // OEBPS/Text/a.xhtml có <img src="../Images/x.jpg"/> -> Image("OEBPS/Images/x.jpg")
```
- [ ] **Step 2: Chạy test** với `--tests "com.dev.epubr_eader.data.epub.ChapterContentLoaderTest"`. Mong đợi: FAIL.
- [ ] **Step 3: Implement** theo quy tắc ở trên.
- [ ] **Step 4: Chạy lại test.** Mong đợi: PASS.
- [ ] **Step 5: Commit.** `feat: extract chapter content blocks from xhtml`

---

### Task 4: Paginator (thuần, đo qua interface)

**Files:**
- Create: `domain/pagination/Measured.kt`, `domain/pagination/Page.kt`, `domain/pagination/Paginator.kt`
- Test: `app/src/test/.../domain/pagination/PaginatorTest.kt` (có `FakeMeasurer`)

**Interfaces:**
- Consumes: `ContentBlock` (Task 3).
- Produces:
```kotlin
sealed interface MeasuredBlock { val height: Int }
interface MeasuredText : MeasuredBlock {
    val lineCount: Int
    fun lineTop(line: Int): Int; fun lineBottom(line: Int): Int
    fun lineStart(line: Int): Int; fun lineEnd(line: Int): Int     // offset ký tự trong text của block
}
data class MeasuredImage(override val height: Int) : MeasuredBlock   // đã scale theo chiều rộng trang
data class MeasuredSeparator(override val height: Int) : MeasuredBlock
fun interface BlockMeasurer { fun measure(block: ContentBlock): MeasuredBlock }

sealed interface PageFragment { val blockIndex: Int }
data class TextFragment(override val blockIndex: Int, val firstLine: Int, val lastLine: Int) : PageFragment // lastLine inclusive
data class ImageFragment(override val blockIndex: Int, val height: Int) : PageFragment
data class SeparatorFragment(override val blockIndex: Int) : PageFragment
data class Page(val fragments: List<PageFragment>, val startOffset: Int)
class PaginatedChapter(val chapterIndex: Int, val blocks: List<ContentBlock>, val measured: List<MeasuredBlock>, val pages: List<Page>, val textLength: Int) {
    fun pageIndexForOffset(offset: Int): Int   // trang cuối có startOffset <= offset; 0 nếu offset < 0; clamp
}
object Paginator {
    fun paginate(chapterIndex: Int, blocks: List<ContentBlock>, measurer: BlockMeasurer, pageHeight: Int, blockSpacing: Int): PaginatedChapter
}
```

**Offset chương:** mỗi block chiếm `text.length + 1` ký tự (Heading, Paragraph), hoặc `1` ký tự (Image, Separator). `textLength` là tổng các giá trị này. `startOffset` của một trang bằng `blockStart + lineStart(firstLine)` của fragment đầu tiên. Fragment ảnh hoặc separator thì dùng `blockStart`.

**Quy tắc xếp trang:**
- `blockSpacing` chỉ chèn giữa hai fragment trên cùng một trang, không chèn ở đầu trang.
- Đặt từng dòng của text, dòng nào không vừa thì sang trang mới. Dòng cao hơn cả trang vẫn đặt một mình trên một trang để không lặp vô hạn.
- Ảnh cao hơn `pageHeight` → scale xuống `height = pageHeight`. Ảnh không vừa phần trang còn lại → sang trang mới.
- **Heading giữ cùng dòng sau:** nếu một Heading nằm cuối trang mà dòng đầu của block kế không vừa, chuyển Heading sang trang mới. Trường hợp Heading đang ở đầu trang thì giữ nguyên.
- Không có block nào → `pages = [Page(emptyList(), 0)]`.

- [ ] **Step 1: Viết test fail.** `FakeMeasurer`: mỗi dòng cao 10px, mỗi dòng 10 ký tự, ảnh cao bằng giá trị trong map, separator cao 4px.
```kotlin
@Test fun paragraphsFillPagesInOrder()              // 3 đoạn 25 ký tự (3 dòng=30px), pageHeight 70, spacing 0 -> trang 1: đoạn0 (30) + đoạn1 (30), trang 2: đoạn2
@Test fun paragraphSplitAcrossPages()               // 1 đoạn 100 ký tự (10 dòng), pageHeight 40 -> 3 trang; pages[1].fragments == [TextFragment(0, 4, 7)]; pages[1].startOffset == 40
@Test fun pageIndexForOffsetInsideSplitParagraph()  // như trên: pageIndexForOffset(55) == 1, (80) == 2, (0) == 0, (9999) == 2
@Test fun emptyChapterHasOnePage()                  // blocks rỗng -> pages.size == 1, textLength == 0
@Test fun tallImageIsScaledToPage()                 // Image cao 500, pageHeight 100 -> ImageFragment(0, 100) một mình một trang
@Test fun headingNotOrphanedAtPageBottom()          // đoạn 7 dòng (70), heading 1 dòng, đoạn 3 dòng; pageHeight 80 -> heading ở đầu trang 2
@Test fun spacingNotAddedAtTopOfPage()              // spacing 5: hai đoạn 4 dòng, pageHeight 85 -> cùng trang (40+5+40); pageHeight 84 -> 2 trang và trang 2 bắt đầu y=0
@Test fun lineTallerThanPageDoesNotLoop()           // dòng cao 10, pageHeight 5 -> mỗi dòng một trang, kết thúc
```
- [ ] **Step 2: Chạy test.** Mong đợi: FAIL.
- [ ] **Step 3: Implement** `Paginator.paginate` và `pageIndexForOffset` (dùng binary search trên `startOffset`).
- [ ] **Step 4: Chạy lại test.** Mong đợi: PASS.
- [ ] **Step 5: Commit.** `feat: paginate chapter blocks into pages`

---

### Task 5: ReaderWindow + ProgressCalculator

**Files:**
- Create: `domain/reader/ReaderWindow.kt`, `domain/reader/ProgressCalculator.kt`
- Test: `app/src/test/.../domain/reader/ReaderWindowTest.kt`, `ProgressCalculatorTest.kt`

**Interfaces:**
- Consumes: `PaginatedChapter` (Task 4), `BookStructure` (Task 2).
- Produces:
```kotlin
data class PageLocation(val chapterIndex: Int, val pageInChapter: Int, val pageCountInChapter: Int)
class ReaderWindow(val chapters: List<PaginatedChapter>) {     // chapterIndex liên tiếp, tăng dần; không rỗng
    val pageCount: Int
    val firstChapter: Int; val lastChapter: Int
    fun locate(globalPage: Int): PageLocation
    fun globalPageOf(chapterIndex: Int, pageInChapter: Int): Int
    fun pageKey(globalPage: Int): Long                        // (chapterIndex.toLong() shl 32) or pageInChapter
    fun chapter(chapterIndex: Int): PaginatedChapter?
    fun withChapters(newChapters: List<PaginatedChapter>): ReaderWindow   // thay toàn bộ, sắp theo chapterIndex
}
object ProgressCalculator {
    fun chapterWeights(structure: BookStructure): LongArray
    fun percent(weights: LongArray, chapterIndex: Int, charOffset: Int, chapterTextLength: Int): Float  // 0f..100f
}
```
**Trọng số mỗi chương** = tổng `sizeBytes` của các file spine mà chương đó đi qua. Nếu một file được nhiều chương dùng chung (do cắt theo anchor), chia đều kích thước file đó cho các chương ấy.

**Công thức %:** `(sum(weights[0 until c]) + weights[c] * charOffset / max(1, textLength)) / sum(weights) * 100`.

- [ ] **Step 1: Viết test fail.**
```kotlin
@Test fun locateAcrossChapters()                 // chương 4 (3 trang), 5 (2 trang): locate(3) == PageLocation(5, 0, 2); globalPageOf(5,1) == 4
@Test fun prependShiftsGlobalIndexButKeepsKey()  // w=[5]; w2=w.withChapters([4]+w.chapters); key của (5,0) giống nhau; globalPageOf(5,0) tăng đúng bằng số trang chương 4
@Test fun percentAtChapterStartAndMiddle()       // weights [100,100]: percent(w,1,0,10)==50f; percent(w,1,5,10)==75f; percent(w,0,0,0)==0f
@Test fun sharedFileWeightSplitEvenly()          // spine [a=300], 3 chương trong a -> weights [100,100,100]
@Test fun sampleWeightsSumToSpineBytes()         // sample: weights.sum() == spine.sumOf { it.sizeBytes }
```
- [ ] **Step 2: Chạy test.** Mong đợi: FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Chạy lại test.** Mong đợi: PASS.
- [ ] **Step 5: Commit.** `feat: reader window and progress calculation`

---

### Task 6: Lưu trữ — Room, file sách, importer, settings

**Files:**
- Create: `data/book/BookEntity.kt`, `BookDao.kt`, `AppDatabase.kt`, `BookFiles.kt`, `BookImporter.kt`, `BookRepository.kt`, `data/settings/ReaderFont.kt`, `ReaderTheme.kt`, `ReaderSettings.kt`, `SettingsRepository.kt`, `di/AppModule.kt`
- Test: `app/src/test/.../data/book/BookImporterTest.kt` (dùng `FakeBookDao` trong test)

**Interfaces:**
- Consumes: `EpubParser`, `BookStructure` (Task 2).
- Produces:
```kotlin
@Entity(tableName = "books") data class BookEntity(
    @PrimaryKey val id: String, val title: String, val author: String?, val hasCover: Boolean,
    val chapterCount: Int, val addedAt: Long, val lastOpenedAt: Long? = null,
    val chapterIndex: Int = 0, val charOffset: Int = 0, val progressPercent: Float = 0f)
@Dao interface BookDao {
    @Query("SELECT * FROM books ORDER BY COALESCE(lastOpenedAt, addedAt) DESC") fun observeAll(): Flow<List<BookEntity>>
    suspend fun get(id: String): BookEntity?
    suspend fun insert(book: BookEntity)
    suspend fun delete(id: String)
    suspend fun updateProgress(id: String, chapterIndex: Int, charOffset: Int, progressPercent: Float, openedAt: Long)
}
class BookFiles(val root: File) { fun epub(id: String): File; fun structure(id: String): File; fun cover(id: String): File; fun deleteAll(id: String) }
sealed interface ImportResult { data class Added(val title: String) : ImportResult; data class Duplicate(val title: String) : ImportResult; data object Invalid : ImportResult }
class BookImporter(private val files: BookFiles, private val dao: BookDao, private val parser: EpubParser, private val now: () -> Long) {
    suspend fun import(input: InputStream): ImportResult
}
class BookRepository @Inject constructor(...) {
    fun observeBooks(): Flow<List<BookEntity>>
    suspend fun importUris(uris: List<Uri>): List<ImportResult>      // ContentResolver.openInputStream -> BookImporter, Dispatchers.IO
    suspend fun book(id: String): BookEntity?
    suspend fun structure(id: String): BookStructure                 // đọc JSON, cache theo id
    fun openZip(id: String): ZipFile
    fun coverFile(id: String): File?
    suspend fun delete(id: String)
    suspend fun saveProgress(id: String, chapterIndex: Int, charOffset: Int, percent: Float)
}
enum class ReaderFont { NOTO_SERIF, LITERATA, SYSTEM }        // ReaderFont.kt
enum class ReaderTheme { PAPER, TEA, INK_NIGHT }              // ReaderTheme.kt — Giấy / Trà / Đêm Mực
data class ReaderSettings(val font: ReaderFont = ReaderFont.NOTO_SERIF, val fontSizeSp: Int = 18, val lineHeight: Float = 1.5f,
                          val marginDp: Int = 20, val theme: ReaderTheme = ReaderTheme.PAPER)
class SettingsRepository @Inject constructor(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<ReaderSettings>
    suspend fun update(transform: (ReaderSettings) -> ReaderSettings)   // clamp theo khoảng trong Global Constraints
}
```
Các bước của `BookImporter.import` *(quyết định của kế hoạch)*:
1. Stream input vào file tạm `root/.import-<random>.tmp`, đồng thời tính SHA-256. `id` = chuỗi hex thường của hash.
2. Nếu `dao.get(id) != null` → xoá file tạm, trả về `Duplicate(title đã lưu)`.
3. Gọi `parser.parse(tmp)`. Nếu ném `InvalidEpubException` hoặc `IOException` → xoá file tạm, trả về `Invalid`.
4. Đổi tên file tạm thành `epub(id)`. Ghi `structure(id)` bằng kotlinx.serialization JSON.
5. Ghi bìa: copy nguyên byte của entry bìa vào `cover(id)`, không resize (Coil tự downsample khi hiển thị). Có bìa thì `hasCover = true`.
6. `insert(BookEntity(...))`, trả về `Added`.

`BookFiles.root` = `context.filesDir/books`. `AppModule` cung cấp `AppDatabase` (tên `"epub_reader.db"`), `BookDao`, `BookFiles`, `EpubParser`, và `DataStore<Preferences>` (tên `"reader_settings"`).

- [ ] **Step 1: Viết test fail** (dùng `runTest`, `TemporaryFolder`, `FakeBookDao` lưu trong map).
```kotlin
@Test fun importsSampleBook()       // sample -> Added("Trận Vấn Trường Sinh"); epub/structure/cover tồn tại; dao có entity chapterCount == structure.chapters.size
@Test fun duplicateIsDetected()     // import 2 lần -> Duplicate(...); thư mục root chỉ có 3 file của sách
@Test fun invalidFileLeavesNoFiles()// input "hello".byteInputStream() -> Invalid; root.listFiles() rỗng
@Test fun structureJsonRoundTrips() // Json.decodeFromString<BookStructure>(structure file) == parser.parse(epub file)
```
- [ ] **Step 2: Chạy test.** Mong đợi: FAIL.
- [ ] **Step 3: Implement** toàn bộ các file ở trên, kể cả `SettingsRepository`, `BookRepository` và `AppModule`.
- [ ] **Step 4: Verify.** Test PASS, và `./gradlew :app:assembleDebug` thành công (Room/Hilt KSP generate không lỗi).
- [ ] **Step 5: Commit.** `feat: book storage, importer, reader settings`

---

### Task 7: Hệ thiết kế thủy mặc cho Compose

**Files:**
- Create: `ui/theme/InkColors.kt`, `ui/theme/InkTheme.kt`, `ui/theme/InkType.kt`, `ui/component/ink/PaperBackground.kt`, `BrushStroke.kt`, `InkPageHeader.kt`, `Seal.kt`, `FormationArray.kt`, `InkButton.kt`, `res/font/noto_serif_*.ttf`, `res/drawable/ic_lucide_*.xml`
- Modify: `ui/theme/Theme.kt` (thay `EpubReaderTheme` bằng `InkTheme`; xoá `Color.kt`/`Type.kt` của template nếu không còn dùng), `MainActivity.kt`, `res/values/themes.xml` (window background = paper để không nháy trắng)

**Interfaces:**
- Produces:
```kotlin
@Immutable data class InkColors(
    val paper: Color, val body: Color, val panel: Color, val panelBorder: Color, val border: Color,
    val subtle: Color, val hover: Color, val inkWash: Color, val text: Color, val dimmed: Color,
    val primary: Color, val onPrimary: Color, val seal: Color, val positive: Color, val negative: Color,
    val grain: Color, val formation: Color, val isNight: Boolean)
object InkPalette { val Day: InkColors; val Night: InkColors }       // hex đúng tokens.md §2
val LocalInkColors: ProvidableCompositionLocal<InkColors>
object Ink { val colors: InkColors @Composable get; val type: InkType @Composable get }
@Immutable data class InkType(val pageTitle: TextStyle, val sheetTitle: TextStyle, val body: TextStyle, val label: TextStyle, val caption: TextStyle, val number: TextStyle)
val NotoSerif: FontFamily                                            // 400/500/600/700 + italic
@Composable fun InkTheme(night: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit)
@Composable fun PaperBackground(modifier: Modifier = Modifier, color: Color = Ink.colors.paper, grain: Color = Ink.colors.grain, content: @Composable BoxScope.() -> Unit)
@Composable fun BrushStroke(modifier: Modifier = Modifier, width: Dp = 120.dp, color: Color = Ink.colors.seal)
@Composable fun InkPageHeader(title: String, glyph: String, modifier: Modifier = Modifier, actions: @Composable RowScope.() -> Unit = {})
@Composable fun Seal(text: String, modifier: Modifier = Modifier, size: Dp = 36.dp, tilt: Float = -4f)
@Composable fun FormationArray(modifier: Modifier = Modifier, color: Color = Ink.colors.formation, glow: Boolean = Ink.colors.isNight)
@Composable fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, tone: InkButtonTone = InkButtonTone.Primary)  // Primary (primary/onPrimary), Outline (viền border), Danger (chữ negative)
```
**Cách port:** chép logic từ `~/.claude/skills/ink-wash-ui/assets/flutter/` (`palette.dart`, `app_theme.dart`, `paper_background.dart`, `page_header.dart`, `formation_array.dart`, `ink_widgets.dart`) và **giữ nguyên các con số**:
- **Path nét bút:** `M2 6 C 20 2, 50 3, 80 4.5 C 95 5.2, 108 5, 118 3.8 C 108 6.5, 92 7.6, 70 7.6 C 45 7.6, 18 8.4, 3 8.6 Z`, viewBox 120×10, alpha 0.85.
- **Trận pháp:** dùng toạ độ viewBox 600×600, chuỗi phù văn Thiên tự văn và bảng quẻ đúng như `formation_array.dart`.
  - Ba lớp xoay 240s, 180s (ngược chiều), 120s, dùng `rememberInfiniteTransition` hoặc một clock `withFrameNanos`.
  - Mỗi lớp được ghi một lần vào `Picture` hoặc `drawWithCache`; mỗi khung chỉ `rotate`.
  - Dừng khi `Settings.Global.ANIMATOR_DURATION_SCALE == 0`.
  - Glow ở Đêm dùng `BlurMaskFilter(2f, SOLID)` qua `nativeCanvas`.
- **Thớ giấy:** sinh một lần một `ImageBitmap` 240×240 nhiễu ngẫu nhiên (seed cố định) với màu `grain`, rồi vẽ lặp bằng `ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))`.
- **MaterialTheme dựng tay** (chỉ để các component Material bên trong dùng đúng màu):
  - `lightColorScheme`/`darkColorScheme` với primary, surface (= panel), background (= paper), onSurface (= text), outline (= border), error (= negative), secondary (= seal);
  - `surfaceTint = Color.Transparent`;
  - `shapes` bo 4dp;
  - `typography` dùng toàn bộ `NotoSerif`.
- **Font Noto Serif:** tải bằng `https://github.com/notofonts/notofonts.github.io/raw/main/fonts/NotoSerif/hinted/ttf/NotoSerif-{Regular,Medium,SemiBold,Bold,Italic,BoldItalic}.ttf`, lưu với tên snake_case.
- **Icon Lucide:** lấy SVG từ `https://unpkg.com/lucide-static/icons/<name>.svg` cho `plus, arrow-left, list, type, sun, moon, trash-2`, rồi đổi sang vector drawable 24dp, stroke 1.5, màu `#000000` (tint khi dùng).

- [ ] **Step 1: Implement** các file trên. Preview cho mỗi thành phần ở cả Ngày lẫn Đêm:
  - `PaperBackground`; `InkPageHeader("Tủ sách", "書")`; `Seal("42%")` và `Seal("書", size = 56.dp)`; `FormationArray`;
  - `InkButton` ở 3 tone; `BrushStroke`;
  - một preview "bảng màu" liệt kê mọi token kèm hex.
- [ ] **Step 2: Verify.** `./gradlew :app:assembleDebug` thành công. Mở preview hoặc chạy app trên máy (MainActivity tạm hiển thị `InkPageHeader` trên `PaperBackground` với `FormationArray` phía sau), rồi kiểm tra theo checklist của skill:
  - không còn chỗ nào trắng tinh hoặc đen tuyền;
  - dấu tiếng Việt hiển thị đúng ("Tủ sách", "Mặc Hoạ ữ ỵ");
  - glyph và trận pháp chỉ mờ nhẹ, xoay rất chậm, không chặn chạm;
  - bật "Remove animations" trong Developer options thì trận pháp đứng yên.
- [ ] **Step 3: Commit.** `feat: ink-wash design system for compose`

---

### Task 8: Tủ sách + điều hướng

**Files:**
- Create: `ui/navigation/AppNavHost.kt`, `ui/component/PreviewData.kt`, `ui/screen/library/LibraryScreen.kt`, `LibraryViewModel.kt`, `compose/BookCard.kt`, `compose/EmptyLibrary.kt`, `compose/DeleteBookDialog.kt`
- Modify: `MainActivity.kt` (bỏ `Greeting`, thêm `@AndroidEntryPoint`, `setContent { InkTheme { AppNavHost() } }`), `res/values/strings.xml`

**Interfaces:**
- Consumes: `BookRepository`, `BookEntity`, `ImportResult` (Task 6).
- Produces:
```kotlin
@Serializable data object LibraryRoute
@Serializable data class ReaderRoute(val bookId: String)
data class LibraryUiState(val books: List<BookEntity> = emptyList(), val importing: Boolean = false)
@HiltViewModel class LibraryViewModel : ViewModel() {
    val state: StateFlow<LibraryUiState>
    val messages: Flow<String>                 // text Snackbar
    fun import(uris: List<Uri>); fun delete(id: String)
    fun coverFile(id: String): File?
}
@Composable fun LibraryScreen(onOpenBook: (String) -> Unit)
@Composable fun LibraryContent(state: LibraryUiState, coverOf: (String) -> File?, snackbarHostState: SnackbarHostState,
                               onAddClick: () -> Unit, onOpenBook: (String) -> Unit, onDeleteBook: (String) -> Unit)
```
**UI** (dùng các thành phần ở Task 7; không dùng `Scaffold`/`TopAppBar`/`FloatingActionButton`/`Card` của Material):
- **Khung màn hình:** `PaperBackground`, bên trong là `FormationArray` căn giữa phía sau nội dung. Phía trên là `InkPageHeader(title = "Tủ sách", glyph = "書")`.
- **Nút "Thêm sách":** FAB tự dựng, nền `seal`, bo 10dp, icon `ic_lucide_plus` màu paper. Nút mở `OpenMultipleDocuments` với MIME `arrayOf("application/epub+zip", "application/octet-stream")`.
- **Lưới sách:** `LazyVerticalGrid(GridCells.Adaptive(110.dp))`. Mỗi `BookCard` gồm:
  - Bìa tỉ lệ 2:3, viền `panelBorder`, có viền kép (một đường viền thứ hai lệch vào 5dp, màu paper 60%), bo 4dp.
  - Chưa có bìa thì hiện ô panel kèm chữ cái đầu của tên sách bằng serif cỡ lớn, màu dimmed.
  - Sách có `progressPercent > 0` có triện `Seal("xx%", size = 34.dp)` ở góc dưới-phải bìa, lệch ra ngoài 6dp.
  - Tên sách serif 14/600, tối đa 2 dòng; dưới đó là tác giả 12 dimmed.
- **Xoá:** nhấn giữ một cuốn → `DeleteBookDialog` (nền panel, bo 4dp, overlay 40%), gồm `InkButton` Outline "Huỷ" và Danger "Xoá".
- **Đang nhập sách:** một vạch mực mảnh chạy dưới header (`LinearProgressIndicator` màu seal, track trong suốt).
- **Tủ sách rỗng:** `EmptyLibrary`, gồm dòng "Chưa có sách nào" và "Nhấn + để thêm file EPUB từ máy" màu dimmed, đặt trên trận pháp.
- **Snackbar:** tự style lại thành nền text, chữ paper, bo 4dp.

**Snackbar** gộp kết quả nhập: "Đã thêm N sách", "N sách đã có trong tủ", "N file không phải EPUB hợp lệ". Mỗi phần chỉ hiện khi N > 0.

- [ ] **Step 1: Implement.** Viết đủ các file. Mỗi composable trong `compose/` có preview cho từng trạng thái: `BookCard` có/không bìa, 0%/đang đọc; `EmptyLibrary`; `DeleteBookDialog`. Thêm preview của `LibraryContent` cho các trạng thái rỗng, có sách, và đang nhập. Fake data đặt trong `PreviewData.kt`. `ReaderRoute` tạm thời trỏ tới một màn hình placeholder `Text(bookId)`.
- [ ] **Step 2: Verify.** `./gradlew :app:assembleDebug` thành công. Nếu có máy/emulator (`adb devices`), cài app, thêm file sample và kiểm tra: thấy bìa và tên sách; nhập lại lần nữa thì báo trùng; nhấn giữ thì xoá được.
- [ ] **Step 3: Commit.** `feat: library screen with import and delete`

---

### Task 9: Đo chữ Compose, font, màu đọc, vẽ trang

**Files:**
- Create: `ui/theme/ReaderColors.kt`, `ui/theme/ReaderFonts.kt`, `ui/screen/reader/ComposeBlockMeasurer.kt`, `ui/screen/reader/ZipImageLoader.kt`, `ui/screen/reader/compose/PageView.kt`, `ui/screen/reader/compose/PageStatusLine.kt`, `res/font/*`
- Test: `app/src/androidTest/.../ui/screen/reader/ComposeBlockMeasurerTest.kt`

**Interfaces:**
- Consumes: `BlockMeasurer`, `MeasuredText`, `PaginatedChapter`, `TextFragment` (Task 4); `ReaderSettings`, `ReaderFont`, `ReaderTheme` (Task 6).
- Produces:
```kotlin
data class ReaderColors(val background: Color, val text: Color, val secondaryText: Color)
data class ReaderPalette(val colors: ReaderColors, val grain: Color, val chrome: InkColors)   // chrome = InkPalette.Day cho PAPER/TEA, Night cho INK_NIGHT
fun ReaderTheme.palette(): ReaderPalette                           // màu theo Global Constraints; grain theo §5.8
fun ReaderFont.fontFamily(): FontFamily                              // NOTO_SERIF -> NotoSerif (Task 7), SYSTEM -> FontFamily.Serif
fun StyledText.toAnnotatedString(): AnnotatedString                  // BOLD->FontWeight.Bold, ITALIC->FontStyle.Italic, UNDERLINE->TextDecoration.Underline, SUP/SUB->BaselineShift + fontSize 0.75em
class ComposeBlockMeasurer(private val textMeasurer: TextMeasurer, private val settings: ReaderSettings,
                           private val widthPx: Int, private val density: Density, private val images: ZipImageLoader) : BlockMeasurer
class MeasuredTextLayout(val layout: TextLayoutResult) : MeasuredText  // dùng lại layout để vẽ
class ZipImageLoader(private val zip: ZipFile) { fun size(path: String): IntSize?; fun bitmap(path: String, maxWidth: Int): ImageBitmap? } // LRU 8 bitmap; size dùng inJustDecodeBounds
@Composable internal fun PageView(chapter: PaginatedChapter, pageIndex: Int, colors: ReaderColors, images: ZipImageLoader, blockSpacingPx: Int, modifier: Modifier = Modifier)
@Composable internal fun PageStatusLine(chapterTitle: String, pageInChapter: Int, pageCount: Int, percent: Float, clock: String, colors: ReaderColors, modifier: Modifier = Modifier)
```
**Font:**
- Noto Serif đã có từ Task 7. Ở task này chỉ tải thêm Literata từ repo `google/fonts` (bản quyền OFL):
  - `ofl/literata/Literata[opsz,wght].ttf` → `res/font/literata.ttf`
  - `Literata-Italic[opsz,wght].ttf` → `literata_italic.ttf`
- Literata là variable font, nên khai báo hai `Font(R.font.literata, weight = …, variationSettings = FontVariation.Settings(FontVariation.weight(…)))` cho weight 400/700, và làm tương tự với bản italic.

**Style đo chữ:**
- `fontSize = settings.fontSizeSp.sp`, `lineHeight = fontSize * settings.lineHeight`, `textAlign = TextAlign.Justify`.
- Heading: cỡ chữ ×1.3, `FontWeight.Bold`, căn giữa.
- `blockSpacing = 0.6 * fontSize` (đổi sang px).

**Đo:**
- Ảnh: `MeasuredImage(height = min(size.height * widthPx / size.width, …))`. Nếu không đọc được kích thước ảnh → coi như separator cao 0.
- `Separator` cao `1.5 * fontSize`.

**Vẽ trang:** `PageView` đặt trong `PaperBackground(color = palette.colors.background, grain = palette.grain)`, không có trang trí nào khác. Trang được vẽ bằng `Canvas`, xếp các fragment từ trên xuống theo cùng quy tắc spacing của Paginator):
- `TextFragment`: `translate(0, y - lineTop(firstLine))`, `clipRect(0, lineTop(firstLine), w, lineBottom(lastLine))`, rồi `drawText(layout, color = colors.text)`.
- Ảnh: vẽ căn giữa.
- Separator: vẽ `BrushStroke(width = 48.dp, color = text @ 35%)` ở giữa, thay cho "* * *".
- `PageStatusLine`: serif 12sp, màu `secondaryText`, chữ số đều (`fontFeatureSettings = "tnum"`).

- [ ] **Step 1: Viết instrumented test fail.**
```kotlin
@Test fun linesCoverWholeText()       // đoạn tiếng Việt 2000 ký tự, width 1000px: lineStart(0)==0, lineEnd(last)==text.length, lineCount>1
@Test fun paginatedPagesFitHeight()   // 80 Paragraph tự sinh (~150 ký tự tiếng Việt mỗi đoạn), width 1000px, pageHeight 1600px: mọi trang có tổng chiều cao fragment + spacing <= pageHeight; trang ghép lại phủ đủ mọi dòng
@Test fun vietnameseGlyphsRender()    // đo "Mặc Hoạ ữ ỵ" bằng NotoSerif và Literata: width > 0, không ném lỗi
```
- [ ] **Step 2: Chạy test.** `./gradlew :app:connectedDebugAndroidTest --tests "*ComposeBlockMeasurerTest"`. Lệnh này cần máy hoặc emulator; nếu không có thì ghi rõ "chưa chạy" trong báo cáo task và chuyển sang Step 3. Mong đợi: FAIL.
- [ ] **Step 3: Implement.** Thêm preview cho `PageView` (dùng một `PaginatedChapter` dựng sẵn trong `PreviewData.kt`, cho cả 3 nền Giấy/Trà/Đêm Mực) và cho `PageStatusLine`.
- [ ] **Step 4: Verify.** Instrumented test PASS (nếu có máy), và `assembleDebug` thành công.
- [ ] **Step 5: Commit.** `feat: compose text measurer, reader fonts and page rendering`

---

### Task 10: Màn đọc — pager liền mạch, vị trí đọc

**Files:**
- Create: `ui/screen/reader/ReaderUiState.kt`, `ReaderViewModel.kt`, `ReaderScreen.kt`, `compose/LoadingPage.kt`
- Modify: `ui/navigation/AppNavHost.kt` (thay placeholder)
- Test: `app/src/androidTest/.../ui/screen/reader/PagerKeyRetentionTest.kt`

**Interfaces:**
- Consumes: `BookRepository`, `SettingsRepository` (Task 6); `ChapterContentLoader` (Task 3); `Paginator` (Task 4); `ReaderWindow`, `ProgressCalculator` (Task 5); `ComposeBlockMeasurer`, `ZipImageLoader`, `PageView`, `PageStatusLine` (Task 9).
- Produces:
```kotlin
data class PageLayoutSpec(val widthPx: Int, val heightPx: Int, val density: Density, val fontResolver: FontFamily.Resolver)
data class ReaderUiState(
    val title: String = "", val chapterTitles: List<String> = emptyList(), val window: ReaderWindow? = null,
    val settings: ReaderSettings = ReaderSettings(), val controlsVisible: Boolean = false,
    val currentChapter: Int = 0, val loading: Boolean = true)
@HiltViewModel class ReaderViewModel : ViewModel() {
    val state: StateFlow<ReaderUiState>
    val scrollRequests: Flow<Int>                  // global page cần scrollToPage (không animate)
    val images: ZipImageLoader?
    fun onLayout(spec: PageLayoutSpec)             // gọi mỗi khi kích thước vùng trang đổi
    fun onPageSettled(globalPage: Int)
    fun jumpToChapter(chapterIndex: Int)           // dùng ở Task 11
    fun updateSettings(transform: (ReaderSettings) -> ReaderSettings)  // dùng ở Task 11
    fun toggleControls()
    fun percentFor(chapterIndex: Int, pageInChapter: Int): Float
    fun saveNow()                                  // gọi trong onStop/dispose
}
@Composable fun ReaderScreen(onBack: () -> Unit)
@Composable fun ReaderContent(state: ReaderUiState, pagerState: PagerState, images: ZipImageLoader?, clock: String,
                              percentFor: (Int, Int) -> Float, onTapLeft: () -> Unit, onTapRight: () -> Unit, onTapCenter: () -> Unit,
                              onLayout: (PageLayoutSpec) -> Unit, modifier: Modifier = Modifier)
```
Cách ViewModel xử lý (đây là quyết định của kế hoạch cho phần spec §6 để lại):
- **Mở sách:**
  - `book(id)` lấy `chapterIndex` và `charOffset`; `structure(id)`; `openZip(id)`.
  - Tạo `ChapterContentLoader`. Các block được cache theo LRU 5 chương, các `PaginatedChapter` theo LRU 3, khoá theo `(chapterIndex, settings, widthPx, heightPx)`.
  - Load và chia trang trên `Dispatchers.Default`.
- **Lần đầu `onLayout`, hoặc khi settings đổi:**
  - Chia trang chương hiện tại, đặt `window = [chương hiện tại]`.
  - Emit `scrollRequest(globalPageOf(chương, pageIndexForOffset(charOffset)))`.
  - Sau đó nạp hai chương kề bên như mục dưới đây.
- **Mỗi lần `onPageSettled(p)`:**
  - `locate(p)` → chương c. Cập nhật `charOffset` = `startOffset` của trang, và `currentChapter`.
  - Lưu tiến độ với debounce 500ms (`saveProgress`, kèm %).
  - Đảm bảo cửa sổ là `[c-1, c, c+1]` (cắt theo biên sách): nạp các chương còn thiếu trong background, rồi gán `window = window.withChapters(...)` trong một lần cập nhật state duy nhất. Thao tác này vừa chèn chương ở hai đầu vừa bỏ chương xa.
- **Giữ trang khi cửa sổ đổi:** pager dùng `key = { window.pageKey(it) }`. Compose Pager giữ trang đang hiển thị theo key khi có item được chèn hoặc xoá phía trước, nên cửa sổ đổi mà không phải scroll.
  - Fallback nếu test Step 1 fail: trong cùng `Snapshot.withMutableSnapshot`, đổi window và gọi `pagerState.requestScrollToPage(newIndexOfCurrentKey)`.
- **Trang loading:** nếu chương đích chưa chia xong (lần mở đầu tiên, hoặc nhảy xa), hiện `LoadingPage` toàn màn hình thay cho pager. `LoadingPage` là nền đọc hiện tại với một `FormationArray` cỡ 160dp ở giữa, không có spinner.

Vùng trang và các cử chỉ:
- **Vùng trang:** `BoxWithConstraints` trừ đi lề ngang `marginDp`, lề trên và dưới cố định 16dp, và chiều cao của 2 dòng trạng thái (trên: tên chương; dưới: `x/y` và `% · HH:mm`). Chiều cao 2 dòng này đo bằng `TextMeasurer` ở 12sp.
- **Chạm** (`pointerInput` với `detectTapGestures`): 1/3 bên trái → `animateScrollToPage(current - 1)`; 1/3 bên phải → `+1`; ở giữa → `toggleControls`.
- **Hệ thống:**
  - Ẩn system bars bằng `WindowInsetsControllerCompat`, behavior `BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`, khôi phục khi dispose.
  - Bật `Modifier.keepScreenOn()`.
  - Khi vào màn đặt `activity.requestedOrientation = SCREEN_ORIENTATION_PORTRAIT`, khi dispose đặt về `UNSPECIFIED`.
  - Đồng hồ cập nhật mỗi phút qua `LaunchedEffect`.

- [ ] **Step 1: Viết instrumented test fail.**
```kotlin
@Test fun prependKeepsVisiblePage()  // HorizontalPager với list key [(5,0),(5,1)], đang ở (5,1); đổi list thành [(4,0),(4,1),(4,2),(5,0),(5,1)] -> currentPage == 4, nội dung hiển thị vẫn là "(5,1)"
@Test fun trimFrontKeepsVisiblePage() // ngược lại: bỏ 3 trang đầu -> trang (5,1) vẫn hiển thị
```
- [ ] **Step 2: Chạy test.** `./gradlew :app:connectedDebugAndroidTest --tests "*PagerKeyRetentionTest"`. Nếu test FAIL vì Pager không giữ trang theo key, áp dụng cách fallback ở trên rồi viết test lại cho đúng cách đó.
- [ ] **Step 3: Implement** ViewModel, Screen và `LoadingPage`, kèm preview của `ReaderContent` (đang tải, đang đọc ở từng nền Giấy/Trà/Đêm Mực) và `LoadingPage`.
- [ ] **Step 4: Verify trên máy với file sample:**
  - mở sách → vào thẳng chương đọc dở;
  - vuốt qua cuối chương 1 → chương 2 hiện ngay, không nháy;
  - vuốt lùi từ trang đầu chương 3 → cuối chương 2, không nhảy trang;
  - thoát rồi mở lại → đúng trang đang đọc;
  - % trên tủ sách tăng lên.
  Không có máy thì ghi rõ trong báo cáo là chưa kiểm tra.
- [ ] **Step 5: Commit.** `feat: seamless multi-chapter reader with saved position`

---

### Task 11: Thanh điều khiển, mục lục, cài đặt

**Files:**
- Create: `ui/screen/reader/compose/ReaderTopBar.kt`, `ReaderBottomBar.kt`, `TocSheet.kt`, `SettingsSheet.kt`, `ui/screen/reader/enums/ReaderSheet.kt`
- Modify: `ReaderScreen.kt`, `ReaderViewModel.kt` (đã có sẵn `jumpToChapter` và `updateSettings`)

**Interfaces:**
- Consumes: `ReaderUiState`, `ReaderViewModel.jumpToChapter/updateSettings` (Task 10); `ReaderSettings`, các enum (Task 6); `ReaderTheme.palette()` (Task 9); `InkTheme`, `Seal`, `InkPageHeader`, `BrushStroke` (Task 7).
- Produces:
```kotlin
internal enum class ReaderSheet { NONE, TOC, SETTINGS }
@Composable internal fun ReaderTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier)
@Composable internal fun ReaderBottomBar(chapterIndex: Int, chapterCount: Int, chapterTitle: (Int) -> String, theme: ReaderTheme,   // màu lấy từ Ink.colors (bọc InkTheme theo palette.chrome)
    onTocClick: () -> Unit, onSettingsClick: () -> Unit, onThemeCycle: () -> Unit, onSeekChapter: (Int) -> Unit, modifier: Modifier = Modifier)
@Composable internal fun TocSheet(titles: List<String>, currentChapter: Int, onSelect: (Int) -> Unit, onDismiss: () -> Unit)
@Composable internal fun SettingsSheet(settings: ReaderSettings, onChange: ((ReaderSettings) -> ReaderSettings) -> Unit, onDismiss: () -> Unit)
```
**Hành vi:**
- **Màu:** mọi thanh và sheet dùng `palette.chrome`, bọc bằng `InkTheme(night = palette.chrome.isNight)`.
- **Hiện/ẩn thanh:** dùng `AnimatedVisibility` (fade 150ms + slide), hai thanh phủ lên trên pager.
  - Nền panel 94%, viền 1dp `panelBorder` ở cạnh giáp nội dung, không bóng.
  - Icon Lucide 20dp màu text.
  - Khi đang hiện thanh, chạm vào vùng giữa sẽ ẩn thanh.
- **Slider:** `Slider` chạy từ 0 đến `chapterCount - 1`, có bước nguyên. Track tự vẽ là một nét mực mảnh 2dp (phần đã qua màu text, phần còn lại màu border); thumb là `Seal("", size = 16.dp)`. Trong lúc kéo, hiện nhãn tên chương. Thả tay (`onValueChangeFinished`) → `jumpToChapter`.
- **Đổi nền:** nút nền xoay vòng PAPER → TEA → INK_NIGHT, icon `ic_lucide_sun`/`ic_lucide_moon`.
- **`TocSheet`:** `ModalBottomSheet` (nền panel, bo 12dp phía trên, overlay 40%) có header `InkPageHeader("Mục lục", "錄")`, bên dưới là một `LazyColumn`. Khi mở, cuộn sẵn tới `currentChapter - 3`. Chương hiện tại được tô vết mực loang (gradient ngang `inkWash` 14% → 5% → trong suốt) kèm vạch `seal` 3dp bên trái, chữ đậm 600. Chọn một chương → `onSelect`, rồi đóng sheet.
- **`SettingsSheet`** (header `InkPageHeader("Chữ & nền", "靜")`):
  - 3 chip pill tự dựng để chọn font, mỗi chip hiện tên font bằng chính font đó. Chip đang chọn có nền text và chữ paper; chip chưa chọn có viền border;
  - 3 hàng `−  giá trị  +` cho cỡ chữ, giãn dòng, lề, dùng đúng bước và khoảng trong Global Constraints;
  - 3 ô màu để chọn nền (Giấy/Trà/Đêm Mực). Mỗi ô là một mẩu giấy đúng màu, có chữ "Aa" theo màu chữ của nền đó; ô đang chọn có viền seal 2dp.
- **Giữ vị trí khi đổi cài đặt:** mọi thay đổi đi qua `updateSettings`. ViewModel chia trang lại và mở lại trang chứa `charOffset` hiện tại (đã nói ở Task 10).

- [ ] **Step 1: Implement**, kèm preview: `ReaderTopBar` và `ReaderBottomBar` cho 3 nền; `TocSheet` với 30 chương, chương hiện tại là 12; `SettingsSheet` với giá trị mặc định và giá trị ở biên (nút bị tắt khi chạm min/max).
- [ ] **Step 2: Verify trên máy:**
  - mở mục lục → đang ở đúng chương; chọn chương 500 → hiện đúng chương;
  - tăng cỡ chữ khi đang ở giữa chương → vẫn đúng đoạn đang đọc;
  - đổi sang Trà/Đêm Mực → màu trang và màu thanh điều khiển đổi ngay;
  - kéo slider tới chương 2000 → mở được, có loading ngắn.
- [ ] **Step 3: Commit.** `feat: reader controls, table of contents and text settings`

---

### Task 12: Kiểm tra cuối với sách thật

**Files:** không thêm file. Chỉ sửa những gì checklist dưới đây phát hiện ra.

- [ ] **Step 1: Chạy toàn bộ test.** `./gradlew :app:testDebugUnitTest`, và `connectedDebugAndroidTest` nếu có máy. Mong đợi: tất cả PASS.
- [ ] **Step 2: Chạy checklist "Thất bại nếu" của spec trên máy thật với file sample:**
  - (a) Lật nhanh liên tục 30 trang qua 2 ranh giới chương: không giật, không trang trắng.
  - (b) Đổi cỡ chữ 3 lần ở các chương khác nhau: không mất chỗ đọc.
  - (c) Thời gian từ lúc chạm vào sách tới khi trang đầu hiện ra dưới khoảng 500ms. Đo bằng log `System.nanoTime` tạm thời, đo xong thì xoá log.
  - (d) Chương `toc.xhtml` (~150KB) chia trang được và lật được.
  - (e) Nhập file đã có → báo trùng.
  - (f) Chạy checklist cuối của skill `ink-wash-ui` ở Ngày, Đêm và cả 3 nền đọc:
    - không còn chỗ trắng tinh;
    - mọi chữ dùng serif;
    - chu sa chỉ có ở triện, nét bút, vạch active, FAB và nút xoá;
    - không có bóng đổ.
- [ ] **Step 3: Commit** nếu có sửa. Message `fix: <vấn đề>` theo từng mục.
