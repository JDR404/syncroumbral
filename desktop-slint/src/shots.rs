//! Capturas de la interfaz con datos inventados: dibuja la ventana en memoria (sin abrirla) a cualquier tamaño y escala.
//! Uso: `SHOTS_DIR=carpeta cargo test --release capturas -- --ignored --exact shots::capturas`.

use crate::*;
use slint::platform::software_renderer::{MinimalSoftwareWindow, RepaintBufferType};
use slint::platform::{Platform, WindowAdapter, WindowEvent};
use slint::{ComponentHandle, Model, ModelRc, Rgb8Pixel, VecModel};
use std::cell::RefCell;
use std::rc::Rc;
use std::sync::atomic::{AtomicU64, Ordering};

static CLOCK: AtomicU64 = AtomicU64::new(0);

thread_local! {
    static LAST: RefCell<Option<Rc<MinimalSoftwareWindow>>> = const { RefCell::new(None) };
}

struct Offscreen;

impl Platform for Offscreen {
    fn create_window_adapter(&self) -> Result<Rc<dyn WindowAdapter>, slint::PlatformError> {
        let w = MinimalSoftwareWindow::new(RepaintBufferType::NewBuffer);
        LAST.with(|l| *l.borrow_mut() = Some(w.clone()));
        Ok(w)
    }
    fn duration_since_start(&self) -> std::time::Duration {
        std::time::Duration::from_millis(CLOCK.load(Ordering::SeqCst))
    }
}

fn model<T: Clone + 'static>(v: Vec<T>) -> ModelRc<T> {
    ModelRc::new(VecModel::from(v))
}

/// Imagen inventada (degradado) para miniaturas e iconos.
fn swatch(w: u32, h: u32, seed: u32) -> slint::Image {
    let mut buf = slint::SharedPixelBuffer::<slint::Rgba8Pixel>::new(w, h);
    let base = [(seed * 67 % 200) as u8 + 30, (seed * 131 % 180) as u8 + 40, (seed * 29 % 170) as u8 + 60];
    for (i, p) in buf.make_mut_slice().iter_mut().enumerate() {
        let t = ((i as u32 / w) * 90 / h) as u8;
        *p = slint::Rgba8Pixel { r: base[0].saturating_add(t / 2), g: base[1].saturating_sub(t / 2), b: base[2].saturating_add(t), a: 255 };
    }
    slint::Image::from_rgba8(buf)
}

