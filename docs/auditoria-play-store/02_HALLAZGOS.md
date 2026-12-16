# Hallazgos

| Id | Sev. | Hallazgo y ubicación | Evidencia | Estado |
|---|---|---|---|---|
| H-01 | P2 | El actualizador no ataba el instalador a la versión de la etiqueta (`desktop-slint/src/glue.rs`, `do_update`): con la cuenta de GitHub comprometida se podía republicar un instalador antiguo firmado como nuevo | Lectura del código (no explotado en real) | **Corregido** (`expected_hash`) con prueba |
| H-02 | P2 | Android sin ninguna prueba (`testReleaseUnitTest NO-SOURCE`) | Salida de Gradle | Parcial: 2 pruebas de `RateLimit`, ahora en CI |
| H-03 | P2 | El móvil envía todas las notificaciones; el filtro por app está solo en el PC (`NotifOps.toJson`) | Código | Abierto: propuesto filtro en el móvil |
| H-04 | P2 | El bloqueo de Windows depende de que el programa siga vivo: si se mata el proceso no se llama a `LockWorkStation` (`glue.rs`, `on_presence`) | Código | Abierto (limitación de diseño; documentar) |
| H-05 | P1 | SMS y registro de llamadas requieren excepción de Google | Política 10208820 | Abierto: declaración y video |
| H-06 | P1 | Falta el video y probar el recorrido del revisor | — | Abierto (propietario) |
| H-07 | P2 | Instalador y ejecutable sin firma de Windows | SignPath rechazó el 2026-11-20 | Abierto (externo) |
| H-08 | P3 | El reto firmado no incluye la huella TLS (`server.rs`, `verify`) | `docs/SEGURIDAD.md` | Abierto: protocolo v2 |
| H-09 | P3 | Puerto 47601: un proceso local puede pedir un envío **a tu móvil** (`shell.rs`) | Código | Aceptado y documentado |
| H-10 | P3 | `docs/SEGURIDAD.md` decía que mDNS publica el nombre del equipo; ya no | `discovery.rs` | **Corregido** |
| H-11 | P3 | La web no tenía preguntas frecuentes, desvinculación ni aviso de SmartScreen | Revisión en vivo | **Preparado** en PR de syncroapp (sin publicar) |
| H-12 | P3 | `releases/latest` lleva a la lista porque todo es «pre-release» | `curl` | Abierto |
