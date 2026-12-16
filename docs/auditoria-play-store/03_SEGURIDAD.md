# Seguridad de comunicaciones y bloqueo

| Caso | Resultado | Cómo se comprobó |
|---|---|---|
| Certificado incorrecto | Rechazado | prueba `wrong_certificate_fingerprint_is_refused` |
| Dispositivo desconocido, otra clave, firma repetida | Rechazado | `rejects_bad_token_reuse_wrong_key_and_unknown_device` |
| Código reutilizado o erróneo | Rechazado y no gasta el bueno | `wrong_code_does_not_burn_the_real_pairing_code` |
| Código caducado | Rechazado | **nueva** `an_expired_pairing_code_is_refused` |
| Mensajes malformados | No autentican; el servidor sigue | **nueva** `malformed_messages_never_authenticate_nor_stop_the_server` |
| Mensajes grandes antes de autenticar; muchos fallos | Cortado / bloqueo por origen | pruebas de límites |
| Móvil quitado con sesión abierta | Se corta | `removing_a_device_cuts_its_live_session` |
| Sin latidos / móvil se va | Se bloquea | pruebas de latido y desconexión |
| Nombres de archivo peligrosos, sin sobrescribir | Saneados | `names_from_the_phone_cannot_escape_or_break_windows` |

**Presencia no es proximidad**: es conectividad por la red local. Con VPN tipo Tailscale el móvil puede estar lejos.
Recuperación: clave de respaldo (Argon2). No sustituye el inicio de sesión de Windows.
No probado en esta pasada: suspensión/hibernación, cambio de usuario, modo avión, miniaturas de Windows con la app bloqueada.
Claves: móvil en Android Keystore; PC cifradas con DPAPI; publicaciones firmadas con ECDSA P-256 (clave fuera del repositorio). Sin secretos en el historial de git (búsqueda por patrones; no equivale a gitleaks).
