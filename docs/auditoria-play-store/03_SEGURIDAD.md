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

## Bloqueo ante cierre inesperado (0.9.3)
Alternativas: servicio de Windows (exige administrador y no puede bloquear la sesión del usuario desde la sesión 0: descartado); tarea programada periódica (lenta y gasta); **vigilante hijo** esperando en una tubería (elegido: sin privilegios, 1,7 MB privados, sin CPU).

| Caso | Comportamiento | Verificado |
|---|---|---|
| «Salir», actualización | Se despide, no bloquea | Prueba unitaria y ejecutable real con «bye» |
| Cierre forzado o fallo | Bloquea a los 2 s | Solo la decisión (prueba unitaria). **Falta en el equipo** |
| Instalar o desinstalar (`taskkill` por nombre) | Mueren ambos dentro de los 2 s | **Falta** |
| Ajuste desactivado | Sin vigilante | Lectura del código |
| Móvil ausente | Bloqueo normal a los 15 s y se desarma | Lectura del código |
| Suspensión e hibernación | Procesos congelados, sin efecto | **Falta** |
| Apagado o reinicio | La sesión termina | **Falta** |
| Finalizar árbol de procesos | No bloquea | Limitación |
No hay reinicio automático, así que no puede haber ciclos de bloqueo.

## Actualizador
La lista `SHA256SUMS.txt` firmada ya es el manifiesto: ata nombre (producto y versión) y huella. No se añade otro formato para no romper a quien actualiza desde 0.9.2. No hay canal estable todavía (todo es beta). No cubierto: ocultar una versión más nueva.
