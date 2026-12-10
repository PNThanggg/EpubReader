# EPUB Reader — Thiết kế

Ngày: 2026-12-10 · Trạng thái: chờ duyệt (đã qua builder check)

## 1. Mục đích và lý do

App Android đọc EPUB **dùng cá nhân** (một người dùng, không phát hành Store, không ads/onboarding).
Nội dung chính là **truyện dài nhiều chương** (chủ yếu là chữ: đoạn văn, tiêu đề chương, nghiêng/đậm, thỉnh thoảng ảnh).
Ưu tiên số 1: **lật trang mượt**, kể cả khi chuyển chương.

## 2. Mục tiêu / Không làm / Thất bại nếu

**Mục tiêu (v1)**
- Thêm sách: nút "Thêm sách" mở trình chọn file hệ thống, chọn một hoặc nhiều `.epub` (thường nằm ở Download).
- Tủ sách: lưới bìa + tên + % đã đọc, sắp xếp theo lần đọc gần nhất; xoá sách (nhấn giữ).
- Màn đọc phân trang, lật bằng vuốt ngang hoặc chạm vùng 1/3 trái/phải; hiệu ứng trượt ngang; tự nối sang chương kế/trước không có màn chờ.
- Chạm vùng giữa: hiện/ẩn thanh trên (quay lại, tên chương) và thanh dưới (Mục lục, Aa, theme, thanh kéo theo chương).
- Mục lục: danh sách chương, chương hiện tại được đánh dấu và cuộn tới; chạm để nhảy.
- Tuỳ chỉnh: font (vài font đóng gói, hỗ trợ tiếng Việt), cỡ chữ, giãn dòng, lề; nền **Giấy / Trà / Đêm Mực** (xem §5.8). Áp dụng chung cho mọi sách.
- Tự nhớ vị trí đọc mỗi sách; mở lại đúng đoạn kể cả sau khi đổi cỡ chữ.
- Đọc toàn màn hình (ẩn system bars), giữ màn hình sáng khi đọc.
- Dòng trạng thái nhỏ trong trang: tên chương, trang x/y trong chương, % toàn sách.

**Không làm (v1)** — có thể thêm sau, kiến trúc không chặn:
highlight, ghi chú, nhiều bookmark, tìm kiếm trong sách, đồng bộ nhiều máy, hiệu ứng lật cong (page curl), TTS, quét thư mục tự động, mở file từ app khác (intent VIEW), EPUB có DRM, fixed-layout EPUB.

**Thất bại nếu** (dù chạy được):
- Lật trang giật hoặc thấy trang trắng/spinner khi sang chương mới.
- Đổi cỡ chữ làm mất chỗ đang đọc.
- Mở sách vài trăm chương bị đơ lâu (chấp nhận được: vài trăm ms cho chương đầu tiên).

## 3. Ràng buộc

- Project có sẵn: Android, Kotlin, Jetpack Compose, Material 3, minSdk 26, package `com.dev.epubr_eader`.
- Cấu trúc code theo `~/.claude/CLAUDE.md`: `ui/screen/<feature>/` gồm `XxxScreen.kt` + `XxxViewModel.kt`, `enums/`, `compose/`; mọi composable con có `@Preview`; screen tách `XxxScreen` (lấy VM) + `XxxContent` (stateless) để preview; fake data dùng chung ở `ui/component/PreviewData.kt`; quy tắc format `modifier =` / named args.
- Chữ tiếng Việt phải hiển thị đúng dấu.
- Giao diện theo hệ thiết kế **thủy mặc tiên hiệp** của người dùng (skill `ink-wash-ui`), **không dùng look Material 3** (§5.8).

## 4. Các hướng đã cân nhắc

| Hướng | Mô tả | Đánh đổi |
|---|---|---|
| A. WebView + CSS columns | Mỗi chương nạp vào WebView, CSS chia cột thành trang | Hiển thị đúng 100% CSS; nhưng chuyển chương phải reload → giật/nháy, xung đột cử chỉ, khó mượt |
| B. Readium Kotlin Toolkit | Engine EPUB hoàn chỉnh (Fragment navigator) | Nhanh có app ổn định; nhưng vẫn WebView, nhúng Fragment vào Compose, hiệu ứng lật khó tuỳ biến, nặng |
| **C. Tự parse + vẽ bằng Compose** ✅ | Giải nén EPUB → mô hình khối nội dung → chia trang bằng `TextMeasurer` → `HorizontalPager` | Mượt nhất, toàn quyền về chữ và hiệu ứng; bỏ phần lớn CSS (bảng, layout phức tạp) — gần như không ảnh hưởng truyện chữ |

**Người dùng chọn C.**

## 5. Thiết kế (phần đã quyết)

