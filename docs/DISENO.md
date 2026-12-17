# Diseño de SyncroUmbral

## Aplicación de PC

Material 3 adaptado a ratón y teclado, con los colores de siempre de SyncroUmbral.

## Dónde está cada cosa (`desktop-slint/`)
| Archivo | Contenido |
|---|---|
| `ui/theme.slint` | Tokens: colores por función, escala de texto, densidad, radios, duraciones |
| `ui/widgets.slint` | `Button`, `IconButton`, `Switch`, `Field`, `Card`, `SwitchRow`, `Chip`, `Avatar`, `EmptyState`, `Dialog`, `ScrollColumn` |
| `ui/app.slint` | Ventana: navegación, cabecera, panel contextual, diálogos y globo de ayuda |
| `ui/files.slint`, `pages.slint`, `apps.slint`, `settings.slint`, `notif.slint` | Páginas |
| `src/appearance.rs` | Paleta por tema y acento; lectura del tema, acento y animaciones de Windows |
| `src/shots.rs` | Capturas con datos inventados y comprobaciones con clics |

Reglas: nada de colores sueltos en las páginas (se usa `Theme`); los botones no llevan ancho fijo, para no cortar su texto; las filas y tarjetas se miden por su contenido; el texto de Windows ya viene escalado (DPI), así que no se multiplica otra vez.

## Adaptación al ancho (unidades lógicas)
| Ancho | Comportamiento |
|---|---|
| menos de 1000 | Navegación plegada (iconos con globo de ayuda) |
| menos de 700 de contenido | Ajustes con iconos arriba; SMS y llamadas en una columna |
| 1100 o más | Se puede abrir o cerrar el panel del móvil |
| 1600 o más | El panel aparece solo (modo automático) |

Mínimo de ventana: 800 × 520.

## Apariencia (Móviles y ajustes → Apariencia)
Tema oscuro (por defecto), claro o como Windows; acento original, de Windows o cinco tonos; densidad compacta, cómoda o amplia; texto al 90, 100, 115 o 130 %; panel; reducir movimiento. Se guarda en `ui-settings.json`; un archivo anterior conserva sus ajustes. Una prueba exige contraste 4,5:1 en todas las combinaciones de tema y acento.

## Capturas y pruebas
```powershell
$env:SHOTS_DIR = "$env:TEMP\su-capturas"; cargo test --release shots::capturas -- --ignored --exact
```
Dibuja en memoria, sin abrir ventanas ni tocar tus datos: 1024×768 a 3840×2160 y escalas 100, 125, 150 y 200 %. Comprueba además que ninguna pantalla se redibuja en reposo y que «Abrir», el diálogo y Escape responden a clics y teclado.

## Medido el 2026-12-17 (mismos datos inventados, dibujo en memoria a 1920×1080, una pasada)
| | Antes | Después |
|---|---|---|
| Dibujar una pantalla | 3,2 a 5,8 ms | 1,9 a 4,4 ms |
| Memoria, pico de trabajo | 52,3 MB | 41,8 MB |
| Memoria privada | 19,1 MB | 25,1 MB |
| Ejecutable | 14,4 MiB | 15,5 MiB |

No medido: memoria y CPU de la aplicación instalada, arranque y GPU (no usa: dibuja por software).

## Pendiente o limitado
- Sin probar en monitores físicos, al mover la ventana entre escalas ni con lector de pantalla. Las resoluciones son simuladas.
- No hay paleta a partir de una imagen: exigiría elegir archivo y calcular tonos; el acento de Windows cubre la necesidad.
- Los servicios web usan su inicial, no el logotipo de cada marca.
- Sin búsqueda de conversaciones, agrupación de notificaciones por aplicación ni rutas pulsables: piden cambios en el agente.
- Los favoritos se marcan, pero no se reordenan.
- Los campos de texto y las barras de desplazamiento son los de la biblioteca de Slint.

Capturas de antes y después (datos inventados): carpeta `diseno/`.

## App de Android

Kotlin con vistas, como antes, y los componentes Material 3 oficiales (`com.google.android.material`, Apache-2.0). Los textos no cambian; los nuevos son los de encabezados, apariencia y la confirmación al desvincular.

| Archivo | Contenido |
|---|---|
| `res/values*/colors.xml`, `styles.xml` | Colores por función (claro y oscuro) |
| `Ui.kt` | Tarjetas, filas, botones, campos y ancho máximo |
| `Appearance.kt` | Tema (Sistema, Claro, Oscuro; oscuro por defecto) y colores del fondo (Android 12+) |
| `ShotsTest.kt`, `AppearanceTest.kt` | Capturas en memoria; tema guardado, confirmación y contraste 4,5:1 |

- Navegación abajo en el teléfono y lateral desde 600 dp (tableta o apaisado); contenido de 640 dp como máximo.
- Acciones rápidas en dos columnas; una con letra grande o pantalla estrecha.
- Información en tarjetas que se abren y cierran.

```powershell
cd android; $env:SHOTS_DIR = "$env:TEMP\su-android"; .\gradlew testDebugUnitTest --tests "*ShotsTest"
```

Comprobado el 2026-12-17: 53 pruebas; capturas en claro y oscuro, 360 dp con letra al 150 %, apaisado y tableta. Mismos permisos y misma firma que la 0.9.3. El APK de producción pasa de 0,5 a 2,3 MB.

En un Pixel 9 Pro (2026-12-17): el APK de producción reducido con R8 se instaló encima de la 0.9.3, conservó la vinculación y los permisos, conectó con el PC y las cuatro pestañas se ven bien en oscuro, sin fallos en el registro.

**Sin probar en el teléfono:** tema claro, colores del fondo de pantalla, TalkBack, el giro, el lector de QR con el tema nuevo, la hoja de compartir y la lista de apps. Falta regenerar el SBOM de Android antes de publicar.
