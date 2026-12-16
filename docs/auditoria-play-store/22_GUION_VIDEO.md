# Video para Play Console
Google exige un video en la declaración de permisos (YouTube preferido o enlace a mp4) y un enlace por cada tipo de servicio en primer plano, mostrando cómo se activa dentro de la app (answer/9214102 y 13392821, consultadas el 2026-12-16). Un solo video puede servir para ambos si muestra cada función; confirmarlo en el formulario.

Preparar: móvil con «No molestar» y **sin datos personales** (perfil o contactos ficticios), PC con fondo limpio. Grabar móvil (`adb shell screenrecord`) y PC (Recorte de Windows, `Win+Mayús+R`).

| # | Escena (2–3 min) | Demuestra |
|---|---|---|
| 1 | Primer inicio, aviso de datos, «Aceptar» | Divulgación |
| 2 | «Escanear QR» y confirmar huella | Emparejamiento y servicio `connectedDevice` |
| 3 | Notificación permanente visible | Servicio en primer plano |
| 4 | Conceder archivos; explorar y copiar desde el PC | Gestión de archivos |
| 5 | Conceder SMS; leer y enviar uno de prueba | SMS |
| 6 | Conceder registro; ver historial y marcar un número de prueba | Registro de llamadas |
| 7 | Notificaciones: excluir una app y ver que no llega | Control del usuario |
| 8 | «Quitar» un permiso; desvincular | Revocación |

Texto en pantalla en inglés en cada escena.
