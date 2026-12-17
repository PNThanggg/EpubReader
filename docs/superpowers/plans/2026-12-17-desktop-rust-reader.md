# EPUB Reader Desktop (Rust) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move the Android app into `mobile/` and build a Rust/egui EPUB reader in `desktop/` for macOS + Windows with the same v1 features.

**Architecture:** Cargo workspace with `epub-core` (zip/OPF/TOC parsing, XHTML → blocks, pagination over an abstract measurer, progress %, library + settings persistence; no GUI deps) and `app` (eframe/egui: fonts, ink-wash theme, library screen, reader screen that measures text with egui galleys and feeds `epub-core`'s paginator). Every algorithm is a port of the Android code, which is the reference implementation: read the named Kotlin file before writing its Rust counterpart.

**Tech Stack:** Rust (stable, cargo 1.97), eframe/egui 0.38, zip 9, roxmltree 0.21 (container/OPF/NCX/nav), scraper 0.29 (chapter XHTML, tolerant like Jsoup), image 0.25, sha2 0.11, serde + serde_json, directories 6, rfd 0.18, thiserror; dev: tempfile.

**Spec:** `docs/superpowers/specs/2026-12-17-desktop-rust-reader-design.md` (and, for behaviour it references, `docs/superpowers/specs/2026-12-10-epub-reader-design.md`).

## Global Constraints

- Android code moves with `git mv` (history kept); after Task 1 Kotlin references below live under `mobile/app/src/main/java/com/dev/epubr_eader/` (abbreviated `K/`).
- `samples/` and `docs/` stay at repo root; tests read `samples/Trận Vấn Trường Sinh - Quan Hư.epub` (desktop: `../../samples/…` relative to the crate dir; skip the test with a message if the file is absent, it is git-ignored).
- All text offsets in `epub-core` are **char indices** (not bytes, not UTF-16), consistently across blocks, spans, pages and saved progress.
- A chapter = a TOC entry, split by file + anchor exactly as `K/data/epub/EpubParser.kt#buildChapters` and `BookStructure.rangeOf`.
- Reader settings: font ∈ {Noto Serif (default), Literata}; size 18 (14..=30); line height 1.5 (1.2..=2.0, step 0.1); margin 20 (8..=40, step 4); theme ∈ {Paper, Tea, InkNight}. Same clamping as `K/data/settings/ReaderSettings.kt`.
- Colours: port exact values from `K/ui/theme/InkColors.kt` (Day/Night palettes, Cinnabar `#A8382A`, SealPaper) and `K/ui/theme/ReaderColors.kt` (Paper `#F1EBDF/#1F1D1A/#6B655C`, Tea `#E6D9BF/#3A3631/#6F695E`, InkNight `#181614/#E9E2D3/#A39B8B`, grain alphas).
- Fonts: copy `mobile/app/src/main/res/font/*.ttf` to `desktop/app/assets/fonts/`, embed with `include_bytes!`. Vietnamese must render with correct diacritics. No sans font for book text.
- Data dir: `directories::ProjectDirs::from("dev", "epubreader", "EpubReader").data_dir()`; layout `books/<id>.epub`, `covers/<id>.png`, `library.json`, `settings.json`. JSON writes are atomic (write `*.tmp`, then rename).
- Desktop must not panic on a bad EPUB, a missing chapter file, or a corrupt JSON file.

## Review Focus

1. Corrupt / non-EPUB file dropped on the library → error toast, nothing added, no leftover file in `books/` (pinned in Task 6).
2. `library.json` or `settings.json` corrupt or from an older version → app starts with defaults instead of crashing (pinned in Task 6).
3. Window resized or font changed mid-chapter → same paragraph stays on screen, never drifts back (pinned in Task 5 `offset_for_settled_page` test + Task 8 manual check).
4. Turning past the last page of a chapter whose successor is empty or fails to load → lands on a placeholder page, no panic (pinned in Task 4 `missing_spine_file_yields_empty_chapter` + Task 8).
5. Hrefs with `%20`, `..`, a bare `%` or a leading `/` → resolve like Android (pinned in Task 2 path tests).

---

### Task 1: Move the Android project into `mobile/`

**Files:**
- Move: `app/ gradle/ build.gradle.kts settings.gradle.kts gradle.properties gradlew gradlew.bat .gitignore` → `mobile/` (tracked, via `git mv`); `keystore/`, `keystore.properties`, `local.properties` → `mobile/` (untracked, plain `mv`); delete root `.gradle/ build/ .kotlin/ .idea/` (generated).
- Create: root `.gitignore` containing `.DS_Store`, `samples/`, `.codegraph/`, `.superpowers/`, `desktop/target/`.
- Modify: `mobile/app/src/test/java/com/dev/epubr_eader/testutil/TestEpub.kt` → `File("../../samples/Trận Vấn Trường Sinh - Quan Hư.epub")`.

- [ ] **Step 1:** Commit the spec and this plan first: `git add -- docs/superpowers && git commit -m "docs: desktop reader spec and plan" -- docs/superpowers`.
- [ ] **Step 2:** Do the moves above; keep `samples/`, `docs/` at root.
- [ ] **Step 3:** Verify: `cd mobile && ./gradlew :app:testDebugUnitTest` → BUILD SUCCESSFUL, same test count as before (49), sample-based tests not skipped. `./gradlew :app:assembleRelease` → signed APK (keystore found via `rootProject`).
- [ ] **Step 4:** Commit: `git add -A mobile .gitignore && git commit -m "chore: move Android app into mobile/"` and check `git status` shows no keystore/secret files staged.

### Task 2: Workspace + `epub-core` model and path resolution

**Files:**
- Create: `desktop/Cargo.toml` (workspace, members `epub-core`, `app`; `resolver = "2"`), `desktop/epub-core/Cargo.toml`, `desktop/epub-core/src/{lib.rs,model.rs,paths.rs}`, `desktop/epub-core/tests/common/mod.rs`.

**Interfaces — Produces:**
```rust
// model.rs  (all derive Debug, Clone, PartialEq, serde Serialize/Deserialize)
pub struct SpineItem { pub path: String, pub size_bytes: u64 }
pub struct ChapterRef { pub title: String, pub start_spine: usize, pub start_anchor: Option<String> }
pub struct ChapterRange { pub start_spine: usize, pub start_anchor: Option<String>, pub end_spine: usize, pub end_anchor: Option<String> }
pub struct BookStructure { pub title: String, pub author: Option<String>, pub cover_path: Option<String>, pub spine: Vec<SpineItem>, pub chapters: Vec<ChapterRef> }
impl BookStructure { pub fn range_of(&self, chapter: usize) -> ChapterRange }
pub enum InlineStyle { Bold, Italic, Underline, Superscript, Subscript }
pub struct StyleSpan { pub start: usize, pub end: usize, pub style: InlineStyle }
pub struct StyledText { pub text: String, pub spans: Vec<StyleSpan> }
pub enum ContentBlock { Heading { level: u8, text: StyledText }, Paragraph(StyledText), Image(String), Separator }
// paths.rs
pub fn resolve(base_file_path: &str, href: &str) -> (String, Option<String>)
// tests/common/mod.rs
pub fn make_epub(dir: &Path, files: &[(&str, &str)]) -> PathBuf   // writes a zip with these entries
pub fn sample_epub() -> Option<PathBuf>                              // None if samples/ file missing
```

- [ ] **Step 1: Failing tests** (`tests/paths.rs`, `tests/model.rs`):
  - `resolve("OEBPS/content.opf", "Text/C1.xhtml") == ("OEBPS/Text/C1.xhtml", None)`
  - `resolve("OEBPS/Text/a.xhtml", "../Images/x%20y.jpg#k") == ("OEBPS/Images/x y.jpg", Some("k"))`
  - `resolve("OEBPS/a.xhtml", "100%.xhtml").0 == "OEBPS/100%.xhtml"` (bad escape keeps raw)
  - `resolve("OEBPS/a.xhtml", "/root.xhtml").0 == "root.xhtml"`; `resolve("a.xhtml", "b.xhtml#").1 == None`
  - `range_of` cases mirrored from `K/../test/.../ChapterContentLoaderTest.kt` / model: last chapter runs to last spine; next chapter without anchor → `end_spine = next.start_spine - 1, end_anchor None`; next with anchor → `end_spine = next.start_spine, end_anchor = next anchor`.
- [ ] **Step 2:** `cd desktop && cargo test -p epub-core` → FAIL (unresolved items).
- [ ] **Step 3:** Implement; percent-decode by hand (`%XX` → bytes → UTF-8, `+` stays `+`); on invalid escape or invalid UTF-8 keep raw. `app` crate is a stub `fn main() {}` for now.
- [ ] **Step 4:** `cargo test -p epub-core` → PASS.
- [ ] **Step 5:** Commit `desktop/` (`feat(desktop): workspace, epub-core model and href resolution`).

### Task 3: Book structure parser

**Files:** Create `desktop/epub-core/src/{archive.rs,parser.rs,error.rs}`; Test `tests/parser.rs`. Reference: `K/data/epub/EpubParser.kt`, `K/../test/.../EpubParserTest.kt`.

**Interfaces — Produces:**
```rust
#[derive(thiserror::Error, Debug)] pub enum EpubError { NotZip, MissingContainer, NoRootfile, MissingOpf(String), EmptySpine, Io(#[from] std::io::Error) }
pub struct EpubArchive { /* zip::ZipArchive<std::fs::File> */ }
impl EpubArchive {
  pub fn open(path: &Path) -> Result<Self, EpubError>
  pub fn read(&mut self, entry: &str) -> Option<Vec<u8>>
  pub fn has(&self, entry: &str) -> bool
  pub fn size_of(&self, entry: &str) -> Option<u64>   // uncompressed
}
pub fn parse_structure(archive: &mut EpubArchive, fallback_title: &str) -> Result<BookStructure, EpubError>
pub fn parse_book(path: &Path) -> Result<BookStructure, EpubError>  // fallback title = file stem
```

- [ ] **Step 1: Failing tests** — port each case in `EpubParserTest.kt` using `make_epub`: EPUB3 nav TOC wins over NCX; NCX used when no nav; no TOC → "Chương N" per spine item; TOC not starting at spine 0 → synthetic first chapter titled with the book title; same-file anchors create separate chapters; duplicate/backward TOC entries dropped; cover via `<meta name="cover">`, then `properties="cover-image"`, then id/path containing "cover"; `parse_book` on a text file → `Err(EpubError::NotZip)`; zip without container → `MissingContainer`; spine items pointing at missing entries skipped, all missing → `EmptySpine`. Sample test (skips if absent): 2073 spine items, chapter count matches Android test, title "Trận Vấn Trường Sinh", cover path ends `cover.jpg`, parse < 1 s in release (`#[ignore]` timing assertion optional).
- [ ] **Step 2:** `cargo test -p epub-core --test parser` → FAIL.
- [ ] **Step 3:** Implement with `roxmltree`; match elements by local name (ignore namespaces: `dc:title` → `title` in DC ns). Strip a UTF-8 BOM and leading whitespace before parsing; for documents roxmltree rejects (e.g. HTML entities like `&nbsp;` in nav.xhtml), fall back to `scraper::Html::parse_document` for nav. NCX: every `navPoint` in document order (nested included), label = `navLabel/text`.
- [ ] **Step 4:** PASS.
- [ ] **Step 5:** Commit (`feat(desktop): parse EPUB structure`).

### Task 4: Chapter loading (XHTML → blocks)

**Files:** Create `desktop/epub-core/src/{extract.rs,chapter.rs}`; Test `tests/chapter.rs`. Reference: `K/data/epub/XhtmlBlockExtractor.kt`, `K/data/epub/ChapterContentLoader.kt`, `ChapterContentLoaderTest.kt`.

**Interfaces — Produces:**
```rust
pub fn extract_blocks(html: &str, file_path: &str, image_exists: &dyn Fn(&str) -> bool,
                      start_anchor: Option<&str>, stop_anchor: Option<&str>) -> Vec<ContentBlock>
pub fn load_chapter(archive: &mut EpubArchive, structure: &BookStructure, chapter: usize) -> Vec<ContentBlock>
```

- [ ] **Step 1: Failing tests** — port every case in `ChapterContentLoaderTest.kt` (and any extractor tests) plus: `<p>a <b>b</b> <i>c</i></p>` → one Paragraph `"a b c"` with Bold span (2,3) and Italic (4,5); whitespace collapsed, empty `<p>` dropped; `<h2>` → Heading level 2; `<hr/>` → Separator; `<img src="../Images/a.jpg">` → `Image("OEBPS/Images/a.jpg")` only if `image_exists`; `<br/>` inside `<p>` → `\n`; start/stop anchor slicing across two files; an anchor id not present in its file is ignored (treated as None); a Vietnamese paragraph keeps its char-index spans correct (`"Đạo <b>tâm</b>"` → Bold (4,7)); `missing_spine_file_yields_empty_chapter` → `load_chapter` returns `vec![]`, no panic.
- [ ] **Step 2:** FAIL.
- [ ] **Step 3:** Implement with `scraper` (html5ever), walking `ego_tree` nodes in document order, mirroring the Kotlin state machine (paragraph/heading kind stack, `pre` handling, list-item prefixes, anchor active/stopped flags). Spans in char indices.
- [ ] **Step 4:** PASS; sample test: chapter 10 of the sample loads ≥ 1 Heading and ≥ 50 Paragraphs in < 50 ms (release).
- [ ] **Step 5:** Commit (`feat(desktop): load chapter content blocks`).

### Task 5: Pagination and progress

**Files:** Create `desktop/epub-core/src/{paginate.rs,progress.rs}`; Test `tests/paginate.rs`, `tests/progress.rs`. Reference: `K/domain/pagination/{Paginator,Page,Measured}.kt`, `K/domain/reader/ProgressCalculator.kt` and their tests.

**Interfaces — Produces:**
```rust
pub struct TextLines { pub tops: Vec<f32>, pub bottoms: Vec<f32>, pub starts: Vec<usize>, pub ends: Vec<usize> } // per line; char offsets inside block text
pub enum Measured { Text(TextLines), Image { height: f32 }, Separator { height: f32 } }
pub trait BlockMeasurer { fn measure(&self, index: usize, block: &ContentBlock) -> Measured; }
pub enum Fragment { Text { block: usize, first_line: usize, last_line: usize }, Image { block: usize, height: f32 }, Separator { block: usize } }
pub struct Page { pub fragments: Vec<Fragment>, pub start_offset: usize }
pub struct PaginatedChapter { pub chapter: usize, pub blocks: Vec<ContentBlock>, pub measured: Vec<Measured>, pub pages: Vec<Page>, pub text_length: usize }
impl PaginatedChapter {
  pub fn page_index_for_offset(&self, offset: usize) -> usize
  pub fn offset_for_settled_page(&self, page: usize, saved_offset: usize) -> usize
}
pub fn block_length(block: &ContentBlock) -> usize   // text chars + 1; image/separator 1
pub fn paginate(chapter: usize, blocks: Vec<ContentBlock>, m: &dyn BlockMeasurer, page_height: f32, block_spacing: f32) -> PaginatedChapter
// progress.rs
pub fn chapter_weights(s: &BookStructure) -> Vec<u64>
pub fn percent(weights: &[u64], chapter: usize, char_offset: usize, chapter_text_length: usize) -> f32
```

- [ ] **Step 1: Failing tests** — port all of `PaginatorTest.kt` and `ProgressCalculatorTest.kt` with a fake measurer (fixed line height, N chars per line). Must include: paragraph split across pages keeps line order and correct `start_offset`; heading never orphaned at page bottom; image taller than page clamped to page height; empty chapter → exactly one empty page; `offset_for_settled_page` keeps the saved offset when still on that page (font-change drift case); shared file weight split evenly with remainder to the first chapter.
- [ ] **Step 2:** FAIL. **Step 3:** Port the algorithm 1:1 (it is not determined by the signature — follow `Paginator.kt` exactly). **Step 4:** PASS.
- [ ] **Step 5:** Commit (`feat(desktop): paginator and progress`).

### Task 6: Library and settings persistence

**Files:** Create `desktop/epub-core/src/{library.rs,settings.rs}`; Test `tests/library.rs`, `tests/settings.rs`. Reference: `K/data/book/{BookImporter,BookRepository,BookFiles}.kt`, `K/data/settings/*.kt`.

**Interfaces — Produces:**
```rust
pub struct Progress { pub chapter: usize, pub char_offset: usize, pub percent: f32 }
pub struct BookRecord { pub id: String /* first 16 hex of sha256(file) */, pub title: String, pub author: Option<String>,
  pub chapter_titles: Vec<String>, pub chapter_weights: Vec<u64>, pub added_at: i64, pub last_opened_at: Option<i64>,
  pub has_cover: bool, pub progress: Option<Progress> }   // serde, #[serde(default)] on optional/new fields
pub enum ImportOutcome { Added(String), Duplicate(String /* title */) }
#[derive(thiserror::Error, Debug)] pub enum ImportError { Invalid(EpubError), Io(std::io::Error) }
pub struct Library { root: PathBuf, books: Vec<BookRecord> }
impl Library {
  pub fn open(root: &Path) -> Library            // corrupt/missing library.json → empty, old file renamed library.json.bak
  pub fn import(&mut self, src: &Path) -> Result<ImportOutcome, ImportError>
  pub fn delete(&mut self, id: &str) -> std::io::Result<()>
  pub fn mark_opened(&mut self, id: &str); pub fn set_progress(&mut self, id: &str, p: Progress)
  pub fn sorted(&self) -> Vec<&BookRecord>       // last_opened desc (None last), then added desc
  pub fn book_path(&self, id: &str) -> PathBuf; pub fn cover_path(&self, id: &str) -> PathBuf
  pub fn get(&self, id: &str) -> Option<&BookRecord>
}
pub enum ReaderFont { NotoSerif, Literata }
pub enum ReaderTheme { Paper, Tea, InkNight }
pub struct ReaderSettings { pub font: ReaderFont, pub font_size: u32, pub line_height: f32, pub margin: u32, pub theme: ReaderTheme }
impl ReaderSettings { pub fn clamped(self) -> Self; pub fn load(path: &Path) -> Self; pub fn save(&self, path: &Path) -> std::io::Result<()> }
impl Default for ReaderSettings  // NotoSerif, 18, 1.5, 20, Paper
```

- [ ] **Step 1: Failing tests** (tempfile dirs): import small EPUB → `Added`, file at `books/<id>.epub`, record persisted and visible after `Library::open` again; importing the same bytes again → `Duplicate(title)`, no second file; import a text file → `Err(Invalid(_))` and `books/` contains no leftover file; cover extracted to `covers/<id>.png` scaled to ≤ 360 px tall when present; `delete` removes record, epub and cover; `sorted` ordering; corrupt `library.json` (`"{oops"`) → `open` gives empty library and `library.json.bak` exists; `ReaderSettings::load` on missing/corrupt file → default; `clamped` cases from `ReaderSettingsTest.kt` (e.g. size 99 → 30, line 1.27 → 1.3, margin 22 → 24).
- [ ] **Step 2:** FAIL. **Step 3:** Implement: hash while copying to `books/<id>.epub.part`, parse it, then rename; on any error delete the `.part`. Cover decode/resize via `image` (Lanczos3), failure → `has_cover = false`, not an import error. **Step 4:** PASS.
- [ ] **Step 5:** Commit (`feat(desktop): library and settings storage`).

### Task 7: App shell, ink theme and library screen

**Files:** Create `desktop/app/Cargo.toml`, `desktop/app/src/{main.rs,app.rs,fonts.rs,theme.rs,ink/mod.rs,ink/paper.rs,ink/brush.rs,ink/seal.rs,ink/formation.rs,library_view.rs}`, `desktop/app/assets/fonts/*.ttf`. Reference for decorations: `K/ui/component/ink/*.kt` (keep numbers: brush path, 600×600 formation coordinates, grain alphas, seal −4°).

**Interfaces — Produces:**
```rust
pub enum Screen { Library, Reader(Box<ReaderState>) }          // app.rs; ReaderState defined in Task 8
pub struct InkPalette { pub paper, body, panel, panel_border, border, text, dimmed, primary, on_primary, positive, negative, grain, formation: egui::Color32 }
impl InkPalette { pub const DAY: Self; pub const NIGHT: Self }
pub fn install_fonts(ctx: &egui::Context)   // families: "serif" (Noto Serif regular), "serif-bold", "serif-italic", "serif-bold-italic", "literata", "literata-italic"; Proportional = Noto Serif
pub fn paper_background(painter: &egui::Painter, rect: egui::Rect, base: Color32, grain: Color32)
pub fn brush_stroke(painter: &egui::Painter, origin: egui::Pos2, color: Color32)   // 120×10, opacity 0.85
pub fn seal(ui: &mut egui::Ui, text: &str, size: f32)
pub fn formation(painter: &egui::Painter, center: egui::Pos2, radius: f32, t: f64, color: Color32)  // 3 layers, 240s/−180s/120s
```

- [ ] **Step 1:** `main.rs`: `eframe::run_native("EPUB Reader", …)` window 1100×800, min 640×480; `App` holds `Library`, `ReaderSettings`, `Screen`, toast queue. Light/dark UI follows OS (`ctx.style().visuals.dark_mode` / `ctx.system_theme()`).
- [ ] **Step 2:** Library screen: header "Tủ sách" + faint 書 glyph + brush stroke; grid of cards (cover with double "frame" border 5 px inset, title serif, % in small tilted cinnabar seal when progress > 0); sorted by `Library::sorted`; button "Thêm sách" (cinnabar, radius 10) opens `rfd::FileDialog` multi-select `.epub`; files dropped on the window (`ctx.input(|i| i.raw.dropped_files)`) import too. Import runs on a background thread; results become toasts ("Đã thêm …", "Sách đã có: …", "Không đọc được …"). Right-click card → "Xoá" → confirm dialog (panel, radius 4, 40% overlay, negative button). Empty state: formation centred + one hint line. Click card → open reader (Task 8; until then a stub).
- [ ] **Step 3:** Verify: `cargo run -p app` — add the sample EPUB by dialog and by drag-drop, add it again (duplicate toast), drop a `.txt` (error toast), delete, restart app (library persists). Vietnamese title renders with diacritics. `cargo clippy --workspace -- -D warnings` clean.
- [ ] **Step 4:** Commit (`feat(desktop): app shell and ink-wash library`).

### Task 8: Reader screen

**Files:** Create `desktop/app/src/reader/{mod.rs,measure.rs,layout.rs,view.rs}`.

**Interfaces:**
- Consumes: `load_chapter`, `paginate`, `PaginatedChapter`, `percent`, `Library::{set_progress, mark_opened}`, `ReaderSettings`.
- Produces:
```rust
pub struct EguiMeasurer<'a> { ctx: &'a egui::Context, width: f32, settings: &'a ReaderSettings, palette_text: Color32, galleys: RefCell<Vec<Option<Arc<egui::Galley>>>> }
impl BlockMeasurer for EguiMeasurer<'_>   // TextLines from galley rows; images scaled to width, ≤ page height
pub struct LaidOutChapter { pub pages: PaginatedChapter, pub galleys: Vec<Option<Arc<egui::Galley>>> }
pub struct ReaderState { pub book_id: String, archive: EpubArchive, structure: BookStructure, chapter: usize, page: usize, offset: usize,
  cache: HashMap<usize, LaidOutChapter>, cache_key: (u32 /*width*/, u32 /*height*/, ReaderSettings), chrome_visible: bool, sheet: Option<ReaderSheet> }
pub enum ReaderSheet { Toc, Settings }
impl ReaderState { pub fn open(lib: &Library, id: &str) -> Result<Self, EpubError>; pub fn next_page(&mut self); pub fn prev_page(&mut self); pub fn jump_to_chapter(&mut self, c: usize) }
```

- [ ] **Step 1:** `measure.rs`: build a `LayoutJob` per block with the chosen font family (bold → `serif-bold`; Literata has no bold, use `serif-bold`), size from settings (headings h1 1.5×, h2 1.3×, h3+ 1.15×, semibold), line height `font_size × line_height`, italics/underline/sup/sub via `TextFormat`. `TextLines` from `galley.rows`: tops/bottoms from row rects, starts/ends from cumulative `row.char_count_including_newline()`. Unit-test `TextLines` extraction on a headless `egui::Context` (after `install_fonts`): a 300-char Vietnamese paragraph at width 200 gives ≥ 3 lines, `ends.last() == text.chars().count()`, lines contiguous.
- [ ] **Step 2:** `layout.rs`: pagination cache keyed by (content rect size rounded to px, settings). Lay out current chapter synchronously; prefetch chapter ± 1 at the end of the frame if missing (one per frame keeps frames < 16 ms; sample chapters are ~13 KB). Cache holds at most current ± 2. On key change (resize, settings) clear cache, re-lay current, set `page = page_index_for_offset(offset)` — offset is **not** changed, so repeated resizes don't drift.
- [ ] **Step 3:** Navigation: `next_page` at last page → chapter + 1, page 0; `prev_page` at page 0 → chapter − 1, last page; ends of book are no-ops. After every move `offset = offset_for_settled_page(page, offset)` only when the page stays, otherwise `pages[page].start_offset`. Inputs: ←/→, PageUp/PageDown, Space/Shift+Space, mouse wheel (one notch = one page, debounce 150 ms), click left/right third of reading area; middle third toggles chrome; Esc closes sheet, else returns to library. A chapter that loads zero blocks renders as one page with its title + "(Chương trống)".
- [ ] **Step 4:** `view.rs`: background = theme paper + grain (no other decoration in the text area); render fragments (text fragment = clip the block galley to its line range at the page y; image via `egui::Image` from bytes loaded from the archive and cached by path); status line at bottom: chapter title · `x/y` · `NN.N%`. Pages render in a centred column max 720 px wide so lines stay readable on wide windows.
- [ ] **Step 5:** Progress: on page change, debounce 500 ms then `Library::set_progress` + save; also save on leaving the reader and on window close (`App::on_exit`). On open: `mark_opened`, restore `(chapter, offset)`.
- [ ] **Step 6:** Verify manually with the sample: open → first page under 300 ms; hold → for 2 chapter boundaries, no blank frame; resize window wide/narrow repeatedly → first sentence on screen stays the same paragraph; close and reopen app → same page. `cargo test --workspace` PASS.
- [ ] **Step 7:** Commit (`feat(desktop): paginated reader`).

### Task 9: Reader chrome, TOC and settings

**Files:** Create `desktop/app/src/reader/{chrome.rs,toc.rs,settings_panel.rs}`.

- [ ] **Step 1:** Chrome (visible when toggled or mouse in top/bottom 48 px band): top bar = back, chapter title; bottom bar = "Mục lục", "Aa", quick theme cycle, chapter slider (track a thin ink line, thumb small cinnabar seal; release → `jump_to_chapter`). Panels 94% panel colour, thin `panel_border`, no shadow; chrome palette = DAY for Paper/Tea, NIGHT for InkNight.
- [ ] **Step 2:** TOC side panel (left, 320 px): all chapter titles in a `ScrollArea::show_rows` (2 000+ rows), current chapter highlighted with ink-wash gradient (14% → 5% → 0) and a 3 px cinnabar bar, scrolled into view on open; click → jump.
- [ ] **Step 3:** Settings panel: font pills (Noto Serif / Literata), size −/+, line height −/+, margin −/+, theme swatches showing each paper colour; every change applies `clamped()`, saves `settings.json`, triggers re-layout keeping offset.
- [ ] **Step 4:** Loading state (jump to a chapter not in cache, layout > 1 frame): small rotating formation instead of a spinner. Honour reduced motion: stop formation rotation if `ctx.style().animation_time == 0`.
- [ ] **Step 5:** Verify manually: TOC opens on current chapter, jump to chapter 1500 works; font size 14 ↔ 30 keeps the paragraph; theme cycle switches background + chrome palette; settings survive restart.
- [ ] **Step 6:** Commit (`feat(desktop): reader chrome, TOC and settings`).

### Task 10: Release build and docs

**Files:** Create `desktop/README.md`; Modify `desktop/app/Cargo.toml` (`[profile.release] lto = "thin"`, Windows: `#![cfg_attr(windows, windows_subsystem = "windows")]` in `main.rs`).

- [ ] **Step 1:** `cd desktop && cargo test --workspace && cargo clippy --workspace -- -D warnings && cargo build --release -p app` → all pass; binary runs with the sample.
- [ ] **Step 2:** `README.md`: what it is, `cargo run --release -p app`, data folder locations per OS, how to build on Windows (install Rust via rustup, MSVC build tools, same command), note `samples/` is needed for sample tests.
- [ ] **Step 3:** Commit (`docs(desktop): build instructions`).