### 5.1 Nhập sách
- `ActivityResultContracts.OpenMultipleDocuments` với MIME `application/epub+zip` (kèm `application/octet-stream` vì nhiều file tải về bị gán MIME sai).
- **Copy file vào bộ nhớ trong của app** (`filesDir/books/<id>.epub`) thay vì giữ URI — không phụ thuộc quyền URI, người dùng xoá file trong Download vẫn đọc được. *(Quyết định của mình.)*
- Khi nhập: parse metadata (tên, tác giả, bìa, danh sách chương), lưu bìa thành file ảnh nhỏ; trùng sách (cùng hash nội dung) thì bỏ qua và báo.
- File lỗi/không phải EPUB: báo Snackbar, không thêm vào tủ.

### 5.2 Đọc EPUB (parser)
- `java.util.zip.ZipFile` đọc trực tiếp entry, không giải nén ra đĩa.
- `META-INF/container.xml` → đường dẫn OPF → metadata, manifest, **spine** (thứ tự chương), bìa.
- Mục lục: ưu tiên `nav.xhtml` (EPUB3), không có thì `toc.ncx` (EPUB2), không có nữa thì dùng spine với tên "Chương N".
- XHTML chương parse bằng **Jsoup** (chịu được HTML lỗi, thường gặp ở truyện convert).
- **"Chương" = một mục trong mục lục, không phải một file trong spine** *(quyết định của mình)*. Truyện convert hay gặp hai kiểu: cả cuốn dồn vào một vài file XHTML lớn với mục lục trỏ tới `#anchor`, hoặc một chương bị tách ra nhiều file. Vì vậy parser sẽ:
  - nối các file spine liên tiếp thành một luồng nội dung,
  - cắt luồng đó tại các điểm mục lục trỏ tới (file + anchor),
  - nếu không có mục lục, dùng mỗi file spine là một chương. File quá lớn mà không có mục lục thì cắt theo tiêu đề `h1`–`h3`.
  - Mọi phần khác (thanh kéo, x/y trong chương, vị trí đọc, đánh dấu mục lục) đều dùng chỉ số chương theo định nghĩa này.
- Chuyển thành mô hình khối:
  - `Heading(level, AnnotatedString)`, `Paragraph(AnnotatedString)`, `Image(entryPath)`, `Separator` (hr).
  - Inline giữ: đậm, nghiêng, gạch chân, sup/sub cơ bản. Bỏ CSS còn lại; dùng style của app.
  - Bỏ khoảng trắng thừa, đoạn rỗng.

### 5.3 Chia trang
- Đơn vị chia: **một chương**. Input: khối của chương + kích thước vùng đọc + cài đặt chữ. Output: danh sách trang, mỗi trang là danh sách mảnh (khối hoặc một phần đoạn văn theo dải dòng), kèm offset ký tự đầu trang.
- Dùng `TextMeasurer` đo từng đoạn; đoạn tràn trang thì cắt theo dòng (`getLineEnd`). Ảnh scale vừa chiều rộng, ảnh cao hơn trang thì thu nhỏ vừa trang.
- Chạy trên `Dispatchers.Default`. Chỉ chia **chương hiện tại + chương kế + chương trước**; chương khác chia khi cần. Cache trong bộ nhớ theo khoá (chương, cài đặt, kích thước); đổi cài đặt → xoá cache, chia lại.

### 5.4 Màn đọc
- Một `HorizontalPager` "liền mạch" trải qua nhiều chương: số trang tổng của pager được tính từ các chương đã chia trong cửa sổ hiện tại; khi người dùng đến gần mép cửa sổ thì nạp thêm chương kế và **giữ nguyên trang đang hiển thị** (điều chỉnh index, không nhảy). Chi tiết cơ chế để người code chọn (xem §6).
- `beyondViewportPageCount = 1` để trang kế luôn sẵn.
- Chạm 1/3 trái/phải → `animateScrollToPage` ±1; chạm giữa → bật/tắt thanh điều khiển.
- Thanh dưới: nút Mục lục (bottom sheet), Aa (bottom sheet cài đặt), nút đổi theme nhanh, slider theo chỉ số chương.
- Chương đang chia lần đầu (chỉ xảy ra khi nhảy xa qua mục lục/slider): hiện trang loading ngắn, chấp nhận được.

### 5.5 Vị trí đọc
- Lưu `(bookId, chapterIndex, charOffset)`; `charOffset` = offset ký tự đầu trang hiện tại trong chuỗi nội dung chương. Khi mở/chia lại → tìm trang chứa offset đó.
- Lưu khi đổi trang (debounce ~500ms) và khi rời màn.
- % sách tính **theo kích thước file chương (byte, chưa nén), lấy ngay từ danh mục ZIP** *(quyết định của mình)*: % = (tổng byte các chương trước + byte chương hiện tại × charOffset / độ dài chữ của chương) / tổng byte. Không phải parse đủ 2.000 chương lúc nhập sách mà vẫn đủ chính xác cho thanh tiến độ.