pub fn fill(w: &AppWindow) {
    w.set_locked(false);
    w.set_has_password(true);
    w.set_present(true);
    w.set_device("Teléfono de prueba".into());
    w.set_device_sub("Conectado · 76%".into());
    w.set_battery(76);
    w.set_charging(true);
    w.set_app_version(env!("CARGO_PKG_VERSION").into());

    let names = ["Documentos", "Descargas", "Fotos de las vacaciones en la costa", "Proyectos", "informe-trimestral-de-ventas-version-final-revisada.pdf", "video.mp4", "foto-001.jpg", "notas.txt", "presupuesto 2027.xlsx", "copia.zip", "música", "captura.png"];
    let files = |seed: u32| -> Vec<FileItem> {
        names.iter().cycle().take(24).enumerate().map(|(i, n)| {
            let dir = !n.contains('.');
            let kind = if n.ends_with(".jpg") || n.ends_with(".png") { 1 } else if n.ends_with(".mp4") { 2 } else { 0 };
            FileItem { name: (*n).into(), meta: if dir { "".into() } else { "1,4 MB · 12/12/2026".into() }, dir, selected: i == 4, kind, has_thumb: kind == 1, thumb: swatch(48, 48, seed + i as u32) }
        }).collect()
    };
    w.set_pc_files(model(files(1)));
    w.set_phone_files(model(files(9)));
    w.set_pc_path("C:\\Usuarios\\Ejemplo\\Documentos\\Trabajo".into());
    w.set_phone_path("Almacenamiento interno".into());
    w.set_pc_footer("24 elementos".into());
    w.set_phone_footer("24 elementos".into());

    let notif = |k: &str, app: &str, title: &str, text: &str, call: bool, reply: i32, code: &str| Notif {
        key: k.into(), app: app.into(), title: title.into(), text: text.into(), time: "hace 3 min".into(), call, incoming: call, reply_index: reply,
        reply_hint: "Responder".into(), code: code.into(), actions: model(vec![]),
    };
    w.set_notifs(model(vec![
        notif("1", "Mensajes", "Ana Ejemplo", "¿Nos vemos mañana a las diez en la entrada principal del edificio? Lleva los documentos que quedaron pendientes, por favor.", false, 0, ""),
        notif("2", "Teléfono", "Carlos Demostración", "", true, -1, ""),
        notif("3", "Banco de prueba", "Verificación", "Tu código es 482913. No lo compartas.", false, -1, "482913"),
        notif("4", "Calendario", "Reunión de equipo", "Empieza en 15 minutos", false, -1, ""),
        notif("5", "Música", "Canción inventada", "Artista ficticio", false, -1, ""),
    ]));

    w.set_photos(model((0..40).map(|i| Photo { path: "".into(), name: "foto".into(), video: i % 7 == 3, selected: i == 2, has_thumb: true, thumb: swatch(96, 96, i) }).collect()));
    w.set_albums(model(["Cámara", "Capturas de pantalla", "Descargas", "WhatsApp Images", "Viaje de ejemplo"].iter().map(|n| AlbumItem { name: (*n).into(), count: 120, selected: false }).collect()));
    w.set_gallery_selected(1);

    let people = ["Ana Ejemplo", "Carlos Demostración", "María de los Ángeles Nombre Muy Largo de Prueba", "85000", "Soporte ficticio"];
    w.set_threads(model((0..14).map(|i| ThreadItem {
        title: people[i % people.len()].into(), address: "000".into(),
        snippet: if i % 3 == 1 { "Primera línea del mensaje\n✅ Segunda línea\n✅ Tercera línea".into() } else { "Este es un mensaje de ejemplo bastante largo para comprobar el recorte".into() },
        time: "hace 2 d".into(), unread: i % 4 == 0,
    }).collect()));
    w.set_messages(model((0..8).map(|i| MsgItem {
        text: match i % 4 {
            0 => "Hola, ¿cómo estás? 👋".into(),
            1 => "Muy bien. Te escribo para confirmar la cita de mañana. Si no puedes asistir, avísame con tiempo para buscar otra fecha que nos sirva a los dos.".into(),
            2 => "Perfecto".into(),
            _ => "Lista:\n1. Documentos\n2. Fotos\n3. https://ejemplo.invalid/enlace-largo".into(),
        },
        mine: i % 2 == 1, time: "hace 1 d".into(),
    }).collect()));
    w.set_sms_selected(2);
    w.set_sms_title(people[2].into());

    w.set_contacts(model((0..20).map(|i| ContactItem { name: people[i % 3].into(), number: "000 000 0000".into() }).collect()));
    w.set_call_log(model((0..20).map(|i| CallItem { title: people[i % 3].into(), detail: "Entrante · ayer · 2 min".into(), number: "000".into(), kind: (i % 3) as i32 + 1 }).collect()));

    let apps = ["Calculadora", "Cámara", "Reloj", "Un nombre de aplicación bastante largo", "Correo", "Mapas", "Notas", "Tienda"];
    w.set_apps(model((0..48).map(|i| AppItem { pkg: format!("app.{i}").into(), label: apps[i % apps.len()].into(), system: false, open: i == 3, has_icon: true, icon: swatch(52, 52, i as u32 * 5) }).collect()));
    w.set_app_selected(1);
    w.set_advanced(true);

    w.set_services(model(["WhatsApp", "Instagram", "Facebook", "Messenger", "Telegram", "Mensajes de Google (SMS y RCS)", "Discord", "Slack", "X (Twitter)", "Mi servicio propio con nombre largo"]
        .iter().enumerate().map(|(i, n)| ServiceItem { id: format!("s{i}").into(), name: (*n).into(), url: "https://ejemplo.invalid".into(), initial: n[..1].into(), has_session: i < 4, custom: i == 9, shortcut: i == 0 }).collect()));

    w.set_devices(model(vec![DeviceItem { id: "1".into(), name: "Teléfono de prueba".into() }]));
    w.set_tools_text("adb: instalado (1.0.41). scrcpy: instalado.".into());
    w.set_disk_text("Total: 1,5 GB. Sesiones de mensajería: 1,4 GB.".into());
    w.set_autostart_status("Activo: SyncroUmbral arrancará solo al iniciar sesión en Windows.".into());
    w.set_adb_ok(true);
    w.set_scrcpy_ok(true);
}

fn save(path: &std::path::Path, width: u32, height: u32, buf: &[Rgb8Pixel]) {
    let out = std::fs::File::create(path).unwrap();
    let mut enc = png::Encoder::new(std::io::BufWriter::new(out), width, height);
    enc.set_color(png::ColorType::Rgb);
    enc.set_depth(png::BitDepth::Eight);
    let bytes: Vec<u8> = buf.iter().flat_map(|p| [p.r, p.g, p.b]).collect();
    enc.write_header().unwrap().write_image_data(&bytes).unwrap();
}

