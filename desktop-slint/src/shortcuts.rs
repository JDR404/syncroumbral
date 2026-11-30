//! Accesos directos a un servicio de mensajería: un icono en el Escritorio que abre solo esa ventana.
//! El acceso llama al programa con `--web=ID`; el bloqueo de SyncroUmbral se respeta igual que al abrirlo desde dentro.

use std::path::{Path, PathBuf};
use windows::core::{Interface, HSTRING};
use windows::Win32::System::Com::{
    CoCreateInstance, CoInitializeEx, CoTaskMemFree, CoUninitialize, IPersistFile, CLSCTX_INPROC_SERVER, COINIT_APARTMENTTHREADED,
};
use windows::Win32::UI::Shell::{FOLDERID_Desktop, IShellLinkW, SHGetKnownFolderPath, ShellLink, KF_FLAG_DEFAULT};

/// Identificador pedido en la línea de órdenes (`--web=whatsapp`). Solo letras, números y guiones.
pub fn service_arg(args: impl IntoIterator<Item = String>) -> Option<String> {
    args.into_iter().find_map(|a| a.strip_prefix("--web=").map(str::to_string)).filter(|id| valid_id(id))
}

pub fn valid_id(id: &str) -> bool {
    !id.is_empty() && id.len() <= 80 && id.chars().all(|c| c.is_ascii_alphanumeric() || c == '-')
}

/// Nombre del archivo del acceso: el nombre del servicio sin los caracteres que Windows no admite.
pub fn file_name(name: &str) -> String {
    let clean: String = name.chars().filter(|c| !c.is_control() && !"\\/:*?\"<>|".contains(*c)).collect();
    let clean = clean.trim().trim_end_matches('.');
    format!("SyncroUmbral {}.lnk", if clean.is_empty() { "Mensajería" } else { clean })
}

/// Nombre que usaba la 0.8.0, para reemplazar esos accesos.
fn old_file_name(name: &str) -> String {
    let new = file_name(name);
    format!("{} (SyncroUmbral).lnk", new.trim_start_matches("SyncroUmbral ").trim_end_matches(".lnk"))
}

/// El Escritorio real del usuario (puede estar dentro de OneDrive).
fn desktop() -> Result<PathBuf, String> {
    unsafe {
        let p = SHGetKnownFolderPath(&FOLDERID_Desktop, KF_FLAG_DEFAULT, None).map_err(|e| e.message())?;
        let s = p.to_string().map_err(|e| e.to_string());
        CoTaskMemFree(Some(p.0 as *const _));
        s.map(PathBuf::from)
    }
}

/// Crea (o reemplaza) en `dir` el acceso que abre el servicio `id` con el programa `exe`.
fn create_in(dir: &Path, exe: &Path, name: &str, id: &str, icon: Option<&Path>) -> Result<PathBuf, String> {
    if !valid_id(id) {
        return Err("Identificador de servicio no válido".into());
    }
    let file = dir.join(file_name(name));
    unsafe {
        // Si el hilo ya tenía COM iniciado en otro modo, la llamada falla y no se deshace después.
        let started = CoInitializeEx(None, COINIT_APARTMENTTHREADED).is_ok();
        let result = (|| -> windows::core::Result<()> {
            let link: IShellLinkW = CoCreateInstance(&ShellLink, None, CLSCTX_INPROC_SERVER)?;
            link.SetPath(&HSTRING::from(exe.as_os_str()))?;
            link.SetArguments(&HSTRING::from(format!("--web={id} --background")))?;
            link.SetDescription(&HSTRING::from(format!("Abrir {name} con SyncroUmbral")))?;
            link.SetIconLocation(&HSTRING::from(icon.unwrap_or(exe).as_os_str()), 0)?;
            let persist: IPersistFile = link.cast()?;
            persist.Save(&HSTRING::from(file.as_os_str()), true)?;
            Ok(())
        })();
        if started {
            CoUninitialize();
        }
        result.map_err(|e| e.message())?;
    }
    Ok(file)
}

pub fn create(name: &str, id: &str, icon: Option<&Path>) -> Result<(), String> {
    let exe = std::env::current_exe().map_err(|e| e.to_string())?;
    let dir = desktop()?;
    create_in(&dir, &exe, name, id, icon)?;
    let _ = std::fs::remove_file(dir.join(old_file_name(name)));
    Ok(())
}

/// ¿Queda en el Escritorio el acceso con el nombre de la 0.8.0?
pub fn has_old(name: &str) -> bool {
    desktop().is_ok_and(|d| d.join(old_file_name(name)).exists())
}

/// Quita el acceso del Escritorio, si está.
pub fn remove(name: &str) {
    if let Ok(d) = desktop() {
        let _ = std::fs::remove_file(d.join(file_name(name)));
        let _ = std::fs::remove_file(d.join(old_file_name(name)));
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_plain_ids_are_accepted_from_the_command_line() {
        let arg = |a: &str| service_arg(vec!["syncroumbral.exe".to_string(), a.to_string()]);
        assert_eq!(arg("--web=whatsapp"), Some("whatsapp".into()));
        assert_eq!(arg("--web=c-mi-web-2"), Some("c-mi-web-2".into()));
        assert_eq!(arg("--web=..\\x"), None);
        assert_eq!(arg("--web="), None);
        assert_eq!(arg("--background"), None);
    }

    #[test]
    fn file_names_are_safe_for_windows() {
        assert_eq!(file_name("WhatsApp"), "SyncroUmbral WhatsApp.lnk");
        assert_eq!(file_name("a/b:c*?."), "SyncroUmbral abc.lnk");
        assert_eq!(file_name("  "), "SyncroUmbral Mensajería.lnk");
        assert_eq!(old_file_name("WhatsApp"), "WhatsApp (SyncroUmbral).lnk");
    }

    #[test]
    fn a_shortcut_file_is_written() {
        let dir = std::env::temp_dir().join(format!("umbral-acceso-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let exe = std::env::current_exe().unwrap();
        let file = create_in(&dir, &exe, "WhatsApp", "whatsapp", None).unwrap();
        // Un .lnk empieza por el tamaño de su cabecera (0x4C).
        assert_eq!(std::fs::read(&file).unwrap()[0], 0x4C);
        assert!(create_in(&dir, &exe, "x", "../x", None).is_err());
        let _ = std::fs::remove_dir_all(&dir);
    }
}
