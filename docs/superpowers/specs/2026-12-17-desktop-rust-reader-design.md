# EPUB Reader Desktop (Rust) — Thiết kế ngắn

Ngày: 2026-12-17 · Trạng thái: người dùng đã duyệt (chọn hướng A)

## 1. Mục đích
Đọc tiếp các bộ truyện dài (giống bản Android) trên máy tính **macOS và Windows**, màn hình lớn. Dùng cá nhân, không phát hành.
Đồng thời sắp lại repo: app Android vào `mobile/`, app desktop vào `desktop/`.

## 2. Mục tiêu / Không làm / Thất bại nếu
**Mục tiêu**
- Repo: `git mv` toàn bộ project Android vào `mobile/` (giữ lịch sử); `keystore/` + `keystore.properties` đi theo; `samples/` và `docs/` ở gốc, dùng chung; test Android trỏ `../../samples/`.
- Desktop có cùng chức năng v1 như bản Android (spec 2026-12-10 §2): tủ sách (lưới bìa + triện %, sắp theo lần đọc gần nhất, xoá), thêm sách (chọn file hoặc kéo thả `.epub`, copy vào thư mục dữ liệu app, trùng hash thì bỏ qua), màn đọc phân trang tự nối chương, mục lục, cài đặt font/cỡ/giãn dòng/lề/nền (Giấy/Trà/Đêm Mực), nhớ vị trí đọc theo `(chapter, charOffset)`, dòng trạng thái (tên chương, trang x/y, % sách).
- Lật trang: ←/→, PageUp/PageDown, Space, cuộn chuột, bấm nửa trái/phải vùng đọc. Esc về tủ sách.
- Đổi kích thước cửa sổ / cài đặt chữ → chia lại trang, giữ đúng đoạn đang đọc.

**Không làm:** đồng bộ tiến độ với điện thoại, highlight/ghi chú/tìm kiếm, DRM, fixed-layout, Linux (không chặn nhưng không kiểm), cài đặt/ký/notarize gói.

**Thất bại nếu:** lật trang giật hoặc thấy trang trống khi sang chương; đổi cỡ chữ/cửa sổ làm mất chỗ đọc; mở sách 2.000+ chương (file mẫu) bị đơ lâu.

## 3. Các hướng đã cân nhắc
| Hướng | Đánh đổi |
|---|---|
| **A. egui/eframe, Rust thuần** ✅ | Cùng kiến trúc bản Android (parse → khối → tự chia trang → tự vẽ); mượt, một binary; trang trí thủy mặc phải vẽ tay bằng painter |
| B. Tauri + HTML/CSS columns | UI thủy mặc nhanh nhờ template CSS; nửa app là JS và là hướng WebView mà bản Android đã loại vì giật khi chuyển chương |
| C. iced / Slint | Khai báo gọn hơn; vẽ tuỳ biến và đo chữ để chia trang khó hơn |

**Người dùng chọn A.**

## 4. Thiết kế
- Cargo workspace `desktop/` gồm 2 crate:
  - `epub-core` (không phụ thuộc GUI): đọc ZIP, `container.xml` → OPF (metadata, manifest, spine, bìa), mục lục nav.xhtml → toc.ncx → spine; định nghĩa "chương = mục mục lục" và cắt theo file + anchor như spec Android §5.2; XHTML → khối `Heading/Paragraph/Image/Separator` với inline đậm/nghiêng/gạch chân/sup/sub; % sách theo byte chưa nén trong danh mục ZIP (spec Android §5.5). Bộ chia trang nhận một trait đo chữ để test được không cần GUI.
  - `app` (eframe/egui): đo chữ bằng galley của egui, cắt đoạn theo dòng; chia trước chương hiện tại ± 1 ở luồng nền, cache theo (chương, cài đặt, kích thước).
- Lưu trữ: thư mục dữ liệu theo hệ điều hành (crate `directories`): `books/<id>.epub`, `covers/<id>.png`, `library.json` (sách + tiến độ), `settings.json`.
- Giao diện thủy mặc: token màu Ngày/Đêm và 3 nền đọc lấy đúng giá trị spec Android §5.8; font Noto Serif + Literata đóng gói (`include_bytes!`), hiển thị đúng tiếng Việt; vẽ tay nền giấy có thớ, nét bút chu sa dưới tiêu đề, triện %, trận pháp mờ ở tủ sách rỗng/loading. Vùng chữ đang đọc không trang trí.

## 5. Để lại cho người code
Phiên bản crate cụ thể; cơ chế pager nhiều chương; mặc định cỡ chữ/giãn dòng/lề; chi tiết vẽ trang trí. Test: unit test parser + chia trang trên `samples/` và file EPUB nhỏ tự tạo.
