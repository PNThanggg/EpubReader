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

## Đóng gói bản phát hành (trên máy Mac)

```sh
# cài một lần
rustup target add aarch64-apple-darwin x86_64-apple-darwin x86_64-pc-windows-gnu
brew install mingw-w64

./scripts/release.sh        # hoặc: release.sh mac | release.sh win
```

Kết quả nằm trong `dist/`:

- `EPUB-Reader-<version>-macos.dmg`: file `.app` universal (chạy trên cả Apple Silicon và Intel). Mở DMG rồi kéo app vào Applications.
  App chỉ được ký ad-hoc chứ chưa ký bằng Developer ID, nên lần đầu mở trên máy khác phải **chuột phải → Open**
  (hoặc vào System Settings → Privacy & Security → Open Anyway).
- `EPUB-Reader-<version>-windows-x64.exe`: một file exe chạy luôn, không cần cài đặt, đã có icon. Vì exe chưa được ký,
  Windows SmartScreen có thể cảnh báo: bấm "More info → Run anyway".
- `EPUB-Reader-<version>-windows-x64.zip`: exe kèm `Fonts-OFL.txt`. Khi gửi app cho người khác, hãy gửi file này
  (giấy phép OFL yêu cầu văn bản giấy phép phải đi kèm font; bản DMG đã có sẵn file này).

Phiên bản lấy từ `version` trong `app/Cargo.toml`. Icon được sinh bằng `scripts/make_icons.py` (cần Pillow).

## Test

```sh
cargo test --workspace
```

Một số test đọc cuốn sách mẫu ở `../samples/` (không có trong git). Nếu thiếu file này, các test đó tự bỏ qua.

Bản debug có vài hook để tự chụp màn hình khi kiểm tra giao diện (xem `app/src/debug_shot.rs`),
ví dụ `EPUB_READER_OPEN_FIRST=1 EPUB_READER_SHOT=/tmp/x.png cargo run -p app`. Bản release không có các hook này.

## Font

Noto Serif, Literata và một bản rút gọn của Noto Serif CJK (chỉ gồm các chữ Hán trang trí) được nhúng
sẵn trong app. Cả ba đều dùng giấy phép SIL Open Font License 1.1, toàn văn ở `app/assets/fonts/OFL.txt`.
