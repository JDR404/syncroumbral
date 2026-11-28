# Falso positivo de Microsoft Defender: cómo enviarlo

Defender ha marcado archivos de SyncroUmbral (sin firma de código y poco conocidos). Mientras no haya firma, hay que enviar cada detección a
Microsoft para que la revise. El envío lo hace el autor con su cuenta de Microsoft.

## Detecciones vistas

| Fecha | Archivo | Detección |
|---|---|---|
| 2026-11-24 | `SyncroUmbral-0.7.6-setup.exe` | `Trojan:Win32/Bearfoos.B!ml` (genérica por aprendizaje automático) |
| 2026-11-27 | `SyncroUmbral-0.7.6-windows-x64.exe` | Comportamiento sospechoso (nombre sin anotar) |
| 2026-11-27 | `SyncroUmbral-0.7.8-setup.exe` (descargado en el portátil) | `Trojan:Win32/Bearfoos.B!ml`, SHA-256 `e28ee792963989a6d4ad240d37ee8e34fa6de2f7dac2e2a1164681c9062f4898` |

## Pasos

1. Abrir https://www.microsoft.com/en-us/wdsi/filesubmission e iniciar sesión (así se puede seguir el estado).
2. Elegir **Software developer**.
3. Subir el archivo (descargado de GitHub en un equipo donde no se borre, o recuperado desde la cuarentena solo para enviarlo).
4. Producto: *Microsoft Defender Antivirus*. Tipo: *Incorrectly detected as malware*. Escribir el nombre exacto de la detección que muestra el aviso.
5. Pegar el texto de abajo, completando archivo, huella y detección.
6. Guardar el número de envío y esperar el resultado. Si la corrigen, actualizar las definiciones en el equipo afectado.

## Texto para el envío

> SyncroUmbral is a free, open-source (GPL-3.0) phone-to-PC companion for Windows, source code at https://github.com/JDR404/syncroumbral.
> The detected file is our official release asset, downloaded from https://github.com/JDR404/syncroumbral/releases.
> File: <file name>. SHA-256: <hash>. Detection name: <detection>.
> The installer is built with NSIS and installs per user, without administrator rights. The program adds itself to HKCU Run (a user-visible setting),
> listens on the local network for the user's paired phone (TLS, pinned certificate), updates itself from GitHub after verifying an ECDSA
> signature, and can run adb/scrcpy that the user chooses to install. It sends no data to the developer or to third parties.
> The binaries are not code-signed yet. Please review the detection.

Huellas de cada versión: archivo `SHA256SUMS.txt` de la publicación.

## Soluciones de fondo

- **Microsoft Store:** el registro individual es gratuito (con verificación de identidad) y los paquetes MSIX distribuidos por la Store van firmados
  por Microsoft (confirmar condiciones). Exige empaquetar el programa y adaptar el inicio con Windows y la carpeta de datos.
- **Certificado de firma de código** (de pago) o SignPath Foundation cuando el proyecto tenga más visibilidad.
