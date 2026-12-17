//! Ink-wash tokens (ported from the Android `InkColors.kt` / `ReaderColors.kt`) and egui style.
use egui::{Color32, CornerRadius, Shadow, Stroke};
use epub_core::settings::ReaderTheme;

pub const CINNABAR: Color32 = Color32::from_rgb(0xA8, 0x38, 0x2A);
pub const SEAL_PAPER: Color32 = Color32::from_rgb(0xFA, 0xF3, 0xE6);

const fn argb(v: u32) -> Color32 {
    Color32::from_rgba_unmultiplied_const((v >> 16) as u8, (v >> 8) as u8, v as u8, (v >> 24) as u8)
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct InkPalette {
    pub paper: Color32,
    pub body: Color32,
    pub panel: Color32,
    pub panel_border: Color32,
    pub border: Color32,
    pub subtle: Color32,
    pub hover: Color32,
    pub ink_wash: Color32,
    pub text: Color32,
    pub dimmed: Color32,
    pub primary: Color32,
    pub on_primary: Color32,
    pub positive: Color32,
    pub negative: Color32,
    pub grain: Color32,
    pub formation: Color32,
    pub night: bool,
}

impl InkPalette {
    pub const DAY: Self = Self {
        paper: argb(0xFFF1EBDF),
        body: argb(0xFFFAF7F0),
        panel: argb(0xFFFBF8F2),
        panel_border: argb(0x1F1F1D1A),
        border: argb(0xFFD9D1C1),
        subtle: argb(0x091F1D1A),
        hover: argb(0x0D1F1D1A),
        ink_wash: argb(0xFF1F1D1A),
        text: argb(0xFF1F1D1A),
        dimmed: argb(0xFF6B655C),
        primary: argb(0xFF26231F),
        on_primary: argb(0xFFFAF7F0),
        positive: argb(0xFF2F6654),
        negative: argb(0xFF8E2D22),
        grain: argb(0x17735F47),
        formation: argb(0x1426231F),
        night: false,
    };

    pub const NIGHT: Self = Self {
        paper: argb(0xFF181614),
        body: argb(0xFF181614),
        panel: argb(0xFF22201C),
        panel_border: argb(0x1AE9E2D3),
        border: argb(0xFF3A3630),
        subtle: argb(0x08E9E2D3),
        hover: argb(0x0DE9E2D3),
        ink_wash: argb(0xFFE9E2D3),
        text: argb(0xFFE9E2D3),
        dimmed: argb(0xFFA39B8B),
        primary: CINNABAR,
        on_primary: argb(0xFFE9E2D3),
        positive: argb(0xFF7DB39F),
        negative: argb(0xFFCB5E4E),
        grain: argb(0x0AE9E2D3),
        formation: argb(0x2EBF4836),
        night: true,
    };
}

/// Colours of one reading background.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct ReaderColors {
    pub background: Color32,
    pub text: Color32,
    pub secondary: Color32,
    pub grain: Color32,
    /// Palette for bars and panels over this background.
    pub chrome: InkPalette,
}

pub fn reader_colors(theme: ReaderTheme) -> ReaderColors {
    match theme {
        ReaderTheme::Paper => ReaderColors {
            background: argb(0xFFF1EBDF),
            text: argb(0xFF1F1D1A),
            secondary: argb(0xFF6B655C),
            grain: argb(0x17735F47),
            chrome: InkPalette::DAY,
        },
        ReaderTheme::Tea => ReaderColors {
            background: argb(0xFFE6D9BF),
            text: argb(0xFF3A3631),
            secondary: argb(0xFF6F695E),
            grain: argb(0x17735F47),
            chrome: InkPalette { paper: argb(0xFFE6D9BF), ..InkPalette::DAY },
        },
        ReaderTheme::InkNight => ReaderColors {
            background: argb(0xFF181614),
            text: argb(0xFFE9E2D3),
            secondary: argb(0xFFA39B8B),
            grain: argb(0x0AE9E2D3),
            chrome: InkPalette::NIGHT,
        },
    }
}

/// Applies the palette to egui's widgets: 4 px corners, no shadows, ink text.
pub fn apply(ctx: &egui::Context, p: &InkPalette) {
    let mut v = if p.night { egui::Visuals::dark() } else { egui::Visuals::light() };
    v.panel_fill = p.paper;
    v.window_fill = p.panel;
    v.window_stroke = Stroke::new(1.0, p.panel_border);
    v.window_shadow = Shadow::NONE;
    v.popup_shadow = Shadow::NONE;
    v.window_corner_radius = CornerRadius::same(4);
    v.menu_corner_radius = CornerRadius::same(4);
    v.override_text_color = Some(p.text);
    v.extreme_bg_color = p.body;
    v.faint_bg_color = p.subtle;
    v.selection.bg_fill = p.hover.gamma_multiply(3.0);
    v.selection.stroke = Stroke::new(1.0, p.text);
    for w in [&mut v.widgets.noninteractive, &mut v.widgets.inactive, &mut v.widgets.hovered, &mut v.widgets.active, &mut v.widgets.open] {
        w.corner_radius = CornerRadius::same(4);
        w.fg_stroke = Stroke::new(1.0, p.text);
    }
    v.widgets.noninteractive.bg_stroke = Stroke::new(1.0, p.panel_border);
    v.widgets.inactive.weak_bg_fill = Color32::TRANSPARENT;
    v.widgets.inactive.bg_fill = p.subtle;
    v.widgets.inactive.bg_stroke = Stroke::new(1.0, p.border);
    v.widgets.hovered.weak_bg_fill = p.hover;
    v.widgets.hovered.bg_fill = p.hover;
    v.widgets.hovered.bg_stroke = Stroke::new(1.0, p.text);
    v.widgets.active.weak_bg_fill = p.hover;
    v.widgets.active.bg_fill = p.hover;
    v.widgets.active.bg_stroke = Stroke::new(1.0, p.text);
    ctx.set_visuals(v);
}
