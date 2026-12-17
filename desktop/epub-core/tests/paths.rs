use epub_core::paths::resolve;

#[test]
fn relative_to_opf_dir() {
    assert_eq!(resolve("OEBPS/content.opf", "Text/C1.xhtml"), ("OEBPS/Text/C1.xhtml".into(), None));
}

#[test]
fn parent_dir_escape_and_anchor() {
    assert_eq!(
        resolve("OEBPS/Text/a.xhtml", "../Images/x%20y.jpg#k"),
        ("OEBPS/Images/x y.jpg".into(), Some("k".into()))
    );
}

#[test]
fn bad_escape_keeps_raw() {
    assert_eq!(resolve("OEBPS/a.xhtml", "100%.xhtml").0, "OEBPS/100%.xhtml");
}

#[test]
fn leading_slash_is_zip_root() {
    assert_eq!(resolve("OEBPS/a.xhtml", "/root.xhtml").0, "root.xhtml");
}

#[test]
fn empty_anchor_is_none() {
    assert_eq!(resolve("a.xhtml", "b.xhtml#").1, None);
}

#[test]
fn plus_stays_plus_and_utf8_decodes() {
    assert_eq!(resolve("a.xhtml", "a+b%C4%90.xhtml").0, "a+bĐ.xhtml");
}
