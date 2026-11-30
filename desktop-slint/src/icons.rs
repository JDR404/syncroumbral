//! Icono de cada acceso directo: el que publica la propia web del servicio (se descarga solo al marcar la estrella). Si no se
//! consigue, un cuadro de color con la inicial. Windows admite PNG dentro de un archivo .ico, así que no hace falta convertir.

use std::path::{Path, PathBuf};
use std::time::Duration;

const MAX_BYTES: u64 = 1 << 20;
const AGENT: &str = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0 Safari/537.36 Edg/130.0";

/// Ancho y alto de un PNG (leídos de su cabecera).
fn png_size(data: &[u8]) -> Option<(u32, u32)> {
    if data.len() < 24 || !data.starts_with(&[0x89, b'P', b'N', b'G', 13, 10, 26, 10]) {
        return None;
    }
    let n = |i: usize| u32::from_be_bytes([data[i], data[i + 1], data[i + 2], data[i + 3]]);
    Some((n(16), n(20)))
}

/// Un archivo .ico con una sola imagen PNG dentro. El formato no admite lados de más de 256 píxeles.
fn ico_from_png(png: &[u8]) -> Option<Vec<u8>> {
    let (w, h) = png_size(png)?;
    if w == 0 || h == 0 || w > 256 || h > 256 {
        return None;
    }
    let mut v = vec![0, 0, 1, 0, 1, 0, (w % 256) as u8, (h % 256) as u8, 0, 0, 1, 0, 32, 0];
    v.extend_from_slice(&(png.len() as u32).to_le_bytes());
    v.extend_from_slice(&22u32.to_le_bytes());
    v.extend_from_slice(png);
    Some(v)
}

/// Convierte lo descargado en un .ico utilizable, con el lado de su imagen mayor (para elegir la mejor). None si no es un icono.
fn as_ico(data: &[u8]) -> Option<(Vec<u8>, u32)> {
    if let Some((w, _)) = png_size(data) {
        return ico_from_png(data).map(|v| (v, w));
    }
    if data.len() > 22 && data.starts_with(&[0, 0, 1, 0]) {
        let n = u16::from_le_bytes([data[4], data[5]]) as usize;
        if n == 0 || data.len() < 6 + n * 16 {
            return None;
        }
        let best = (0..n).map(|i| match data[6 + i * 16] { 0 => 256, w => w as u32 }).max()?;
        return Some((data.to_vec(), best));
    }
    None
}

/// `https://host[:puerto]` de una dirección.
fn origin(url: &str) -> Option<String> {
    let rest = url.strip_prefix("https://")?;
    let host = rest.split(['/', '?', '#']).next().filter(|h| !h.is_empty())?;
    Some(format!("https://{host}"))
}

/// Direcciones de iconos declaradas en la página (`<link rel="...icon..." href="...">`), solo por https.
fn icon_links(html: &str, base: &str) -> Vec<String> {
    let Some(root) = origin(base) else { return Vec::new() };
    let lower = html.to_ascii_lowercase();
    let mut found = Vec::new();
    let mut from = 0;
    while let Some(i) = lower[from..].find("<link") {
        let start = from + i;
        let Some(len) = lower[start..].find('>') else { break };
        let (tag, tag_low) = (&html[start..start + len], &lower[start..start + len]);
        from = start + len;
        let attr = |name: &str| -> Option<&str> {
            let at = tag_low.find(&format!("{name}="))? + name.len() + 1;
            let quote = tag.get(at..at + 1)?;
            if quote == "\"" || quote == "'" {
                tag.get(at + 1..)?.split(quote).next()
            } else {
                tag.get(at..)?.split_whitespace().next()
            }
        };
        if !attr("rel").is_some_and(|r| r.to_ascii_lowercase().contains("icon") && !r.eq_ignore_ascii_case("mask-icon")) {
            continue;
        }
        let Some(href) = attr("href").map(|h| h.replace("&amp;", "&")) else { continue };
        let full = if href.starts_with("https://") {
            href
        } else if let Some(h) = href.strip_prefix("//") {
            format!("https://{h}")
        } else if href.starts_with('/') {
            format!("{root}{href}")
        } else if href.contains(':') {
            continue; // http:, data:... no se usan
        } else {
            format!("{root}/{href}")
        };
        found.push(full);
    }
    found.truncate(12);
    found
}

