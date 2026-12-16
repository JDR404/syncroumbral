# Pruebas Android

Ejecutado el 2026-12-16: `clean lintRelease testReleaseUnitTest assembleRelease bundleRelease`; lint 0 errores y 42 avisos; 2 pruebas unitarias; `bundletool validate`, `build-apks --mode=universal`.
**No se instaló el APK generado desde el AAB**: no había dispositivo conectado y este PC no arranca emuladores.

| Versión | Evidencia |
|---|---|
| Android 17, Pixel 9 Pro | 0.9.0–0.9.2: instalar, vincular por QR, permisos, «Quitar», reconexión (pruebas manuales del 8 y 9 de diciembre) |
| Xiaomi (Redmi Note 13 Pro+) | Versiones 0.7.x: notificaciones e inicio automático |
| Android 8–16 | **Sin probar** |

Pendiente: instalación limpia desde AAB, actualización, reinicio, Doze, fuentes grandes, TalkBack, tableta, red caída, batería de una noche.
