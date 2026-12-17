use serde::{Deserialize, Serialize};
use std::path::Path;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum ReaderFont {
    #[default]
    NotoSerif,
    Literata,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize, Default)]
pub enum ReaderTheme {
    #[default]
    Paper,
    Tea,
    InkNight,
}

#[derive(Debug, Clone, Copy, PartialEq, Serialize, Deserialize)]
#[serde(default)]
pub struct ReaderSettings {
    pub font: ReaderFont,
    pub font_size: u32,
    pub line_height: f32,
    pub margin: u32,
    pub theme: ReaderTheme,
}

impl Default for ReaderSettings {
    fn default() -> Self {
        Self { font: ReaderFont::NotoSerif, font_size: 18, line_height: 1.5, margin: 20, theme: ReaderTheme::Paper }
    }
}

impl ReaderSettings {
    pub const FONT_SIZE_MIN: u32 = 14;
    pub const FONT_SIZE_MAX: u32 = 30;
    pub const LINE_HEIGHT_MIN: f32 = 1.2;
    pub const LINE_HEIGHT_MAX: f32 = 2.0;
    pub const LINE_HEIGHT_STEP: f32 = 0.1;
    pub const MARGIN_MIN: u32 = 8;
    pub const MARGIN_MAX: u32 = 40;
    pub const MARGIN_STEP: u32 = 4;

    pub fn clamped(self) -> Self {
        let line = ((self.line_height * 10.0).round() / 10.0).clamp(Self::LINE_HEIGHT_MIN, Self::LINE_HEIGHT_MAX);
        let margin = ((self.margin as f32 / Self::MARGIN_STEP as f32).round() as u32 * Self::MARGIN_STEP)
            .clamp(Self::MARGIN_MIN, Self::MARGIN_MAX);
        Self {
            font_size: self.font_size.clamp(Self::FONT_SIZE_MIN, Self::FONT_SIZE_MAX),
            line_height: line,
            margin,
            ..self
        }
    }

    /// Missing or unreadable file → defaults.
    pub fn load(path: &Path) -> Self {
        std::fs::read_to_string(path)
            .ok()
            .and_then(|s| serde_json::from_str::<Self>(&s).ok())
            .map(Self::clamped)
            .unwrap_or_default()
    }

    pub fn save(&self, path: &Path) -> std::io::Result<()> {
        crate::library::write_atomic(path, serde_json::to_string_pretty(self)?.as_bytes())
    }
}