pub fn render(w: &AppWindow, width: u32, height: u32, scale: f32, path: &std::path::Path) {
    let win = LAST.with(|l| l.borrow().clone()).unwrap();
    win.dispatch_event(WindowEvent::ScaleFactorChanged { scale_factor: scale });
    win.set_size(slint::PhysicalSize::new(width, height));
    win.dispatch_event(WindowEvent::Resized { size: slint::LogicalSize::new(width as f32 / scale, height as f32 / scale) });
    let mut buf = vec![Rgb8Pixel::default(); (width * height) as usize];
    for _ in 0..3 {
        CLOCK.fetch_add(1000, Ordering::SeqCst);
        slint::platform::update_timers_and_animations();
        w.window().request_redraw();
        win.draw_if_needed(|r| {
            r.render(&mut buf, width as usize);
        });
    }
    save(path, width, height, &buf);
}

/// Nombre, ancho y alto físicos, y escala de Windows.
const SIZES: [(&str, u32, u32, f32); 10] = [
    ("1024", 1024, 768, 1.0), ("1280", 1280, 720, 1.0), ("1366", 1366, 768, 1.0), ("1600", 1600, 900, 1.0), ("1920", 1920, 1080, 1.0),
    ("2560", 2560, 1440, 1.0), ("ultra", 3440, 1440, 1.0), ("4k150", 3840, 2160, 1.5), ("fhd125", 1920, 1080, 1.25), ("fhd200", 1920, 1080, 2.0),
];

pub const PAGES: [(&str, i32); 8] = [("archivos", 0), ("notificaciones", 1), ("galeria", 2), ("llamadas", 3), ("aplicaciones", 4), ("mensajeria", 5), ("ajustes", 6), ("sms", 7)];