### 5.6 Lưu trữ & kiến trúc
- **Room**: bảng `books` (id, title, author, filePath, coverPath, chapterCount, chapter lengths/TOC dạng JSON, addedAt, lastOpenedAt, progress fields).
- **DataStore Preferences**: cài đặt đọc (font, cỡ, giãn dòng, lề, theme).
- **Hilt** cho DI (khớp quy ước `hiltViewModel()` trong CLAUDE.md), **Navigation Compose** với 2 route: `library`, `reader/{bookId}`.
- Gói: `data/epub` (parser, model khối), `data/db`, `data/settings`, `domain/pagination`, `ui/screen/library`, `ui/screen/reader`, `ui/component/PreviewData.kt`.

### 5.7 Hướng màn hình & build
- **Khoá màn đọc ở chiều dọc** trong v1 *(quyết định của mình: app chỉ dùng trên điện thoại cá nhân)*. Cache vẫn lưu theo kích thước, nên sau này bỏ khoá xoay sẽ không phải sửa kiến trúc.
- Toolchain do người dùng chốt: **AGP 9.2.0, Gradle 9.5.1** (Kotlin 2.4.20 giữ nguyên). `gradle.properties` có thêm `android.r8.gradual.support=true` để khối `optimization {}` của template chạy được trên AGP 9.2. Nếu Hilt/KSP/Room cần chỉnh version cho khớp thì chỉnh version thư viện, không đổi AGP/Gradle.

### 5.8 Giao diện — thủy mặc tiên hiệp (người dùng chọn, thay cho Material 3)
Nguồn: skill `ink-wash-ui` (`~/.claude/skills/ink-wash-ui/`). Token lấy từ `references/tokens.md`; các thành phần được port từ template Flutter (`assets/flutter/*`), **giữ nguyên các con số** (path nét bút, toạ độ trận pháp 600×600, alpha của thớ giấy).

**Tinh thần:** mực trên giấy. Chu sa chỉ xuất hiện ở chỗ "đóng dấu". Trang trí luôn lùi ra sau (mờ ≤ 8–18%, xoay vài phút một vòng, không bắt chạm, không được TalkBack đọc). **Vùng chữ đang đọc không có trang trí**, chỉ có nền giấy với thớ mịn.

**Nền móng:**
- Token Ngày/Đêm đúng hex trong `tokens.md`: paper `#F1EBDF`/`#181614`, panel `#FBF8F2`/`#22201C`, text `#1F1D1A`/`#E9E2D3`, dimmed `#6B655C`/`#A39B8B`, seal = chu sa `#A8382A`, positive = ngọc bích…
- Các token được cấp qua `CompositionLocal` riêng (`InkTheme`). Vẫn bọc `MaterialTheme` bằng một colorScheme dựng tay từ token, chỉ để các phần ruột Material còn dùng (bottom sheet, slider, snackbar) lấy đúng màu. Không dùng màu mặc định hay `dynamicColor`.
- Bo góc 4dp (card, nút, dialog); 2dp cho dòng danh sách; bottom sheet bo 12dp phía trên; FAB 10dp. Không có elevation, shadow hay surface tint.
- Font UI là **Noto Serif** (400/500/600/700), đóng gói sẵn. Chữ Hán trang trí dùng `FontFamily.Serif` (máy tự fallback sang Noto Serif CJK).
- Icon nét mảnh (Lucide, giấy phép ISC), cỡ 18–20dp, dạng vector drawable. Không dùng `material-icons` (nét đặc).
- Giao diện ngoài màn đọc (tủ sách) theo chế độ sáng/tối của hệ thống ("Thuận thiên"). Thanh điều khiển và sheet của màn đọc theo nền đọc: Giấy/Trà dùng token Ngày, Đêm Mực dùng token Đêm.
- Tôn trọng tắt animation của hệ thống: dừng trận pháp khi animator scale = 0.

**Thành phần chữ ký:**
- `PaperBackground`: nền paper phủ thớ giấy (ô nhiễu 240px sinh một lần rồi lặp; màu `#735F47` @ 9% ở Ngày, `#E9E2D3` @ 4% ở Đêm).
- `InkPageHeader(title, glyph)`: tiêu đề 24/700 serif. Phía sau, lệch lên-trái, là một chữ Hán cỡ ~64 mờ 8%. Ngay dưới tiêu đề là nét bút chu sa 120×10, opacity 0.85.
- `Seal`: ô chu sa bo ~6%, viền trong màu giấy, chữ khắc âm, nghiêng −4°.
- `FormationArray`: trận pháp 3 lớp (vòng phù văn Thiên tự văn; bát quái; lõi bát giác + thái cực), xoay 240s / 180s ngược / 120s. Ngày là mực 8%; Đêm là chu sa 18% có glow.

