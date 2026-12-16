# Cambios (rama `auditoria-play-store`)
- `glue.rs`: el instalador debe corresponder a la versión anunciada; prueba.
- Pruebas nuevas: código caducado, mensajes malformados, `RateLimit` (Android, con JUnit 4.13.2 solo para pruebas) y en CI.
- `docs/SEGURIDAD.md`: mDNS corregido.
- Documentación, SBOM, evidencias y gráficos en esta carpeta.
Permisos: sin cambios. Dependencias de la app: sin cambios.
`cargo audit`: 1 aviso ya conocido (`crypto-bigint`, ignorado en CI con motivo) y avisos de bibliotecas sin mantenimiento que arrastra Slint.
Licencias: MIT/Apache/BSD/ISC/Zlib/Unicode y Slint bajo GPL-3.0, compatibles con GPL-3.0; `adb` y `scrcpy` no se redistribuyen (los descarga el usuario).

## 0.9.3
- Android: `NotifPolicy`, `NotifPrefs`, `NotifPrivacyActivity` (nuevos); `NotifOps`, `NotifService`, `CallOps`, `FileOps`, `MainActivity`, `Disclosures`, manifiesto; 4 clases de prueba; Robolectric y androidx.test (solo pruebas).
- PC: `guard.rs` (nuevo), `glue.rs`, `shell.rs`, `main.rs`, texto del ajuste en `app.slint`; versión 0.9.3.
