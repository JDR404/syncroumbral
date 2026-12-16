# Permisos (manifiesto fusionado de release)

Todos los de riesgo son opcionales, se piden al tocar «Permitir», con aviso previo (`Disclosures.kt`) y se comprueban en cada operación,
así que al revocarlos la función deja de responder. «Quitar» explica qué se pierde.

| Permiso | Usado en | Para qué | Alternativa | Declaración | Riesgo |
|---|---|---|---|---|---|
| MANAGE_EXTERNAL_STORAGE | FileOps, MediaOps | Gestor de archivos remoto | SAF/MediaStore no permiten explorar todo desde el PC | Sí | Alto |
| READ_SMS, SEND_SMS | SmsOps | Mensajes en el PC | Ninguna para hilos | Sí | Alto |
| READ_CALL_LOG | PhoneOps | Historial | Ninguna | Sí | Alto |
| CALL_PHONE | PhoneOps | Marcar desde el PC | ACTION_DIAL pediría tocar el móvil | — | Medio |
| ANSWER_PHONE_CALLS | CallOps | Contestar y colgar | No | — | Medio |
| READ_CONTACTS | PhoneOps, SmsOps | Contactos y nombres | Selector de contactos (obligatorio si no es función principal, desde 2027-01-27) | Posible | Medio |
| SYSTEM_ALERT_WINDOW | CallOps | Abrir la pantalla de llamadas de terceros desde segundo plano | No conocida | Justificar | Medio |
| NotificationListener | NotifService | Notificaciones en el PC | No | Aviso destacado | Medio |
| CAMERA | ZXing | Leer el QR | Pegar el código | — | Bajo |
| POST_NOTIFICATIONS | avisos | Aviso de conexión | — | — | Bajo |
| FOREGROUND_SERVICE(_CONNECTED_DEVICE) | LinkService | Mantener la conexión | — | Sí, con video | Medio |
| INTERNET, ACCESS_NETWORK_STATE, CHANGE_WIFI_MULTICAST_STATE, NEARBY_WIFI_DEVICES | red local y mDNS | Conexión | — | — | Bajo |
| RECEIVE_BOOT_COMPLETED, WAKE_LOCK | BootReceiver, KeepAlive | Reconectar y mantener | — | — | Bajo |
| READ/WRITE_EXTERNAL_STORAGE (maxSdk 29) | FileOps | Android 8–10 | — | — | Bajo |

Sin QUERY_ALL_PACKAGES, accesibilidad, ubicación ni micrófono. Componentes exportados: lanzador, Compartir (pide confirmación), lector de notificaciones
(protegido por permiso del sistema), receptor de arranque y el de androidx (protegido con DUMP).
