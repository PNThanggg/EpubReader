# EPUB Reader — Desktop (macOS / Windows)

App đọc EPUB cá nhân viết bằng Rust + egui, cùng chức năng với bản Android ở `../mobile`:
tủ sách, đọc phân trang tự nối chương, mục lục, chỉnh font/cỡ chữ/giãn dòng/lề, 3 nền
Giấy / Trà / Đêm Mực, nhớ vị trí đọc từng sách.

## Chạy

```sh
cd desktop
cargo run --release -p app
```

File chạy nằm ở `target/release/epub-reader` (Windows: `epub-reader.exe`).

## Dùng

- **Thêm sách:** bấm "Thêm sách" hoặc kéo thả file `.epub` vào cửa sổ. Sách được chép vào thư mục dữ liệu
  của app, nên xoá file gốc vẫn đọc được. Chuột phải vào bìa để xoá sách.
- **Lật trang:** ← / →, PageUp / PageDown, Space / Shift+Space, cuộn chuột, hoặc bấm 1/3 trái/phải trang.
- **Thanh điều khiển:** bấm giữa trang hoặc đưa chuột lên mép trên/dưới. Esc để đóng panel hoặc về tủ sách.

## Dữ liệu

| Hệ điều hành | Thư mục |
|---|---|
| macOS | `~/Library/Application Support/dev.epubreader.EpubReader/` |
| Windows | `%APPDATA%\epubreader\EpubReader\data\` |

Trong đó có `books/` (file EPUB), `covers/`, `library.json` (sách và tiến độ) và `settings.json`.
Nếu `library.json` bị hỏng, app sẽ đổi tên nó thành `library.json.bak` rồi bắt đầu với tủ sách trống.

## Build trên Windows

1. Cài Rust bằng [rustup](https://rustup.rs) (toolchain `stable-x86_64-pc-windows-msvc`).
2. Cài "Desktop development with C++" trong Visual Studio Build Tools (để có linker MSVC).
3. Chạy `cargo build --release -p app` trong thư mục `desktop`.

## Test

```sh
cargo test --workspace
```

Một số test đọc cuốn sách mẫu ở `../samples/` (không có trong git). Nếu thiếu file này, các test đó tự bỏ qua.

Bản debug có vài hook để tự chụp màn hình khi kiểm tra giao diện (xem `app/src/debug_shot.rs`),
ví dụ `EPUB_READER_OPEN_FIRST=1 EPUB_READER_SHOT=/tmp/x.png cargo run -p app`. Bản release không có các hook này.

## Font

Noto Serif, Literata và một bản rút gọn của Noto Serif CJK (chỉ gồm các chữ Hán trang trí) được nhúng
sẵn trong app. Cả ba đều dùng giấy phép SIL Open Font License 1.1.
