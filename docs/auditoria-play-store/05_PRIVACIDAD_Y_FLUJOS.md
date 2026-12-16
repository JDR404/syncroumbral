# Privacidad y flujos

| Dato | Origen → destino | Finalidad | Almacenamiento y borrado | Consentimiento |
|---|---|---|---|---|
| SMS, registro, contactos | móvil → PC vinculado | Verlos y usarlos | En memoria; se borran al bloquear o cerrar | Permiso y aviso |
| Notificaciones | móvil → PC | Mostrar y responder | Memoria | Aviso y ajuste del sistema |
| Archivos y fotos | ambos | Explorar y copiar | Quedan los que copies | Permiso y aviso |
| Portapapeles | el sentido que se pida | Pegar | No se guarda | Acción del usuario |
| Lista de apps | móvil → PC | Abrir apps | Memoria e iconos | Aviso general |
| Nombre y batería | móvil → PC | Estado | Memoria | Aviso general |
| Claves | Keystore / DPAPI | Autenticar | Desvincular las borra | — |
| Registros del PC (incluyen IP local y nombre del móvil) | PC | Diagnóstico | `%APPDATA%\app.syncroapp.umbral` | — |

Conexiones salientes del PC: GitHub (versiones, scrcpy), `dl.google.com` (adb), icono de cada servicio de mensajería. Android: solo la red local
(dependencias: androidx, kotlin, OkHttp, ZXing; sin SDK de seguimiento, ver `sbom/android.cdx.json`).
Muestra de red del programa instalado (2026-12-16): solo escucha 47600/47601 y la sesión con el móvil. **No** es una captura completa ni prolongada.
No probado: funcionamiento con internet cortado.