fn download(url: &str) -> Option<Vec<u8>> {
    let resp = ureq::get(url).set("User-Agent", AGENT).timeout(Duration::from_secs(8)).call().ok()?;
    let mut v = Vec::new();
    std::io::Read::read_to_end(&mut std::io::Read::take(resp.into_reader(), MAX_BYTES), &mut v).ok()?;
    Some(v)
}

/// El mejor icono que ofrece la web: se prueban los declarados en la página y las dos direcciones habituales.
pub fn fetch(url: &str) -> Option<Vec<u8>> {
    let root = origin(url)?;
    let mut candidates = download(url).map(|h| icon_links(&String::from_utf8_lossy(&h), url)).unwrap_or_default();
    candidates.push(format!("{root}/apple-touch-icon.png"));
    candidates.push(format!("{root}/favicon.ico"));
    candidates.push(format!("{root}/owa/favicon.ico")); // ahí lo publica Outlook
    let mut best: Option<(Vec<u8>, u32)> = None;
    for c in candidates {
        let Some(found) = download(&c).and_then(|d| as_ico(&d)) else { continue };
        if best.as_ref().is_none_or(|b| found.1 > b.1) {
            best = Some(found);
        }
        if best.as_ref().is_some_and(|b| b.1 >= 128) {
            break;
        }
    }
    best.map(|b| b.0)
}

/// Letras y cifras de 5x7 puntos, una fila por byte, para el icono de reserva.
const FONT: [[u8; 7]; 36] = [
    [14, 17, 17, 31, 17, 17, 17], [30, 17, 17, 30, 17, 17, 30], [14, 17, 16, 16, 16, 17, 14], [30, 17, 17, 17, 17, 17, 30],
    [31, 16, 16, 30, 16, 16, 31], [31, 16, 16, 30, 16, 16, 16], [14, 17, 16, 23, 17, 17, 15], [17, 17, 17, 31, 17, 17, 17],
    [14, 4, 4, 4, 4, 4, 14], [7, 2, 2, 2, 2, 18, 12], [17, 18, 20, 24, 20, 18, 17], [16, 16, 16, 16, 16, 16, 31],
    [17, 27, 21, 21, 17, 17, 17], [17, 25, 21, 19, 17, 17, 17], [14, 17, 17, 17, 17, 17, 14], [30, 17, 17, 30, 16, 16, 16],
    [14, 17, 17, 17, 21, 18, 13], [30, 17, 17, 30, 20, 18, 17], [15, 16, 16, 14, 1, 1, 30], [31, 4, 4, 4, 4, 4, 4],
    [17, 17, 17, 17, 17, 17, 14], [17, 17, 17, 17, 17, 10, 4], [17, 17, 17, 21, 21, 21, 10], [17, 17, 10, 4, 10, 17, 17],
    [17, 17, 10, 4, 4, 4, 4], [31, 1, 2, 4, 8, 16, 31], [14, 17, 19, 21, 25, 17, 14], [4, 12, 4, 4, 4, 4, 14],
    [14, 17, 1, 2, 4, 8, 31], [31, 2, 4, 2, 1, 17, 14], [2, 6, 10, 18, 31, 2, 2], [31, 16, 30, 1, 1, 17, 14],
    [6, 8, 16, 30, 17, 17, 14], [31, 1, 2, 4, 8, 8, 8], [14, 17, 17, 14, 17, 17, 14], [14, 17, 17, 15, 1, 2, 12],
];

