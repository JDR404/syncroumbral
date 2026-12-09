# Auditoría para Google Play (2026-12-08)

Parte de `docs/AUDITORIA_SEGURIDAD.md` y `docs/auditoria/` (noviembre); aquí solo está lo revisado de nuevo.
**Veredicto: apto para pruebas internas.** Para pruebas cerradas faltan los puntos de «Bloquea».

## Arquitectura
PC Windows (Rust + Slint) escucha en TCP 47600 de la red local; el móvil descubre por mDNS y se conecta con TLS y certificado fijado por el QR,
autenticándose con una clave del Keystore. Sin servidores del autor. Modo completo: `adb` y `scrcpy` se ejecutan solo en el PC.

## Hallazgos
| Id | Sev. | Hallazgo | Estado |
|---|---|---|---|
| A-01 | P1 | La política de privacidad decía que la única conexión a internet del PC era GitHub; también descarga `adb` (dl.google.com), `scrcpy` e iconos de las webs | Corregido en rama `umbral-privacidad` de syncroapp; **sin publicar** |
| A-02 | P1 | Las ventanas de apps del móvil (control por scrcpy) seguían abiertas al apagar el modo completo o salir | Corregido; prueba automática. Falta verlo con un móvil real |
| A-03 | P3 | El registro de Android anotaba IP y huella del PC | Corregido |
| A-04 | P3 | `allowBackup=false` no cubre la copia entre teléfonos de Android 12+ | Corregido (`dataExtractionRules`) |
| A-05 | P3 | Faltaba explicar cómo revocar la depuración | Corregido |
| A-06 | P3 | `clear` y `uninstall` existen en el agente sin botón ni confirmación | Pendiente: no exponerlos sin confirmación |

## Google Play (páginas oficiales leídas el 2026-12-08)
| Política | Estado | Riesgo y acción |
|---|---|---|
| API objetivo 36 | Cumple (`targetSdk 36`) | — |
| SMS y registro de llamadas ([10208820](https://support.google.com/googleplay/android-developer/answer/10208820)) | Pendiente | Existe la excepción temporal «sincronización entre dispositivos», sujeta a revisión. Riesgo alto de rechazo. Plan B: versión sin SMS ni registro |
| Acceso a todos los archivos ([10467955](https://support.google.com/googleplay/android-developer/answer/10467955)) | Pendiente | La gestión de archivos debe figurar como función principal en la ficha; declaración y video |
| Contactos | Pendiente | Desde el 2027-01-27 el acceso amplio solo si es función principal. Justificar o quitar |
| Servicio en primer plano ([13392821](https://support.google.com/googleplay/android-developer/answer/13392821)) | Parcial | `connectedDevice` declarado; falta video. Valorar `remoteMessaging` para el reenvío de mensajes |
| Seguridad de los datos ([10787469](https://support.google.com/googleplay/android-developer/answer/10787469)) | Cumple en borrador | Lo cifrado de extremo a extremo no se declara. El responsable debe revisar el caso del texto y archivos que el usuario comparte |
| Red local | No aplica aún | Con `targetSdk 37` habrá declaración (desde 2027-08-25) |
| Actualización fuera de Play | Cumple | La app del móvil no se actualiza sola |
| 12 testers durante 14 días | Pendiente | Aplica a la cuenta personal |

## Permisos del manifiesto final
INTERNET, estado de red, multicast y dispositivos cercanos (conexión local); servicio en primer plano, arranque y WAKE_LOCK (presencia);
notificaciones; cámara (solo QR, hay alternativa pegando el código); archivos, contactos, llamadas, registro, SMS y superposición
(opcionales, uno por función). Detalle y declaraciones: `docs/PLAY.md`. Sin QUERY_ALL_PACKAGES, accesibilidad, ubicación ni micrófono.

## Comprobado hoy
74 pruebas del PC (4 omitidas), `assembleRelease` y `lintRelease` sin errores (42 avisos antes del cambio de `dataExtractionRules`),
manifiesto combinado, dependencias de la versión de producción, URL del código, componentes exportados.

## No comprobado
Captura de tráfico en vivo, MobSF/JADX, métricas de rendimiento y batería, matriz de versiones y fabricantes, recorrido visual y de
accesibilidad, transferencias en casos límite, SBOM. El rechazo de permisos no se probó en dispositivo.

## Bloquea las pruebas cerradas
1. Probar el escaneo del QR de la 0.9.0 en un móvil real y publicarla.
2. Publicar la política de privacidad corregida (revisión del responsable).
3. Grabar el video, completar declaraciones y reunir 12 testers.
