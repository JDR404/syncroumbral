# Candidata 0.9.3 (versionCode 26)
Carpeta `C:\dev\SyncroUmbral-0.9.3-rc\`: `-setup.exe`, `-windows-x64.exe`, `-android.apk`, `-android.aab`, `mapping-0.9.3.txt`, `universal.apks` (firmado con clave de depuración, solo para pruebas), `SHA256SUMS.txt`.
**Sin firmar `SHA256SUMS.txt`**: se firma con `tools/release-sign` al publicar; sin esa firma la actualización automática la rechaza.
- Paquete `dev.syncroapp.syncroumbral`; certificado `CN=SyncroUmbral, O=SyncroApp`, SHA-256 `b5f2b9dc…f6ddc4` (el de siempre).
- `bundletool validate` correcto; sin `.so`; descarga estimada 480 KB; permisos iguales a 0.9.2.
- Protocolo sin cambios (v1): un PC 0.9.2 funciona con móvil 0.9.3 y al revés.
- Al actualizar desde 0.9.2 se conservan vinculación y ajustes; cambia que los códigos llegan ocultos.
- Play App Signing: si Google genera la clave de firma, quien tenga el APK de GitHub debe desinstalar y volver a vincular (pierde la vinculación y las preferencias del móvil). Alternativa: aportar la clave actual como clave de firma al crear la app. **Decisión irreversible del propietario.**
