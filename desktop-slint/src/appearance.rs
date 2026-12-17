//! Apariencia: paleta según tema y color de acento, y lo que dice Windows (tema, acento, animaciones).
//! La paleta se calcula aquí para poder comprobar el contraste con pruebas.

use slint::Color;

#[derive(Clone, Copy, PartialEq, Debug)]
pub struct Rgb(pub u8, pub u8, pub u8);

impl Rgb {
    pub const fn hex(v: u32) -> Self {
        Rgb((v >> 16) as u8, (v >> 8) as u8, v as u8)
    }
    fn color(self) -> Color {
        Color::from_rgb_u8(self.0, self.1, self.2)
    }
    fn luminance(self) -> f32 {
        let f = |c: u8| {
            let c = c as f32 / 255.0;
            if c <= 0.04045 { c / 12.92 } else { ((c + 0.055) / 1.055).powf(2.4) }
        };
        0.2126 * f(self.0) + 0.7152 * f(self.1) + 0.0722 * f(self.2)
    }
}

pub fn contrast(a: Rgb, b: Rgb) -> f32 {
    let (x, y) = (a.luminance(), b.luminance());
    (x.max(y) + 0.05) / (x.min(y) + 0.05)
}

fn hsl(h: f32, s: f32, l: f32) -> Rgb {
    let c = (1.0 - (2.0 * l - 1.0).abs()) * s;
    let x = c * (1.0 - ((h / 60.0) % 2.0 - 1.0).abs());
    let (r, g, b) = match (h / 60.0) as i32 % 6 {
        0 => (c, x, 0.0),
        1 => (x, c, 0.0),
        2 => (0.0, c, x),
        3 => (0.0, x, c),
        4 => (x, 0.0, c),
        _ => (c, 0.0, x),
    };
    let m = l - c / 2.0;
    let u = |v: f32| ((v + m) * 255.0).round().clamp(0.0, 255.0) as u8;
    Rgb(u(r), u(g), u(b))
}

fn hue_of(c: Rgb) -> f32 {
    let (r, g, b) = (c.0 as f32, c.1 as f32, c.2 as f32);
    let (max, min) = (r.max(g).max(b), r.min(g).min(b));
    if max == min {
        return 190.0; // un gris no dice nada: se usa el cian de siempre
    }
    let d = max - min;
    let h = if max == r { ((g - b) / d).rem_euclid(6.0) } else if max == g { (b - r) / d + 2.0 } else { (r - g) / d + 4.0 };
    h * 60.0
}

/// Color de ese tono que se lee sobre `bg`: se aclara (u oscurece) hasta llegar a 4,5:1.
fn readable(h: f32, s: f32, mut l: f32, bg: Rgb) -> Rgb {
    let step = if bg.luminance() < 0.18 { 0.02 } else { -0.02 };
    let mut c = hsl(h, s, l);
    while contrast(c, bg) < 4.6 && l > 0.0 && l < 1.0 {
        l = (l + step).clamp(0.0, 1.0);
        c = hsl(h, s, l);
    }
    c
}

pub struct Palette {
    pub dark: bool,
    pub lowest: Rgb,
    pub bg: Rgb,
    pub surface: Rgb,
    pub surface2: Rgb,
    pub surface3: Rgb,
    pub text: Rgb,
    pub muted: Rgb,
    pub line: Rgb,
    pub border: Rgb,
    pub primary: Rgb,
    pub on_primary: Rgb,
    pub container: Rgb,
    pub on_container: Rgb,
    pub tonal: Rgb,
    pub on_tonal: Rgb,
    pub ok: Rgb,
    pub ok_container: Rgb,
    pub on_ok: Rgb,
    pub bad: Rgb,
    pub bad_container: Rgb,
    pub on_bad: Rgb,
    pub warn_container: Rgb,
    pub on_warn: Rgb,
    pub folder: Rgb,
}

/// Tonos de los acentos 2..=6 (azul, verde, violeta, ámbar, rosa). 0 es el original y 1 el de Windows.
const HUES: [f32; 5] = [215.0, 135.0, 265.0, 40.0, 335.0];

