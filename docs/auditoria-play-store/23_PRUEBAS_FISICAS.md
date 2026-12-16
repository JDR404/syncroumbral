# Pruebas pendientes en equipo real (0.9.3)
Instalar: PC con `SyncroUmbral-0.9.3-setup.exe` (doble clic, no desde un terminal virtualizado); móvil con depuración activada:
```powershell
adb install -r C:\dev\SyncroUmbral-0.9.3-rc\SyncroUmbral-0.9.3-android.apk
```

| # | Pasos | Esperado | Evidencia |
|---|---|---|---|
| 1 | Actualizar sobre 0.9.2 | Sigue vinculado y con permisos | Captura de Inicio |
| 2 | Excluir una app y provocar un aviso | No aparece en el PC | Video o foto |
| 3 | «Solo el nombre» | El PC muestra la app y «Contenido oculto en el móvil», sin botones | Captura |
| 4 | Mensaje «Tu código es 482913» | Llega sin el número | Captura |
| 5 | Excluir con avisos ya visibles en el PC | Desaparecen al momento | Video |
| 6 | Llamada normal y de WhatsApp: contestar y colgar desde el PC | Como en 0.9.2 | Resultado |
| 7 | Reiniciar el móvil | Preferencias iguales | Captura |
| 8 | Con «Bloquear Windows» activo y móvil presente, finalizar el proceso principal (Detalles, no «árbol») | Windows se bloquea a los ~2 s | Hora en el visor |
| 9 | «Salir» desde la bandeja | No bloquea | — |
| 10 | Reinstalar y desinstalar con el programa abierto | No bloquea | — |
| 11 | Suspender y volver | Sin bloqueos extra | — |
| 12 | Modo avión, cambio de Wi-Fi, ahorro de batería | Reconecta | Tiempos |
| 13 | Batería toda la noche: `adb shell dumpsys batterystats --reset`, desconectar, a la mañana `adb shell dumpsys batterystats dev.syncroapp.syncroumbral` | Sin cifra objetivo; registrar | Salida |
| 14 | TalkBack y fuente al máximo en «Notificaciones que van al PC» | Todo legible y accionable | Capturas |
| 15 | PC limpio: seguir `15_INSTRUCCIONES_REVISORES.md` | Sin ayuda | Notas |
| 16 | Capturas de tienda (5–8) con datos ficticios | Inicio, vinculación, permisos, notificaciones, archivos, modo | PNG |

Android 8, 10, 11, 13, 14, 16: repetir 1–5 donde haya equipo. Las pruebas de Robolectric no sustituyen un dispositivo.
