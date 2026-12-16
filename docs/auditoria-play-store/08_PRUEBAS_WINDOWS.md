# Pruebas Windows

| Prueba | Resultado |
|---|---|
| 76 pruebas automáticas | Aprobadas (4 omitidas) |
| Instalar, actualizar y desinstalar en silencio | En CI de cada PR |
| Inicio automático tras arrancar (equipo real) | `startup.log`: «inicio en segundo plano», 0.9.2, entrada correcta |
| Reposo, 30 s | 16 ms de CPU; 35 MB de RAM (9 MB privados); 8 hilos |
| Windows 10, varios monitores, DPI, hibernación, rutas especiales, antivirus | **Sin probar** (antecedente: Defender marcó el instalador sin firma) |

El entorno de esta auditoría virtualiza `AppData`: la versión de archivo que muestra la terminal no es la instalada.
