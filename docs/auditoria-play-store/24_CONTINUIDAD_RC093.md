# Continuidad — candidata 0.9.3
Base: c99d273 (0.9.2) · rama `auditoria-play-store` · PR syncroumbral#14 · web: rama `umbral-ayuda`, PR syncroapp#337. Nada fusionado ni publicado.

| Tarea | Estado | Evidencia o bloqueo |
|---|---|---|
| Filtro de notificaciones en el móvil | Hecho | `NotifPolicyTest`, `PrivacyAndPermissionsTest`; falta dispositivo y captura de red |
| Bloqueo ante cierre inesperado | Hecho | `guard.rs`; falta prueba 8–11 |
| Actualizador | Hecho | pruebas `installer_tests` |
| Pruebas Android | Hecho (unitarias y Robolectric) | Sin instrumentadas: no hay emulador (sin hipervisor, caídas al intentarlo por software) |
| Omitidas del PC (5) | Justificadas | `dump_sessions` diagnóstico; `repair_audio` reparación; `mutes_foreign…` silencia el audio real; `real_service_icons` (red) y `real_installer…` (ruta) **ejecutadas, pasan** |
| Recorrido del revisor | Pendiente | Sin Windows Sandbox ni VM; CI instala en un Windows limpio en silencio |
| Accesibilidad y capturas nuevas | Pendiente | Requiere dispositivo |
| Web | Hecho en borrador | GitHub no inicia los trabajos: «recent account payments have failed or your spending limit needs to be increased»; CI local en verde |
| Firma de Windows | Investigado | Ver abajo |
| Candidata | Compilada | `19_RELEASE_CANDIDATE.md` |

Sin cobertura medida (no hay herramienta configurada). Sin pruebas de servicio, reconexión, portapapeles ni `LinkClient`.

## Firma de Windows (consultado 2026-12-16)
- SignPath Foundation: gratis; rechazado el 2026-11-20 por poca visibilidad. Sigue siendo la opción.
- Azure Artifact Signing: particulares solo de EE. UU. o Canadá: **no disponible**.
- Certum Open Source en la nube: ~58 USD (certum.store); validez y requisitos para Colombia **sin verificar**.
- Firmar no quita SmartScreen de inmediato (la reputación se acumula).
No impide las pruebas internas de Play; afecta la experiencia del revisor.

## Siguiente
Instalar la candidata y hacer `23_PRUEBAS_FISICAS.md` 1–10; luego fusionar, firmar, publicar beta y grabar el video.