pub fn palette(dark: bool, accent: u8, system_accent: Option<Rgb>) -> Palette {
    let h = Rgb::hex;
    let mut p = if dark {
        // Los colores de siempre de SyncroUmbral.
        Palette {
            dark, lowest: h(0x090f10), bg: h(0x0e1415), surface: h(0x171d1e), surface2: h(0x1f2a2c), surface3: h(0x2a3638),
            text: h(0xdee3e5), muted: h(0xa9b3b5), line: h(0x6f797a), border: h(0x2b383a),
            primary: h(0x4fd8eb), on_primary: h(0x00363d), container: h(0x004f58), on_container: h(0x97f0ff), tonal: h(0x16454d), on_tonal: h(0xc4f3fb),
            ok: h(0x78dc77), ok_container: h(0x1f5e2a), on_ok: h(0xd6f7d3), bad: h(0xffb4ab), bad_container: h(0x8c3a34), on_bad: h(0xffdad6),
            warn_container: h(0x4a3b00), on_warn: h(0xffe08a), folder: h(0xf2b93b),
        }
    } else {
        Palette {
            dark, lowest: h(0xe6eff0), bg: h(0xf4f9fa), surface: h(0xffffff), surface2: h(0xe9f1f2), surface3: h(0xdbe5e7),
            text: h(0x171d1e), muted: h(0x3f4a4c), line: h(0x6f797a), border: h(0xc6d3d5),
            primary: h(0x006874), on_primary: h(0xffffff), container: h(0x9eeffd), on_container: h(0x001f24), tonal: h(0xc3ebf1), on_tonal: h(0x062f36),
            ok: h(0x17601f), ok_container: h(0x1f6e2c), on_ok: h(0xffffff), bad: h(0xba1a1a), bad_container: h(0xa4221d), on_bad: h(0xffffff),
            warn_container: h(0xffe9a8), on_warn: h(0x3f2e00), folder: h(0x8a5f00),
        }
    };
    let hue = match accent {
        1 => system_accent.map(hue_of),
        2..=6 => Some(HUES[(accent - 2) as usize]),
        _ => None,
    };
    if let Some(t) = hue {
        if dark {
            p.primary = readable(t, 0.75, 0.66, p.surface2);
            p.on_primary = readable(t, 1.0, 0.11, p.primary);
            p.container = hsl(t, 0.65, 0.18);
            p.on_container = readable(t, 0.95, 0.85, p.container);
            p.tonal = hsl(t, 0.40, 0.20);
            p.on_tonal = readable(t, 0.75, 0.88, p.tonal);
        } else {
            p.primary = readable(t, 0.85, 0.34, p.surface2);
            p.on_primary = h(0xffffff);
            if contrast(p.on_primary, p.primary) < 4.6 {
                p.primary = readable(t, 0.85, 0.30, h(0xffffff));
            }
            p.container = hsl(t, 0.85, 0.85);
            p.on_container = readable(t, 1.0, 0.14, p.container);
            p.tonal = hsl(t, 0.60, 0.87);
            p.on_tonal = readable(t, 0.90, 0.17, p.tonal);
        }
    }
    p
}

pub fn apply(theme: &crate::Theme<'_>, p: &Palette) {
    theme.set_dark(p.dark);
    theme.set_lowest(p.lowest.color());
    theme.set_bg(p.bg.color());
    theme.set_surface(p.surface.color());
    theme.set_surface2(p.surface2.color());
    theme.set_surface3(p.surface3.color());
    theme.set_text(p.text.color());
    theme.set_muted(p.muted.color());
    theme.set_line(p.line.color());
    theme.set_border(p.border.color());
    theme.set_primary(p.primary.color());
    theme.set_on_primary(p.on_primary.color());
    theme.set_container(p.container.color());
    theme.set_on_container(p.on_container.color());
    theme.set_tonal(p.tonal.color());
    theme.set_on_tonal(p.on_tonal.color());
    theme.set_ok(p.ok.color());
    theme.set_ok_container(p.ok_container.color());
    theme.set_on_ok(p.on_ok.color());
    theme.set_bad(p.bad.color());
    theme.set_bad_container(p.bad_container.color());
    theme.set_on_bad(p.on_bad.color());
    theme.set_warn_container(p.warn_container.color());
    theme.set_on_warn(p.on_warn.color());
    theme.set_folder(p.folder.color());
}