**Tủ sách:**
- Header "Tủ sách" với glyph **書**; trận pháp mờ nằm sau lưới sách.
- Thẻ sách: bìa có viền kép "khung tranh" (đường viền thứ hai lệch vào 5px), tên sách viết bằng serif. % đã đọc in trong một **triện chu sa nhỏ nghiêng** ở góc bìa (sách chưa đọc thì không có triện).
- FAB "Thêm sách" màu chu sa, bo 10dp.
- Trạng thái rỗng: trận pháp ở giữa kèm một dòng hướng dẫn.
- Dialog xoá: nền panel, bo 4dp, overlay 40%; nút xoá dùng màu negative.

**Màn đọc — 3 nền:**

| Nền | Màu nền | Màu chữ | Chữ phụ (dòng trạng thái) | Thớ giấy |
|---|---|---|---|---|
| **Giấy** | `#F1EBDF` | `#1F1D1A` | `#6B655C` | có (9%) |
| **Trà** | `#E6D9BF` *(đề xuất, chỉnh bằng mắt)* | `#3A3631` | `#6F695E` | có (9%) |
| **Đêm Mực** | `#181614` | `#E9E2D3` | `#A39B8B` | có (4%) |

- Thanh trên/dưới: nền panel 94%, viền mảnh `panel-border`, không bóng, icon Lucide.
- Mục lục: chương đang đọc được tô vết mực loang (gradient 14% → 5% → trong suốt) kèm vạch chu sa 3dp bên trái, giống nav active của hệ thiết kế.
- Slider chương: track là một nét mực mảnh, thumb là một triện chu sa nhỏ.
- Sheet cài đặt: chip chọn font và nền dạng pill, nút −/+ có viền mực. Ô chọn nền hiển thị đúng màu giấy của nền đó.
- Trang đang chia (loading): một trận pháp nhỏ xoay, thay cho spinner.

**Font đọc** (khác với font UI): **Noto Serif** (mặc định, đồng bộ với UI), **Literata**, và **Mặc định hệ thống**. Không dùng font sans cho nội dung, vì phá phong cách. Bỏ Be Vietnam Pro.

**Giọng văn:** mặc định dùng nhãn thường ("Tủ sách", "Mục lục"). Sau khi dựng xong UI sẽ hỏi người dùng có muốn chuyển sang giọng tu tiên không (vd "Tàng Thư Các"); chỉ áp dụng khi được đồng ý.

**Logo/icon app:** tạm dùng `Seal` chữ 書. Vẽ triện thật để sau.

## 6. Để lại cho người code
- Cơ chế cụ thể của pager liền mạch nhiều chương (cửa sổ trượt có bù index, hay map trang toàn cục ↔ (chương, trang) với số trang ước lượng).
- Cấu trúc bảng Room chi tiết, thư viện ảnh (Coil hay decode tay) cho bìa.
- Giá trị mặc định cụ thể của cỡ chữ/giãn dòng/lề và khoảng cho phép.
- Kiểm thử: unit test cho parser (OPF/NCX/nav, XHTML → khối, cắt chương theo anchor) và bộ chia trang (đoạn bị cắt, offset ↔ trang). Dùng file EPUB thật do người dùng cung cấp (xem §7) cùng vài file nhỏ tự tạo cho các trường hợp biên.

## 7. Dữ liệu thử
File thật trong `samples/` (không chép vào `test/resources` vì nặng 6,7 MB; test đọc trực tiếp từ đường dẫn này): `Trận Vấn Trường Sinh - Quan Hư.epub`. Đây là bản xuất từ calibre, có những đặc điểm sau:
- EPUB **2.0**, chỉ có `toc.ncx` (không có `nav.xhtml`), có bìa `cover.jpg` (`<meta name="cover">`).
- **2.073 mục spine, 2.072 mục NCX**: mỗi chương là một file (`Text/C1.xhtml` … `C2070.xhtml`), mục lục **không dùng `#anchor`**. Như vậy trường hợp phổ biến là "một file = một chương". Logic cắt theo anchor (§5.2) vẫn giữ lại, nhưng chỉ test bằng file nhỏ tự tạo.
- Mỗi chương khoảng 13 KB, markup rất đơn giản: `<h1>` + khoảng 80 `<p>` + `<br/>`.
- Spine có trang `Text/toc.xhtml` (~150 KB, là danh sách link tới các chương) và `introduction.xhtml`. Cả hai được coi là chương bình thường. Link bên trong **không bấm được** ở v1.
- Đây là mốc hiệu năng: nhập sách và mở lần đầu phải nhanh dù có 2.000+ chương. Vì vậy không parse toàn bộ chương lúc nhập (xem §5.5).
