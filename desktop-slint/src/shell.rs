//! Arranque de SyncroUmbral como servicio residente: una sola instancia, bandeja del sistema y ventana bajo demanda.
//! Cerrar la ventana solo la oculta: el agente sigue recibiendo notificaciones desde la bandeja.

use crate::glue::{self, Ctx, SlintUi};
use crate::{boot, core as agent, discovery, server, AppWindow};
use slint::ComponentHandle;
use std::io::{Read, Write};
use std::net::{TcpListener, TcpStream};
use std::sync::Arc;

/// Puerto local que usa la copia en marcha para que una segunda orden de abrir solo muestre su ventana.
const SINGLE_PORT: u16 = 47601;

/// Registro de arranque (`startup.log`, máx. ~64 KB): si la app no llega a abrirse al iniciar Windows, aquí queda el motivo.
fn startlog(msg: &str) {
    let dir = std::env::var("APPDATA").map(std::path::PathBuf::from).unwrap_or_else(|_| std::env::temp_dir()).join("app.syncroapp.umbral");
    let _ = std::fs::create_dir_all(&dir);
    let file = dir.join("startup.log");
    if std::fs::metadata(&file).map(|m| m.len() > 64 * 1024).unwrap_or(false) {
        let _ = std::fs::remove_file(&file);
    }
    let now = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map_or(0, |d| d.as_secs());
    if let Ok(mut f) = std::fs::OpenOptions::new().create(true).append(true).open(&file) {
        let _ = writeln!(f, "{now} {msg}");
    }
}

/// Qué hacer con la marca `update-pending` (la deja el actualizador al reemplazar el programa).
#[derive(Debug, PartialEq, Eq)]
enum PendingStep {
    /// No hay actualización por confirmar.
    Nothing,
    /// Primer arranque de la versión nueva: se anota el intento número N.
    Continue(u32),
    /// El arranque anterior no llegó a estar listo: se vuelve a la versión anterior.
    Rollback,
}

/// El contenido de `update-pending` es «versión anterior\nintentos» (intentos = arranques que no llegaron a «listo»).
fn pending_step(content: Option<&str>) -> PendingStep {
    let Some(c) = content else { return PendingStep::Nothing };
    let tries = c.lines().nth(1).and_then(|x| x.trim().parse::<u32>().ok()).unwrap_or(0);
    if tries >= 1 {
        PendingStep::Rollback
    } else {
        PendingStep::Continue(tries + 1)
    }
}

/// Deja el ejecutable anterior (`.old`) en el lugar del actual (que pasa a `.bad`). Falso si no hay `.old`.
fn rollback_files(exe: &std::path::Path) -> std::io::Result<bool> {
    let old = exe.with_extension("old");
    if !old.exists() {
        return Ok(false);
    }
    let bad = exe.with_extension("bad");
    let _ = std::fs::remove_file(&bad);
    std::fs::rename(exe, &bad)?; // un ejecutable en marcha se puede renombrar
    if let Err(e) = std::fs::copy(&old, exe) {
        let _ = std::fs::rename(&bad, exe);
        return Err(e);
    }
    Ok(true)
}

