use epub_core::settings::*;

#[test]
fn defaults() {
    let s = ReaderSettings::default();
    assert_eq!((s.font, s.font_size, s.line_height, s.margin, s.theme), (ReaderFont::NotoSerif, 18, 1.5, 20, ReaderTheme::Paper));
}

#[test]
fn clamped_snaps_and_limits() {
    let s = ReaderSettings { font_size: 99, line_height: 1.27, margin: 22, ..Default::default() }.clamped();
    assert_eq!((s.font_size, s.line_height, s.margin), (30, 1.3, 24));
    let s = ReaderSettings { font_size: 2, line_height: 9.0, margin: 0, ..Default::default() }.clamped();
    assert_eq!((s.font_size, s.line_height, s.margin), (14, 2.0, 8));
    let s = ReaderSettings { margin: 99, line_height: 0.5, ..Default::default() }.clamped();
    assert_eq!((s.margin, s.line_height), (40, 1.2));
}

#[test]
fn missing_or_corrupt_file_gives_default() {
    let d = tempfile::tempdir().unwrap();
    assert_eq!(ReaderSettings::load(&d.path().join("nope.json")), ReaderSettings::default());
    std::fs::write(d.path().join("s.json"), "{bad").unwrap();
    assert_eq!(ReaderSettings::load(&d.path().join("s.json")), ReaderSettings::default());
}

#[test]
fn save_then_load_roundtrip() {
    let d = tempfile::tempdir().unwrap();
    let p = d.path().join("settings.json");
    let s = ReaderSettings { font: ReaderFont::Literata, font_size: 22, line_height: 1.8, margin: 32, theme: ReaderTheme::InkNight };
    s.save(&p).unwrap();
    assert_eq!(ReaderSettings::load(&p), s);
}