/// Icono de reserva: cuadro redondeado de un color propio del servicio con su inicial en blanco.
pub fn letter(name: &str, id: &str) -> Vec<u8> {
    const SIDE: usize = 64;
    const COLORS: [[u8; 3]; 6] = [[31, 138, 112], [43, 108, 176], [128, 76, 168], [176, 76, 58], [166, 112, 30], [54, 124, 52]];
    let color = COLORS[id.bytes().map(usize::from).sum::<usize>() % COLORS.len()];
    let glyph = name.chars().find_map(|c| match c.to_ascii_uppercase() {
        c @ 'A'..='Z' => Some(FONT[c as usize - 'A' as usize]),
        c @ '0'..='9' => Some(FONT[26 + c as usize - '0' as usize]),
        _ => None,
    });
    let mut rgba = vec![0u8; SIDE * SIDE * 4];
    for y in 0..SIDE {
        for x in 0..SIDE {
            let edge = |v: usize| (12usize.saturating_sub(v)).max((v + 13).saturating_sub(SIDE)) as i32;
            if edge(x).pow(2) + edge(y).pow(2) > 144 {
                continue; // esquina redondeada: transparente
            }
            let (gx, gy) = (x.wrapping_sub(17) / 6, y.wrapping_sub(11) / 6);
            let lit = glyph.is_some_and(|g| gx < 5 && gy < 7 && g[gy] & (16 >> gx) != 0);
            let p = (y * SIDE + x) * 4;
            let c = if lit { [255, 255, 255] } else { color };
            rgba[p..p + 4].copy_from_slice(&[c[0], c[1], c[2], 255]);
        }
    }
    let mut png_bytes = Vec::new();
    {
        let mut e = png::Encoder::new(&mut png_bytes, SIDE as u32, SIDE as u32);
        e.set_color(png::ColorType::Rgba);
        e.set_depth(png::BitDepth::Eight);
        let written = e.write_header().and_then(|mut w| w.write_image_data(&rgba));
        debug_assert!(written.is_ok());
    }
    ico_from_png(&png_bytes).unwrap_or_default()
}

/// Deja el icono del servicio en `<datos>/icons/<id>.ico` y devuelve su ruta.
pub fn prepare(data_dir: &Path, id: &str, name: &str, url: &str) -> Option<PathBuf> {
    let dir = data_dir.join("icons");
    std::fs::create_dir_all(&dir).ok()?;
    let file = dir.join(format!("{id}.ico"));
    let bytes = fetch(url).unwrap_or_else(|| letter(name, id));
    std::fs::write(&file, bytes).ok()?;
    Some(file)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_fallback_icon_is_a_valid_ico_with_the_initial() {
        let ico = letter("WhatsApp", "whatsapp");
        assert_eq!(as_ico(&ico).map(|v| v.1), Some(64));
        assert_ne!(ico, letter("Telegram", "whatsapp"));
        assert!(!letter("", "x").is_empty());
    }

    #[test]
    fn only_real_images_are_accepted() {
        assert!(as_ico(b"<html>no soy un icono</html>").is_none());
        assert!(ico_from_png(&[0; 40]).is_none());
    }

    #[test]
    fn icon_links_are_read_from_the_page_and_stay_on_https() {
        let html = r#"<link rel="stylesheet" href="/a.css"><LINK REL="shortcut icon" HREF="/fav.ico">
            <link href='//cdn.ejemplo.com/i.png?a=1&amp;b=2' rel='apple-touch-icon'><link rel="icon" href="http://inseguro/x.png">
            <link rel="icon" href="data:image/png;base64,AA=="><link rel=icon href=img/32.png>"#;
        assert_eq!(
            icon_links(html, "https://web.ejemplo.com/app?x=1"),
            vec![
                "https://web.ejemplo.com/fav.ico",
                "https://cdn.ejemplo.com/i.png?a=1&b=2",
                "https://web.ejemplo.com/img/32.png",
            ]
        );
        assert!(icon_links(html, "http://web.ejemplo.com").is_empty());
    }

    /// Descarga real, a mano: `cargo test --release real_service_icons -- --ignored --nocapture`.
    #[test]
    #[ignore]
    fn real_service_icons() {
        let out = std::env::var("UMBRAL_ICONOS").map(PathBuf::from).unwrap_or_else(|_| std::env::temp_dir().join("umbral-iconos"));
        std::fs::create_dir_all(&out).unwrap();
        for s in crate::services::SERVICES {
            match fetch(s.url) {
                Some(b) => {
                    println!("{}: {} px, {} bytes", s.id, as_ico(&b).unwrap().1, b.len());
                    std::fs::write(out.join(format!("{}.ico", s.id)), b).unwrap();
                }
                None => {
                    println!("{}: sin icono, se usara la inicial", s.id);
                    std::fs::write(out.join(format!("{}.ico", s.id)), letter(s.name, s.id)).unwrap();
                }
            }
        }
    }
}
