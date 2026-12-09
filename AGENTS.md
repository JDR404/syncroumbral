# Reglas para trabajar en SyncroUmbral

- No publicar versiones sin prueba del cambio principal en un dispositivo real. No usar ni subir las claves de `~/.syncroumbral`.
- No desactivar antivirus, firewall ni SmartScreen. No instalar la app del PC desde un shell virtualizado.
- No usar `SetWindowRgn` en ventanas winit (devuelve la barra de título).
- Cada error corregido lleva prueba cuando se pueda. Pruebas del PC: `cd desktop-slint && cargo test --release`.
- Cada conexión nueva a internet se anota en la política de privacidad; cada permiso nuevo, en `docs/PLAY.md`.
- No probar llamadas simuladas matando el proceso a mitad: deja el audio silenciado (`repair_audio`).
- Estado de la auditoría y próximos pasos: `AUDIT_STATE.md`. No repetir lo ya auditado si el código no cambió.
