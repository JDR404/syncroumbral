//! Vigilante del bloqueo por presencia. Si el programa muere sin despedirse (cierre forzado o fallo) mientras protege la
//! sesión, este proceso mínimo (el mismo ejecutable con `--guard`) bloquea Windows. No necesita permisos de administrador, no
//! se oculta y no relanza nada: se puede cerrar desde el Administrador de tareas como cualquier otro.
//!
//! Funciona con una tubería: espera sin gastar CPU a que se cierre. «bye» antes del cierre = salida voluntaria.

use std::io::{Read, Write};
use std::process::{Child, Command, Stdio};
use std::sync::Mutex;

const ARG: &str = "--guard";
const BYE: &[u8] = b"bye";

/// ¿El programa principal terminó sin avisar?
fn ended_unexpectedly(mut pipe: impl Read) -> bool {
    let mut seen = Vec::new();
    // Un error de lectura se trata como un cierre inesperado.
    let _ = (&mut pipe).take(64).read_to_end(&mut seen);
    !seen.starts_with(BYE)
}

/// Si el proceso se lanzó como vigilante, hace su trabajo y devuelve `true` (no debe arrancar nada más).
pub fn run_if_requested() -> bool {
    if std::env::args().nth(1).as_deref() != Some(ARG) {
        return false;
    }
    if ended_unexpectedly(std::io::stdin().lock()) {
        // El instalador y el desinstalador cierran a la vez todos los procesos del programa: esta espera evita que un
        // cierre así bloquee la sesión (el vigilante muere antes de llegar aquí abajo).
        std::thread::sleep(std::time::Duration::from_secs(2));
        lock_windows();
    }
    true
}

pub fn lock_windows() {
    #[cfg(windows)]
    unsafe {
        windows_sys::Win32::System::Shutdown::LockWorkStation();
    }
}

#[derive(Default)]
pub struct Guard(Mutex<Option<Child>>);

impl Guard {
    /// Arma el vigilante (si ya está armado, no hace nada).
    pub fn arm(&self) -> std::io::Result<()> {
        let mut g = self.0.lock().unwrap();
        if g.as_mut().is_some_and(|c| matches!(c.try_wait(), Ok(None))) {
            return Ok(());
        }
        *g = Some(Command::new(std::env::current_exe()?).arg(ARG).stdin(Stdio::piped()).spawn()?);
        Ok(())
    }

    /// Salida voluntaria o protección desactivada: se despide para que no bloquee.
    pub fn disarm(&self) {
        if let Some(mut c) = self.0.lock().unwrap().take() {
            if let Some(mut pipe) = c.stdin.take() {
                let _ = pipe.write_all(BYE);
            }
            let _ = c.wait();
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn only_a_goodbye_prevents_the_lock() {
        assert!(!ended_unexpectedly(&b"bye"[..]), "salida voluntaria");
        assert!(ended_unexpectedly(&b""[..]), "el programa murió sin avisar");
        assert!(ended_unexpectedly(&b"by"[..]), "aviso a medias");
        assert!(ended_unexpectedly(&b"otra cosa"[..]));
    }
}