#[cfg(windows)]
fn read_dword(key: &str, value: &str) -> Option<u32> {
    use windows_sys::Win32::System::Registry::{RegGetValueW, HKEY_CURRENT_USER, RRF_RT_REG_DWORD};
    let wide = |s: &str| s.encode_utf16().chain([0]).collect::<Vec<u16>>();
    let (mut data, mut size) = (0u32, 4u32);
    let r = unsafe {
        RegGetValueW(HKEY_CURRENT_USER, wide(key).as_ptr(), wide(value).as_ptr(), RRF_RT_REG_DWORD, std::ptr::null_mut(), &mut data as *mut u32 as *mut _, &mut size)
    };
    (r == 0).then_some(data)
}

#[cfg(windows)]
pub fn system_is_light() -> bool {
    read_dword("Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize", "AppsUseLightTheme") == Some(1)
}

/// Color de acento de Windows (se guarda como 0xAABBGGRR).
#[cfg(windows)]
pub fn system_accent() -> Option<Rgb> {
    read_dword("Software\\Microsoft\\Windows\\DWM", "AccentColor").map(|v| Rgb(v as u8, (v >> 8) as u8, (v >> 16) as u8))
}

/// Falso si en Windows están desactivados los efectos de animación.
#[cfg(windows)]
pub fn system_animations() -> bool {
    use windows_sys::Win32::UI::WindowsAndMessaging::{SystemParametersInfoW, SPI_GETCLIENTAREAANIMATION};
    let mut on = 1i32;
    let ok = unsafe { SystemParametersInfoW(SPI_GETCLIENTAREAANIMATION, 0, &mut on as *mut i32 as *mut _, 0) };
    ok == 0 || on != 0
}

#[cfg(not(windows))]
pub fn system_is_light() -> bool {
    false
}
#[cfg(not(windows))]
pub fn system_accent() -> Option<Rgb> {
    None
}
#[cfg(not(windows))]
pub fn system_animations() -> bool {
    true
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn todas_las_paletas_se_leen() {
        let extremos = [Rgb::hex(0xffff00), Rgb::hex(0x0000ff), Rgb::hex(0x808080), Rgb::hex(0xff0000), Rgb::hex(0x00ff00)];
        for dark in [true, false] {
            for accent in 0..=6u8 {
                for sys in extremos {
                    let p = palette(dark, accent, Some(sys));
                    let pares = [
                        ("texto/fondo", p.text, p.bg), ("texto/superficie alta", p.text, p.surface3), ("secundario/superficie", p.muted, p.surface2),
                        ("primario/superficie", p.primary, p.surface), ("sobre primario", p.on_primary, p.primary),
                        ("sobre contenedor", p.on_container, p.container), ("sobre tonal", p.on_tonal, p.tonal),
                        ("correcto", p.ok, p.surface), ("error", p.bad, p.surface), ("sobre correcto", p.on_ok, p.ok_container),
                        ("sobre error", p.on_bad, p.bad_container), ("aviso", p.on_warn, p.warn_container),
                    ];
                    for (name, fg, bg) in pares {
                        assert!(contrast(fg, bg) >= 4.5, "{name}: {:.2} (oscuro={dark}, acento={accent}, sistema={sys:?})", contrast(fg, bg));
                    }
                }
            }
        }
    }

    #[test]
    fn el_original_no_cambia() {
        let p = palette(true, 0, Some(Rgb::hex(0xff0000)));
        assert_eq!((p.primary, p.bg, p.surface), (Rgb::hex(0x4fd8eb), Rgb::hex(0x0e1415), Rgb::hex(0x171d1e)));
    }

    #[test]
    fn sin_acento_de_windows_queda_el_original() {
        assert_eq!(palette(true, 1, None).primary, Rgb::hex(0x4fd8eb));
    }
}
