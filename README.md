# EPUB Reader

A personal EPUB reader built for long, multi-chapter novels, styled after Chinese ink-wash painting.
There are two native apps with the same features:

| App | Folder | Stack |
|---|---|---|
| Android | [`mobile/`](mobile) | Kotlin, Jetpack Compose, Hilt, Room, DataStore |
| Desktop (macOS / Windows) | [`desktop/`](desktop) | Rust, egui / eframe |

Neither app uses a WebView. Each one parses the EPUB, turns chapters into simple content blocks
(paragraphs, headings, bold/italic text, images), and paginates them with its own text layout.
This keeps page turns smooth, even when moving into the next chapter.

## Features

- **Library**: a grid of covers showing title and reading progress, sorted by last read.
  Imported books are copied into the app's own storage, so deleting the original file is safe.
  Duplicate books (same content hash) are skipped.
- **Paginated reading**: the next and previous chapters join on with no loading screen.
- **Table of contents**: from EPUB 3 `nav.xhtml` or EPUB 2 `toc.ncx`, falling back to the spine.
- **Reading settings**: font, font size, line spacing and margins, shared across all books.
  There are three backgrounds: *Paper*, *Tea* and *Ink Night*.
- **Saved position**: each book reopens at the paragraph you were reading,
  even after the font size changes.
- **Status line**: shows the chapter title, the page within the chapter and the percentage through the book.
- **Bundled fonts** with full Vietnamese support: Noto Serif, Literata,
  and a CJK subset used for decorative glyphs.

Out of scope for now: highlights, notes, bookmarks, search, sync, text-to-speech,
DRM-protected EPUBs and fixed-layout EPUBs.

## Repository layout

```
.
├── mobile/            Android app (Gradle project)
│   └── app/src/main/java/com/dev/epubr_eader/
│       ├── data/      EPUB parser, Room library, settings (DataStore)
│       ├── domain/    pagination and reading-progress logic
│       └── ui/        Compose screens (library, reader) and ink-wash components
├── desktop/           Rust workspace
│   ├── epub-core/     EPUB parsing, library storage, layout and pagination
│   ├── app/           egui application
│   └── scripts/       release packaging and icon generation
└── docs/              design specs and implementation plans
```

## Android app

**Requirements:** Android Studio (or JDK 17+ with the Android SDK). The app targets
Android 8.0 (API 26) and above.

```sh
cd mobile
./gradlew installDebug          # build and install on a connected device
./gradlew testDebugUnitTest     # run unit tests
```

### Usage

- Tap **Add book** to pick one or more `.epub` files. Long-press a cover to delete a book.
- Swipe, or tap the left or right third of the page, to turn pages.
  Tap the middle of the page to show the top and bottom bars (TOC, text settings, theme, chapter slider).
- While reading, the app runs full screen and keeps the screen awake.

### Release build

Release signing reads `mobile/keystore.properties`. Both that file and the keystore are git-ignored,
so you need to create them yourself:

```properties
storeFile=keystore/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

`storeFile` is relative to `mobile/`. Then run:

```sh
./gradlew assembleRelease       # APK in app/build/outputs/apk/release/
```

If `keystore.properties` is missing, the release build is produced unsigned.

## Desktop app

**Requirements:** a stable Rust toolchain via [rustup](https://rustup.rs).
On Windows you also need the *Desktop development with C++* workload from Visual Studio Build Tools.

```sh
cd desktop
cargo run --release -p app      # binary: target/release/epub-reader(.exe)
cargo test --workspace
```

### Usage

- Click **Add book**, or drag and drop `.epub` files onto the window. Right-click a cover to delete a book.
- **Turn pages** with ← / →, PageUp / PageDown, Space / Shift+Space, the mouse wheel or a trackpad swipe,
  or by clicking the left or right third of the page.
- Click the middle of the page, or move the pointer to the top or bottom edge, to show the controls.
  Press Esc to close a panel or go back to the library.

### Data location

| OS | Folder |
|---|---|
| macOS | `~/Library/Application Support/dev.epubreader.EpubReader/` |
| Windows | `%APPDATA%\epubreader\EpubReader\data\` |

This folder holds `books/`, `covers/`, `library.json` (books and progress) and `settings.json`.
If `library.json` is corrupted, the app keeps a `library.json.bak` backup and loads every record it can still read.

### Packaging (on macOS)

```sh
# one-time setup
rustup target add aarch64-apple-darwin x86_64-apple-darwin x86_64-pc-windows-gnu
brew install mingw-w64

./scripts/release.sh            # or: release.sh mac | release.sh win
```

The results are written to `desktop/dist/`:

- `EPUB-Reader-<version>-macos.dmg`: a universal `.app` for Apple Silicon and Intel.
  It is only ad-hoc signed, so on another Mac the first launch needs **right-click → Open**.
- `EPUB-Reader-<version>-windows-x64.exe`: a portable, unsigned executable.
  SmartScreen may warn about it; choose **More info → Run anyway**.
- `EPUB-Reader-<version>-windows-x64.zip`: the executable plus the font licence.
  Share this file rather than the bare `.exe`.

The version comes from `desktop/app/Cargo.toml`. Icons are generated by `scripts/make_icons.py`, which needs Pillow.

## Tests and sample books

Both apps have unit tests that read one real book, `samples/Trận Vấn Trường Sinh - Quan Hư.epub`, and check its
title and chapter count. The `samples/` folder is git-ignored, so on a fresh clone these tests skip themselves
and the rest of the suite still runs.

## Fonts and licences

The bundled fonts (Noto Serif, Literata, Noto Serif CJK subset) are distributed under the
SIL Open Font License 1.1. The full text is in
[`desktop/app/assets/fonts/OFL.txt`](desktop/app/assets/fonts/OFL.txt).
