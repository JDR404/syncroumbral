# Arquitectura (lo que se distribuye)

```mermaid
flowchart LR
  subgraph PC[Windows]
    UI[desktop-slint: interfaz] --> AG[agente: desktop/src-tauri/src]
    AG --> T[adb / scrcpy: solo modo completo]
  end
  subgraph M[Android]
    APP[MainActivity] --- SVC[LinkService: servicio en primer plano]
    NL[NotifService] --> SVC
  end
  SVC -- "TLS + certificado fijado, TCP 47600" --> AG
  AG -. "mDNS: SyncroUmbral-umbral-<6 de la huella>" .-> SVC
  AG -- HTTPS --> GH[GitHub: versiones y scrcpy]
  AG -- HTTPS --> GG[dl.google.com: adb]
```

## Flujo de datos
```mermaid
sequenceDiagram
  PC->>Móvil: QR (IP, puerto, huella, código de 5 min)
  Móvil->>PC: pair (código, clave pública del Keystore)
  Móvil->>PC: hello
  PC->>Móvil: reto de 32 bytes
  Móvil->>PC: firma ECDSA
  loop cada 2 s
    Móvil->>PC: latido
  end
  PC->>Móvil: petición (archivos, SMS, llamadas…)
  Móvil->>PC: respuesta, solo si el permiso está concedido
```

- **Activos**: `android/`, `desktop-slint/`, `desktop/src-tauri/src` (agente, incluido por ruta), `instalador/`, `tools/release-sign`.
- **Obsoleto**: la interfaz Tauri de `desktop/` (referencia; no se publica).
- **Puertos**: 47600 (red local) y 47601 (solo 127.0.0.1, instancia única).
- **Modo básico**: la app y la misma red. **Completo**: además depuración USB o inalámbrica; `adb`/`scrcpy` se ejecutan en el PC, nunca en el móvil.