pub fn run() {
    let background = std::env::args().any(|a| a == "--background");
    startlog(if background { "inicio en segundo plano" } else { "inicio" });
    // Contexto del lanzamiento (sin contraseñas ni argumentos): sirve para distinguir inicio automático de manual.
    startlog(&format!(
        "contexto: exe={} cwd={} usuario={} version={}",
        std::env::current_exe().map(|p| p.display().to_string()).unwrap_or_default(),
        std::env::current_dir().map(|p| p.display().to_string()).unwrap_or_default(),
        std::env::var("USERNAME").unwrap_or_default(),
        env!("CARGO_PKG_VERSION")
    ));
    std::panic::set_hook(Box::new(|info| startlog(&format!("PÁNICO: {info}"))));
    let dir_arg = boot::data_dir_arg();

    // `--send RUTA` (menú del Explorador): la copia en marcha recibe el archivo; si no hay, se envía cuando esta arranque.
    let send_arg: Option<String> = std::env::args().skip_while(|a| a != "--send").nth(1);
    // `--web=ID` (accesos directos del Escritorio): abrir solo ese servicio de mensajería.
    let web_arg = crate::shortcuts::service_arg(std::env::args());

    // `--updated-from=VERSION`: la lanza la versión anterior justo antes de cerrarse tras actualizar. Esa copia vieja aún
    // ocupa el puerto de instancia única unos instantes: hay que esperar a que lo suelte, no pedirle que se muestre.
    let mut updated_from: Option<String> = std::env::args().find_map(|a| a.strip_prefix("--updated-from=").map(str::to_string));
    // `--rolled-back=VERSION`: la lanza la versión nueva que no arrancó bien, tras devolver el programa anterior.
    let rolled_back: Option<String> = std::env::args().find_map(|a| a.strip_prefix("--rolled-back=").map(str::to_string));
    if let Some(v) = &rolled_back {
        startlog(&format!("arranque tras volver a la versión anterior (la {v} no arrancó bien)"));
    }
    if updated_from.is_some() || rolled_back.is_some() {
        if let Some(v) = &updated_from {
            startlog(&format!("arranque tras actualizar desde {v}"));
        }
        for _ in 0..40 {
            match TcpListener::bind(("127.0.0.1", SINGLE_PORT)) {
                Ok(l) => {
                    drop(l);
                    break;
                }
                Err(_) => std::thread::sleep(std::time::Duration::from_millis(250)),
            }
        }
    }

    // Una sola copia: si ya hay otra, se le pide mostrar la ventana y esta sale.
    // Si el puerto no se puede abrir y tampoco responde otra copia (al arrancar Windows otro programa puede tenerlo un momento),
    // se reintenta unos segundos y, si sigue sin poderse, se arranca igualmente sin esa protección en vez de salir en silencio.
    let listener = if dir_arg.is_none() {
        let mut found = None;
        for attempt in 0..6 {
            match TcpListener::bind(("127.0.0.1", SINGLE_PORT)) {
                Ok(l) => {
                    found = Some(l);
                    break;
                }
                Err(e) => {
                    if let Ok(mut s) = TcpStream::connect(("127.0.0.1", SINGLE_PORT)) {
                        // La copia en marcha podrá traer su ventana al frente (Windows solo lo permite si quien tiene el foco lo cede).
                        #[cfg(windows)]
                        unsafe {
                            windows_sys::Win32::UI::WindowsAndMessaging::AllowSetForegroundWindow(u32::MAX);
                        }
                        let _ = match (&send_arg, &web_arg) {
                            (Some(p), _) => s.write_all(format!("send\n{p}").as_bytes()),
                            (None, Some(id)) => s.write_all(format!("web\n{id}").as_bytes()),
                            (None, None) => s.write_all(b"show"),
                        };
                        startlog("ya había otra copia en marcha: se le pidió mostrar la ventana");
                        return;
                    }
                    startlog(&format!("el puerto {SINGLE_PORT} no está libre (intento {}): {e}", attempt + 1));
                    std::thread::sleep(std::time::Duration::from_secs(1));
                }
            }
        }
        if found.is_none() {
            startlog("se continúa sin comprobar copias duplicadas");
        }
        found
    } else {
        None
    };

    // Misma carpeta de datos que la versión Tauri (mismos móviles vinculados y claves): se puede cambiar de una a otra.
    let dir = match dir_arg {
        Some(p) => p,
        None => {
            let base = std::env::var("APPDATA").map(std::path::PathBuf::from).unwrap_or_else(|_| std::env::temp_dir());
            let d = base.join("app.syncroapp.umbral");
            boot::migrate_legacy_data(&d);
            crate::autostart::migrate_legacy_autostart();
            d
        }
    };
    let _ = std::fs::create_dir_all(&dir);
    // Última versión que se ejecutó: si cambió (actualizador antiguo que relanza en segundo plano, o instalador encima),
    // también se avisa de la actualización. Solo hacia una versión mayor; la primera ejecución no avisa.
    {
        let file = dir.join("last-version");
        let current = env!("CARGO_PKG_VERSION");
        if updated_from.is_none() {
            if let Ok(prev) = std::fs::read_to_string(&file) {
                let prev = prev.trim().to_string();
                if !prev.is_empty() && crate::glue::is_newer(current, &prev) {
                    startlog(&format!("versión nueva detectada al arrancar: {prev} -> {current}"));
                    updated_from = Some(prev);
                }
            }
        }
        let _ = std::fs::write(&file, current);
    }
    // Vuelta atrás automática: tras una actualización queda la marca `update-pending`. Se borra al llegar a «listo»; si el
    // arranque anterior no llegó, esta copia (la nueva, rota) deja el programa anterior (`.old`) y lo vuelve a abrir.
    let pending_path = dir.join("update-pending");
    if boot::data_dir_arg().is_none() {
        let content = std::fs::read_to_string(&pending_path).ok();
        let prev = content.as_deref().and_then(|c| c.lines().next()).unwrap_or("").trim().to_string();
        match pending_step(content.as_deref()) {
            PendingStep::Nothing => {}
            PendingStep::Continue(n) => {
                let _ = std::fs::write(&pending_path, format!("{prev}\n{n}"));
            }
            PendingStep::Rollback => {
                startlog("la versión nueva no llegó a estar lista en el arranque anterior: se vuelve a la versión anterior");
                let exe = std::env::current_exe().unwrap_or_default();
                let _ = std::fs::remove_file(&pending_path);
                match rollback_files(&exe) {
                    Ok(true) => {
                        if !prev.is_empty() {
                            let _ = std::fs::write(dir.join("last-version"), &prev);
                        }
                        startlog("versión anterior restaurada; se vuelve a abrir");
                        drop(listener); // la anterior no espera: el puerto de instancia única tiene que estar libre
                        let _ = std::process::Command::new(&exe).arg(format!("--rolled-back={}", env!("CARGO_PKG_VERSION"))).spawn();
                        return;
                    }
                    Ok(false) => startlog("no hay copia de la versión anterior (.old): se continúa con esta"),
                    Err(e) => startlog(&format!("no se pudo volver a la versión anterior: {e}")),
                }
            }
        }
    }
    if boot::data_dir_arg().is_none() {
        let marker = dir.join("autostart-default");
        // Una copia suelta no se activa sola (la entrada la pone el instalador, o el usuario desde Ajustes).
        if !marker.exists() && !crate::autostart::running_loose_copy() {
            let _ = crate::autostart::set_autostart(true);
            let _ = std::fs::write(&marker, "1");
        }
        // Verifica (y repara si hace falta) la entrada de inicio en cada arranque, sin recrearla si el usuario la quitó.
        startlog(&crate::autostart::repair_autostart());
    }

    let rt = tokio::runtime::Builder::new_multi_thread()
        .worker_threads(2)
        .enable_all()
        .build()
        .expect("no se pudo crear el motor asíncrono");

    // Al iniciar sesión, el sistema (claves, disco) puede tardar unos segundos: se reintenta antes de rendirse.
    let (core, tls) = {
        let mut tries = 0;
        loop {
            match boot::init(&dir) {
                Ok(x) => break x,
                Err(e) => {
                    tries += 1;
                    startlog(&format!("no se pudo iniciar el agente (intento {tries}): {e}"));
                    if tries >= 8 {
                        return;
                    }
                    std::thread::sleep(std::time::Duration::from_secs(3));
                }
            }
        }
    };
    // El PC se anuncia en la red para que el móvil lo encuentre aunque cambie la IP.
    let _mdns = discovery::advertise(agent::PORT, &core.tls_fp);

    let win = {
        let mut tries = 0;
        loop {
            match AppWindow::new() {
                Ok(w) => break w,
                Err(e) => {
                    tries += 1;
                    startlog(&format!("no se pudo crear la ventana (intento {tries}): {e}"));
                    if tries >= 8 {
                        return;
                    }
                    std::thread::sleep(std::time::Duration::from_secs(3));
                }
            }
        }
    };
    let ctx = Ctx::new(core.clone(), rt.handle().clone(), win.as_weak());
    let ui = SlintUi(ctx.clone());
    glue::wire(&win, &ctx);
    glue::set_main(win.as_weak());

    rt.spawn(crate::appwin::awake_keeper(core.clone()));
    rt.spawn(server::run(ui, core.clone(), tls));

    // Otra copia pide mostrar la ventana o enviar un archivo.
    let ctx3 = ctx.clone();
    if let Some(l) = listener {
        std::thread::spawn(move || {
            for conn in l.incoming().flatten() {
                let mut conn = conn;
                let _ = conn.set_read_timeout(Some(std::time::Duration::from_secs(1)));
                let mut msg = Vec::new();
                let _ = conn.take(32 * 1024).read_to_end(&mut msg);
                let msg = String::from_utf8_lossy(&msg).into_owned();
                if let Some(path) = msg.strip_prefix("send\n") {
                    let (ctx, path) = (ctx3.clone(), path.to_string());
                    let _ = slint::invoke_from_event_loop(move || glue::queue_send(&ctx, path));
                } else if let Some(id) = msg.strip_prefix("web\n").filter(|id| crate::shortcuts::valid_id(id)) {
                    let (ctx, id) = (ctx3.clone(), id.to_string());
                    let _ = slint::invoke_from_event_loop(move || ctx.open_service(&id));
                } else if !msg.is_empty() {
                    let _ = slint::invoke_from_event_loop(glue::show_main);
                }
            }
        });
    }

    // El icono debe vivir mientras corra el bucle de eventos.
    let tray = make_tray(ctx.clone());
    TRAY.with(|t| *t.borrow_mut() = tray);

    win.window().on_close_requested(|| slint::CloseRequestResponse::HideWindow);

    // Arrastrar archivos desde el Explorador sobre la ventana: se envían a la carpeta del móvil abierta.
    {
        use slint::winit_030::{winit::event::WindowEvent, EventResult, WinitWindowAccessor};
        let c = ctx.clone();
        let wk = win.as_weak();
        win.window().on_winit_window_event(move |_, ev| {
            // Mientras se arrastra un archivo sobre la ventana, la zona de envío del panel derecho se ilumina.
            let drag = match ev {
                WindowEvent::HoveredFile(_) => Some(true),
                WindowEvent::HoveredFileCancelled | WindowEvent::DroppedFile(_) => Some(false),
                _ => None,
            };
            if let (Some(on), Some(w)) = (drag, wk.upgrade()) {
                w.set_dragging(on);
            }
            if let WindowEvent::DroppedFile(p) = ev {
                glue::queue_send(&c, p.to_string_lossy().into_owned());
            }
            EventResult::Propagate
        });
    }
    ctx.push_state();
    ctx.start_photo_backup();
    ctx.start_update_check();
    if let Some(p) = send_arg {
        glue::queue_send(&ctx, p);
    }
    if boot::data_dir_arg().is_none() {
        ctx.upgrade_shortcuts();
    }
    if let Some(id) = web_arg {
        ctx.open_service_when_ready(id);
    }
    // Resto de una actualización anterior.
    if let Ok(exe) = std::env::current_exe() {
        let _ = std::fs::remove_file(exe.with_extension("old"));
    }
    let _timer = glue::start_timers(&ctx);
    // Solo para pruebas (feature `selftest`): desbloquear con una clave y abrir una página sin teclado ni ratón.
    #[cfg(feature = "selftest")]
    {
        let arg = |k: &str| std::env::args().find_map(|a| a.strip_prefix(k).map(str::to_string));
        if let Some(pw) = arg("--test-unlock=") {
            let page: i32 = arg("--test-page=").and_then(|p| p.parse().ok()).unwrap_or(0);
            if std::env::args().any(|a| a == "--test-notif") {
                // Notificaciones de prueba (un mensaje con respuesta y una llamada entrante) para ver tarjetas y ventana emergente.
                let (c, ctx2) = (core.clone(), ctx.clone());
                std::thread::spawn(move || {
                    std::thread::sleep(std::time::Duration::from_millis(2500));
                    let ui = SlintUi(ctx2);
                    let now = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map_or(0, |d| d.as_millis() as u64);
                    c.push_notif(&ui, &serde_json::json!({"key":"k1","pkg":"com.whatsapp","app":"WhatsApp","title":"Ana","text":"¿Nos vemos a las 6?","when":now,"actions":[{"index":0,"title":"Responder","reply":true,"hint":"Responder a Ana"}]}));
                    if std::env::args().any(|a| a == "--test-one") {
                        return; // un solo aviso: el caso de la ventana recién creada
                    }
                    c.push_notif(&ui, &serde_json::json!({"key":"k3","pkg":"com.google","app":"Mensajes","title":"Google","text":"G-482913 es tu código de verificación","when":now,"actions":[]}));
                    c.push_notif(&ui, &serde_json::json!({"key":"k2","pkg":"com.whatsapp","app":"WhatsApp","title":"Carlos","text":"Llamada de voz","when":now,"call":true,"incoming":true,"actions":[]}));
                });
            }
            let w = win.as_weak();
            slint::Timer::single_shot(std::time::Duration::from_millis(800), move || {
                if let Some(w) = w.upgrade() {
                    w.invoke_unlock(pw.clone().into());
                    w.set_page(page);
                    w.invoke_page_changed(page);
                    if std::env::args().any(|a| a == "--test-qr") {
                        w.invoke_make_qr();
                    }
                }
            });
            // Datos inventados para ver la galería y los paneles de archivos con muchas miniaturas, sin móvil.
            if std::env::args().any(|a| a == "--test-fake") {
                let w = win.as_weak();
                slint::Timer::single_shot(std::time::Duration::from_millis(2500), move || {
                    use crate::{AlbumItem, FileItem, Photo};
                    use slint::{Model, ModelRc, Rgba8Pixel, SharedPixelBuffer, VecModel};
                    let Some(w) = w.upgrade() else { return };
                    let mk = |i: u32| {
                        let mut b = SharedPixelBuffer::<Rgba8Pixel>::new(64, 64);
                        for (n, p) in b.make_mut_slice().iter_mut().enumerate() {
                            *p = Rgba8Pixel { r: ((i * 37) % 255) as u8, g: ((n as u32 % 64) * 4) as u8, b: ((n as u32 / 64) * 4) as u8, a: 255 };
                        }
                        slint::Image::from_rgba8(b)
                    };
                    let photos: Vec<Photo> = (0..90u32)
                        .map(|i| Photo { path: format!("p{i}").into(), name: format!("foto{i}").into(), video: i % 7 == 0, selected: i % 5 == 0, has_thumb: true, thumb: mk(i) })
                        .collect();
                    w.set_photos(ModelRc::new(VecModel::from(photos)));
                    let albums: Vec<AlbumItem> = ["Screenshots", "Instagram", "WhatsApp", "Camera", "PokemonGO", "Facebook", "Almacenamiento", "Download", "Syncrodomi", "Pictures"]
                        .iter()
                        .map(|n| AlbumItem { name: (*n).into(), count: 12, selected: false })
                        .collect();
                    w.set_albums(ModelRc::new(VecModel::from(albums)));
                    w.set_gallery_message("36 de 843".into());
                    let files: Vec<FileItem> = (0..60u32)
                        .map(|i| FileItem {
                            name: if i % 4 == 0 { format!("Documento_20261106112002121436905{i}.pdf") } else { format!("IMG_2026{i}.jpg") }.into(),
                            meta: "9.1 KB  01/11/2026".into(),
                            dir: i < 3,
                            selected: i % 6 == 0,
                            kind: if i % 4 == 0 { 0 } else { 1 },
                            has_thumb: i % 4 != 0 && i >= 3,
                            thumb: mk(i),
                        })
                        .collect();
                    w.set_phone_message("".into());
                    w.set_phone_path("Almacenamiento interno/Download".into());
                    w.set_phone_files(ModelRc::new(VecModel::from(files)));
                    if std::env::args().any(|a| a == "--test-grid") {
                        w.set_phone_grid(true);
                        w.set_pc_grid(true);
                    }
                    let _ = w.get_photos().row_count();
                });
            }
        }
    }
    // Tras actualizar siempre se muestra la ventana (aunque venga con --background de un actualizador antiguo) y se abre
    // el panel de novedades: el usuario tiene que ver qué cambió.
    if let Some(v) = &updated_from {
        win.set_updated_text(format!("SyncroUmbral se actualizó a la versión {} (antes {v}).", env!("CARGO_PKG_VERSION")).into());
        win.set_whats_new(crate::glue::whats_new_text(env!("CARGO_PKG_VERSION")).into());
    }
    if let Some(v) = &rolled_back {
        ctx.status(format!("La versión {v} no arrancó bien y se restauró la anterior ({}).", env!("CARGO_PKG_VERSION")));
    }
    if !background || updated_from.is_some() || rolled_back.is_some() {
        let _ = win.show();
    }
    // Llegó a estar lista: la actualización queda confirmada.
    let _ = std::fs::remove_file(&pending_path);
    startlog("listo");
    let _ = slint::run_event_loop_until_quit();
    // Salida voluntaria (menú «Salir», actualización): el vigilante no debe bloquear Windows.
    ctx.guard.disarm();
    startlog("cierre normal");
    ctx.edge_close_all();
    // Salir no deja abiertas las ventanas que controlan el móvil.
    if let Some(closing) = crate::appwin::close_all(&ctx.core.app_windows) {
        let _ = closing.join();
    }
}