#[test]
#[ignore]
fn capturas() {
    let Ok(dir) = std::env::var("SHOTS_DIR") else { return };
    let dir = std::path::PathBuf::from(dir);
    std::fs::create_dir_all(&dir).unwrap();
    slint::platform::set_platform(Box::new(Offscreen)).unwrap();
    let w = AppWindow::new().unwrap();
    fill(&w);
    w.show().unwrap();
    let main_window = LAST.with(|l| l.borrow().clone()).unwrap();
    let paint = |dark: bool, accent: u8, text: f32, density: i32| {
        let t = w.global::<Theme>();
        crate::appearance::apply(&t, &crate::appearance::palette(dark, accent, None));
        t.set_text_scale(text);
        t.set_density(density);
        w.invoke_apply_scheme();
    };
    let shot = |name: String, width: u32, height: u32, scale: f32| render(&w, width, height, scale, &dir.join(format!("{name}.png")));
    paint(true, 0, 1.0, 1);
    for (name, page) in PAGES {
        w.set_page(page);
        for (tag, width, height, scale) in SIZES {
            shot(format!("{name}-{tag}"), width, height, scale);
        }
    }
    // Todas las categorías de ajustes, en claro, con texto grande y densidad amplia, y con otro acento.
    w.set_page(6);
    for tab in 0..7 {
        w.set_settings_tab(tab);
        shot(format!("ajuste{tab}-1366"), 1366, 768, 1.0);
    }
    paint(false, 0, 1.0, 1);
    for (name, page) in PAGES {
        w.set_page(page);
        shot(format!("claro-{name}"), 1366, 768, 1.0);
    }
    paint(true, 5, 1.3, 2);
    for (name, page) in PAGES {
        w.set_page(page);
        shot(format!("grande-{name}"), 1366, 768, 1.0);
    }
    paint(false, 4, 0.9, 0);
    w.set_page(0);
    shot("compacta".into(), 1280, 720, 1.0);
    // Sin teléfono y sin modo completo, diálogos, cuadrícula y pantalla de bloqueo.
    paint(true, 0, 1.0, 1);
    w.set_present(false);
    w.set_battery(-1);
    w.set_advanced(false);
    w.set_pc_grid(true);
    w.set_phone_files(model(vec![]));
    w.set_phone_message("El móvil no está conectado.".into());
    w.set_transfer_text("Enviando informe.pdf (2 de 5)".into());
    w.set_transfer_active(true);
    w.set_transfer_frac(0.4);
    w.set_status("Portapapeles enviado al móvil".into());
    w.set_page(0);
    shot("sin-movil-archivos".into(), 1366, 768, 1.0);
    w.set_dragging(true);
    shot("arrastrando".into(), 1366, 768, 1.0);
    w.set_dragging(false);
    w.set_status("".into());
    w.set_page(4);
    shot("sin-modo-completo".into(), 1024, 768, 1.0);
    w.set_apps(model(vec![]));
    w.set_notifs(model(vec![]));
    w.set_page(1);
    shot("sin-notificaciones".into(), 1366, 768, 1.0);
    w.set_whats_new("Nuevo diseño.\n".repeat(30).into());
    shot("novedades".into(), 1366, 768, 1.0);
    w.set_whats_new("".into());
    w.set_locked(true);
    w.set_lock_hint("Esperando a tu móvil. Se abrirá solo cuando esté en la red.".into());
    shot("bloqueo".into(), 1366, 768, 1.0);
    // Con el ratón: diálogo de añadir, menú de un servicio y globo de ayuda. Los clics se comprueban, no solo se dibujan.
    w.set_locked(false);
    fill(&w);
    w.set_status("".into());
    w.set_transfer_text("".into());
    w.set_transfer_active(false);
    w.set_page(5);
    let opened = Rc::new(std::cell::Cell::new(0));
    let o = opened.clone();
    w.on_web_open(move |_| o.set(o.get() + 1));
    shot("raton-antes".into(), 1366, 768, 1.0);
    click(&w, 690.0, 176.0);
    assert_eq!(opened.get(), 1, "«Abrir» responde dentro de la zona desplazable");
    click(&w, 1250.0, 103.0);
    shot("raton-dialogo".into(), 1366, 768, 1.0);
    click(&w, 690.0, 176.0);
    assert_eq!(opened.get(), 1, "con el diálogo abierto no se pulsa lo de debajo");
    shot("raton-cerrado".into(), 1366, 768, 1.0);
    CLOCK.fetch_add(2000, Ordering::SeqCst);
    click(&w, 690.0, 176.0);
    assert_eq!(opened.get(), 2, "un solo clic fuera cierra el diálogo");
    // Escape también lo cierra.
    click(&w, 1250.0, 103.0);
    CLOCK.fetch_add(2000, Ordering::SeqCst);
    w.window().dispatch_event(WindowEvent::KeyPressed { text: slint::platform::Key::Escape.into() });
    tick();
    click(&w, 690.0, 176.0);
    assert_eq!(opened.get(), 3, "Escape cierra el diálogo");
    click(&w, 759.0, 177.0);
    shot("raton-menu".into(), 1366, 768, 1.0);
    click(&w, 40.0, 20.0);
    hover(&w, 1270.0, 34.0);
    shot("raton-globo".into(), 1366, 768, 1.0);

    // En reposo ninguna pantalla pide volver a dibujarse (no hay animaciones permanentes).
    let main = main_window;
    for (name, page) in PAGES {
        w.set_page(page);
        render(&w, 1366, 768, 1.0, &dir.join("reposo.png"));
        let mut buf = vec![Rgb8Pixel::default(); 1366 * 768];
        tick();
        main.draw_if_needed(|r| { r.render(&mut buf, 1366); });
        tick();
        assert!(!main.draw_if_needed(|r| { r.render(&mut buf, 1366); }), "{name} se redibuja en reposo");
    }
    let _ = std::fs::remove_file(dir.join("reposo.png"));

    // Ventana emergente, con las medidas que calcula glue.rs.
    let toast = ToastWindow::new().unwrap();
    let win = LAST.with(|l| l.borrow().clone()).unwrap();
    let all: Vec<Notif> = w.get_notifs().iter().take(3).collect();
    for (tag, scale) in [("normal", 1.0f32), ("grande", 1.3)] {
        toast.global::<Theme>().set_text_scale(scale);
        toast.set_items(model(all.clone()));
        toast.invoke_apply_scheme();
        let height: f32 = all.iter().map(|n| 76.0 * scale + if n.reply_index >= 0 { 46.0 } else { 0.0 } + if n.call { 48.0 } else { 0.0 } + if n.code.is_empty() { 0.0 } else { 42.0 }).sum::<f32>() + 4.0;
        toast.show().unwrap();
        win.set_size(slint::PhysicalSize::new(400, height as u32));
        let mut buf = vec![Rgb8Pixel::default(); 400 * height as usize];
        for _ in 0..3 {
            tick();
            toast.window().request_redraw();
            win.draw_if_needed(|r| { r.render(&mut buf, 400); });
        }
        save(&dir.join(format!("emergente-{tag}.png")), 400, height as u32, &buf);
    }
}

fn tick() {
    CLOCK.fetch_add(300, Ordering::SeqCst);
    slint::platform::update_timers_and_animations();
}

fn hover(w: &AppWindow, x: f32, y: f32) {
    w.window().dispatch_event(WindowEvent::PointerMoved { position: slint::LogicalPosition::new(x, y) });
}

fn click(w: &AppWindow, x: f32, y: f32) {
    let (position, button) = (slint::LogicalPosition::new(x, y), slint::platform::PointerEventButton::Left);
    hover(w, x, y);
    // Las zonas desplazables retienen la pulsación un momento: el reloj tiene que avanzar.
    w.window().dispatch_event(WindowEvent::PointerPressed { position, button });
    tick();
    w.window().dispatch_event(WindowEvent::PointerReleased { position, button });
    tick();
}
