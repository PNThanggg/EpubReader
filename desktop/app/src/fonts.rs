//! Bundled fonts. Book text and UI are Noto Serif (or Literata); CJK decoration uses a 97-glyph
//! subset of Noto Serif CJK (OFL).
use egui::{FontData, FontDefinitions, FontFamily, FontId};
use std::sync::Arc;

pub const SERIF: &str = "serif";
pub const SERIF_BOLD: &str = "serif-bold";
pub const SERIF_SEMIBOLD: &str = "serif-semibold";
pub const SERIF_ITALIC: &str = "serif-italic";
pub const SERIF_BOLD_ITALIC: &str = "serif-bold-italic";
pub const LITERATA: &str = "literata";
pub const LITERATA_ITALIC: &str = "literata-italic";
pub const CJK: &str = "cjk";

macro_rules! font {
    ($file:literal) => {
        include_bytes!(concat!(env!("CARGO_MANIFEST_DIR"), "/assets/fonts/", $file))
    };
}

pub fn install_fonts(ctx: &egui::Context) {
    let mut defs = FontDefinitions::default();
    let data: [(&str, &'static [u8]); 8] = [
        ("noto_serif_regular", font!("noto_serif_regular.ttf")),
        ("noto_serif_bold", font!("noto_serif_bold.ttf")),
        ("noto_serif_semibold", font!("noto_serif_semibold.ttf")),
        ("noto_serif_italic", font!("noto_serif_italic.ttf")),
        ("noto_serif_bold_italic", font!("noto_serif_bold_italic.ttf")),
        ("literata", font!("literata.ttf")),
        ("literata_italic", font!("literata_italic.ttf")),
        ("noto_serif_cjk_subset", font!("noto_serif_cjk_subset.otf")),
    ];
    for (name, bytes) in data {
        defs.font_data.insert(name.into(), Arc::new(FontData::from_static(bytes)));
    }
    let fallback = |first: &[&str]| -> Vec<String> {
        let mut v: Vec<String> = first.iter().map(|s| s.to_string()).collect();
        v.push("noto_serif_cjk_subset".into());
        v.extend(defs.families[&FontFamily::Proportional].iter().cloned());
        v
    };
    let families = [
        (SERIF, fallback(&["noto_serif_regular"])),
        (SERIF_BOLD, fallback(&["noto_serif_bold"])),
        (SERIF_SEMIBOLD, fallback(&["noto_serif_semibold"])),
        (SERIF_ITALIC, fallback(&["noto_serif_italic"])),
        (SERIF_BOLD_ITALIC, fallback(&["noto_serif_bold_italic"])),
        (LITERATA, fallback(&["literata", "noto_serif_regular"])),
        (LITERATA_ITALIC, fallback(&["literata_italic", "noto_serif_italic"])),
        (CJK, fallback(&["noto_serif_cjk_subset"])),
    ];
    let proportional = fallback(&["noto_serif_regular"]);
    for (name, list) in families {
        defs.families.insert(FontFamily::Name(name.into()), list);
    }
    defs.families.insert(FontFamily::Proportional, proportional);
    ctx.set_fonts(defs);
}

pub fn named(name: &str, size: f32) -> FontId {
    FontId::new(size, FontFamily::Name(name.into()))
}