fn icon() -> Option<tray_icon::Icon> {
    let mut reader = png::Decoder::new(std::io::Cursor::new(include_bytes!("../../desktop/src-tauri/icons/32x32.png")))
        .read_info()
        .ok()?;
    let mut buf = vec![0; reader.output_buffer_size()];
    let info = reader.next_frame(&mut buf).ok()?;
    buf.truncate(info.buffer_size());
    tray_icon::Icon::from_rgba(buf, info.width, info.height).ok()
}

fn make_tray(ctx: Arc<Ctx>) -> Option<tray_icon::TrayIcon> {
    use tray_icon::menu::MenuEvent;
    use tray_icon::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};

    let menu = tray_menu(&ctx.favorites())?;
    MenuEvent::set_event_handler(Some(move |e: MenuEvent| {
        let id: &str = e.id.as_ref();
        if id == TRAY_OPEN {
            let _ = slint::invoke_from_event_loop(glue::show_main);
        } else if id == TRAY_LOCK {
            let ctx = ctx.clone();
            ctx.core.lock_now();
            ctx.core.notify(&SlintUi(ctx.clone()));
        } else if id == TRAY_QUIT {
            let _ = slint::invoke_from_event_loop(|| {
                let _ = slint::quit_event_loop();
            });
        } else if let Some(service) = id.strip_prefix(TRAY_WEB) {
            let (ctx, service) = (ctx.clone(), service.to_string());
            let _ = slint::invoke_from_event_loop(move || ctx.open_service(&service));
        }
    }));
    TrayIconEvent::set_event_handler(Some(|e: TrayIconEvent| {
        if let TrayIconEvent::Click { button: MouseButton::Left, button_state: MouseButtonState::Up, .. } = e {
            let _ = slint::invoke_from_event_loop(glue::show_main);
        }
    }));

    let mut b = TrayIconBuilder::new()
        .with_tooltip("SyncroUmbral")
        .with_menu(Box::new(menu))
        .with_menu_on_left_click(false);
    if let Some(i) = icon() {
        b = b.with_icon(i);
    }
    let tray = b.build().ok()?;
    Some(tray)
}

const TRAY_OPEN: &str = "umbral-abrir";
const TRAY_LOCK: &str = "umbral-bloquear";
const TRAY_QUIT: &str = "umbral-salir";
const TRAY_WEB: &str = "web:";

/// Menú junto al reloj: primero los accesos directos elegidos y debajo las órdenes de siempre.
fn tray_menu(favorites: &[(String, String)]) -> Option<tray_icon::menu::Menu> {
    use tray_icon::menu::{Menu, MenuItem, PredefinedMenuItem};
    let menu = Menu::new();
    for (id, name) in favorites {
        menu.append(&MenuItem::with_id(format!("{TRAY_WEB}{id}"), name, true, None)).ok()?;
    }
    if !favorites.is_empty() {
        menu.append(&PredefinedMenuItem::separator()).ok()?;
    }
    for (id, label) in [(TRAY_OPEN, "Abrir SyncroUmbral"), (TRAY_LOCK, "Bloquear ahora"), (TRAY_QUIT, "Salir")] {
        menu.append(&MenuItem::with_id(id, label, true, None)).ok()?;
    }
    Some(menu)
}

thread_local! {
    /// El icono de la bandeja vive en el hilo de la interfaz mientras corre el programa.
    static TRAY: std::cell::RefCell<Option<tray_icon::TrayIcon>> = const { std::cell::RefCell::new(None) };
}

/// Rehace el menú de la bandeja tras cambiar los accesos directos (solo desde el hilo de la interfaz).
pub fn refresh_tray(ctx: &Arc<Ctx>) {
    TRAY.with(|t| {
        if let (Some(tray), Some(menu)) = (t.borrow().as_ref(), tray_menu(&ctx.favorites())) {
            tray.set_menu(Some(Box::new(menu)));
        }
    });
}


#[cfg(test)]
mod rollback_tests {
    use super::{pending_step, rollback_files, PendingStep};

    #[test]
    fn marca_de_actualizacion_pendiente() {
        assert_eq!(pending_step(None), PendingStep::Nothing);
        assert_eq!(pending_step(Some("0.7.3\n0")), PendingStep::Continue(1));
        assert_eq!(pending_step(Some("0.7.3")), PendingStep::Continue(1));
        assert_eq!(pending_step(Some("0.7.3\n1")), PendingStep::Rollback);
        assert_eq!(pending_step(Some("0.7.3\n2")), PendingStep::Rollback);
    }

    #[test]
    fn vuelve_al_programa_anterior() {
        let d = std::env::temp_dir().join(format!("umbral-rollback-{}", std::process::id()));
        std::fs::create_dir_all(&d).unwrap();
        let exe = d.join("syncroumbral.exe");
        std::fs::write(&exe, b"NUEVA").unwrap();
        // sin .old no hay a qué volver
        assert!(!rollback_files(&exe).unwrap());
        assert_eq!(std::fs::read(&exe).unwrap(), b"NUEVA");
        // con .old: el ejecutable pasa a ser el anterior y el roto queda como .bad
        std::fs::write(d.join("syncroumbral.old"), b"ANTERIOR").unwrap();
        assert!(rollback_files(&exe).unwrap());
        assert_eq!(std::fs::read(&exe).unwrap(), b"ANTERIOR");
        assert_eq!(std::fs::read(d.join("syncroumbral.bad")).unwrap(), b"NUEVA");
        let _ = std::fs::remove_dir_all(&d);
    }
}
