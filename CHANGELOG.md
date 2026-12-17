# Cambios

## 0.9.3 — candidata, sin publicar

### Qué ha cambiado
- Nuevo diseño de la aplicación de PC: letra más grande, nada cortado ni encimado, ajustes por categorías, tema claro, color de acento, densidad y tamaño de texto.
- Desvincular un móvil, olvidar una sesión o quitar un servicio ahora piden confirmación.
- Nuevo diseño de la app del móvil (Material 3): iconos, tema claro u oscuro y, si quiere, los colores de su fondo de pantalla.
- Usted elige en el móvil qué notificaciones van al PC (Ajustes → «Notificaciones que van al PC»): todo, solo el nombre de la app, o nada, app por app. Lo excluido no sale del teléfono.
- Los códigos de verificación que se reconocen llegan al PC sin su contenido. Por eso el botón «Copiar código» del PC no los tendrá; si lo prefiere como antes, apague la protección en el móvil. La detección no es infalible.
- Si activó «Bloquear Windows al alejarte» y el programa del PC se cierra a la fuerza o falla, Windows se bloquea.
- Seguridad de la actualización: el instalador tiene que ser el de la versión anunciada, por nombre y por contenido.
- El móvil ya no deja que una carpeta se reemplace por un archivo al copiar desde el PC.

### Detalles técnicos
- `NotifPolicy` decide antes de leer la notificación; preferencias en `umbral_notif` (sobreviven a desvincular). En «solo nombre» se envía un resumen de la clave.
- Vigilante `--guard` (`guard.rs`): mismo ejecutable, sin privilegios; bloquea si la tubería se cierra sin «bye».
- `expected_hash` y `check_installer` en el actualizador. Pruebas de Android con Robolectric (API 26, 30 y 35).
- Android versionCode 26.

## 0.9.2 — 2026-12-09

### Qué ha cambiado
- En «Aplicaciones», si falta el modo completo o la depuración, un botón lleva a la guía paso a paso en «Móviles y ajustes». Los avisos del modo completo ahora dicen que al apagarlo se cierran las apps del móvil abiertas en el PC.

### Detalles técnicos
- Solo interfaz (`app.slint`) y el aviso del modo básico en Android.

## 0.9.1 — 2026-12-08

### Qué ha cambiado
- En el móvil, cada permiso concedido tiene un botón «Quitar» que abre la pantalla de Android donde se retira.
- Antes de quitar un permiso se explica qué deja de funcionar, en el PC y en el móvil.
- Al pasar a modo básico, el móvil recuerda apagar la depuración. El texto del modo avanzado ya no promete desinstalar apps.
- Al apagar el modo completo o salir del programa se cierran las ventanas de apps del móvil abiertas en el PC.
- El asistente del modo completo explica cómo retirar el permiso de depuración desde el móvil.

### Detalles técnicos
- `appwin::close_all` se llama también desde `set_advanced(false)` y al salir (esperando al cierre). Prueba nueva.
- Android: el registro del descubrimiento ya no incluye la IP ni la huella del PC; `dataExtractionRules` excluye todo de la copia en la nube y entre teléfonos.

## 0.9.0 — 2026-12-08

### Qué ha cambiado
- **Móvil: hay que desinstalar la versión anterior.** La app cambia de identificador (para Google Play) y Android la trata como otra: instala la nueva, vuelve a vincular con el QR y da los permisos otra vez. El PC conserva todo.
- Si la app anterior sigue instalada, la nueva lo avisa al abrirse, explica los pasos y lleva a desinstalarla.
- El código QR ahora lo lee la propia app, sin el lector de Google. La primera vez pide permiso de cámara; las imágenes no se guardan ni salen del móvil.

### Detalles técnicos
- `applicationId` = `dev.syncroapp.syncroumbral` (el `namespace` del código no cambia). `play-services-code-scanner` sustituido por `zxing-android-embedded` 4.3.0. El programa del PC no cambia salvo el número de versión.

## 0.8.6 — 2026-12-07

### Qué ha cambiado
- Arreglado de raíz: la barra de título que salía sobre los avisos emergentes desde la 0.8.1. La causaba la forma en que se redondeaban las esquinas; las 0.8.4 y 0.8.5 no la quitaban del todo.
- Seguridad: se actualiza la librería que lee los mensajes entre el móvil y el PC (`serde_json`), que tenía dos fallos publicados.
- Los avisos usan ahora el redondeo de Windows 11, sin margen oscuro alrededor. En Windows 10 las esquinas quedan rectas.

### Detalles técnicos
- Se elimina `SetWindowRgn` (y los cambios de estilo y título que intentaban compensarlo). La ventana mide lo que sus tarjetas y pide `DWMWCP_ROUND` con `set_corner_preference` de winit. El móvil no cambia salvo el número de versión.

## 0.8.5 — 2026-12-06

### Qué ha cambiado
- Arreglado: en algunos PC los avisos emergentes seguían mostrando el texto «SyncroUmbral: notificaciones» encima del primer aviso.

### Detalles técnicos
- La ventana de avisos ya no tiene título (en Slint y con `SetWindowTextW` en cada recorte, que ahora se repite hasta los 4 s). El móvil no cambia salvo el número de versión.

## 0.8.4 — 2026-12-04

### Qué ha cambiado
- Arreglado: en algunos PC los avisos emergentes salían con la barra de título de Windows (con minimizar y cerrar) tapando el primer aviso.

### Detalles técnicos
- `shape_toast`: antes de recortar la ventana con `SetWindowRgn` se le quitan `WS_CAPTION`, `WS_SYSMENU`, los botones de minimizar y maximizar y el borde de tamaño (winit los deja puestos y solo oculta la zona no cliente). El móvil no cambia salvo el número de versión.

## 0.8.3 — 2026-12-04

### Qué ha cambiado
- Las mensajerías ya no dependen de que Microsoft Edge esté instalado: si falta, se abren con **Google Chrome** o **Brave**. Si no hay ninguno de los tres, el mensaje lo explica.

### Detalles técnicos
- `browser_exe` en `glue.rs` prueba Edge, Chrome y Brave en `Program Files (x86)`, `Program Files` y `AppData\Local`. Los perfiles siguen en `web-edge/<servicio>` para conservar las sesiones. El móvil no cambia salvo el número de versión.

## 0.8.2 — 2026-12-03

### Qué ha cambiado
- Si una transferencia falla, ahora se avisa también en el mensaje de estado de abajo con el motivo (antes solo cambiaba el texto de la barra de progreso y era fácil no verlo).
- Arreglado: al arrastrar archivos a la ventana de SyncroUmbral **sin haber abierto antes una carpeta del móvil**, el envío no llegaba. Ahora se crea la carpeta Descargas/SyncroUmbral del móvil y los archivos caen ahí. También arregla el botón «Enviar al móvil» en ese caso.

### Detalles técnicos
- `transfer.rs`: `mkdir` del destino antes de `ls` (el móvil responde «No es una carpeta» si no existe). Prueba nueva con un móvil simulado. El móvil no cambia salvo el número de versión.

## 0.8.1 — 2026-11-29

### Qué ha cambiado
- Los accesos directos se llaman **«SyncroUmbral WhatsApp»** (o el servicio que sea) y llevan **su icono**, que se descarga de la web oficial de ese servicio al marcar la estrella. Si no se consigue, se usa un cuadro de color con la inicial.
- Los accesos creados con la 0.8.0 se renombran solos.
- Los avisos emergentes del PC ya se ven con **las esquinas redondeadas**, sin el cuadro oscuro que tenían detrás.

### Detalles técnicos
- `icons.rs`: lee los `<link rel="icon">` de la página (solo https, máximo 1 MB por archivo) y guarda `icons/<id>.ico` en la carpeta de datos. El móvil no cambia salvo el número de versión.

## 0.8.0 — 2026-11-28

### Qué ha cambiado
- **Accesos directos a tus mensajerías**: en Mensajería, la estrella de cada servicio lo pone en el Escritorio y en el menú del icono junto al reloj. Se abre solo esa ventana, sin pasar por SyncroUmbral. Si la aplicación está bloqueada, se abre al desbloquearla (o al acercar el móvil).
- Abrir un servicio que ya estaba abierto trae su ventana al frente.
- Las tarjetas de ajustes en dos columnas ya no dejan huecos.

### Detalles técnicos
- `shortcuts.rs` (`IShellLinkW`), argumento `--web=ID`, mensaje `web` a la instancia en marcha y menú de bandeja dinámico. El móvil no cambia salvo el número de versión.

## 0.7.9 — 2026-11-27

### Qué ha cambiado
- **El modo completo se configura desde el propio programa**: nueva tarjeta en Móviles y ajustes con los pasos para cable y sin cable, los botones para instalar adb y scrcpy, y los campos para emparejar la depuración inalámbrica con el código (antes no había dónde escribirlo).
- **En el móvil, pestaña Info**: qué es lo mínimo para el modo básico, qué es opcional y qué exige el modo avanzado, con un botón para abrir las Opciones de desarrollador.
- La guía de instalación explica ambos modos paso a paso, con las particularidades de Xiaomi.
- El lector de notificaciones del móvil se vigila e intenta reactivar también cuando no hay conexión con el PC.
- **Actualizaciones con el instalador**: el PC ahora descarga el instalador, verifica su firma y su huella y lo ejecuta, en vez de reemplazar su propio archivo (algo que el antivirus puede tomar por malicioso).
- Una **copia suelta** ejecutada desde Descargas ya no se activa sola con Windows; Ajustes te pide instalarla con el `setup.exe`.
- El PC muestra el **nombre del teléfono** («Redmi Note 13 Pro+ 5G») en lugar del código de modelo («23090RA98G»). Los móviles ya vinculados se corrigen solos al conectar con la app nueva.

## 0.7.8 — 2026-11-27

### Qué ha cambiado
- **Notificaciones que dejaban de llegar** (visto en un Xiaomi): si Android apaga el lector de notificaciones, la app ahora pide reactivarlo sola y, si no puede, lo avisa en Inicio con un botón «Reactivar».
- **La conexión vuelve sola después de actualizar la app del móvil**; antes había que abrirla.
- **Xiaomi, Redmi y POCO**: nuevo paso «Inicio automático» en Permisos, que abre la pantalla del sistema. Sin él, el teléfono cierra la app aunque tenga todos los permisos.
- **Los archivos van a Descargas/SyncroUmbral**: lo enviado del PC al móvil cae ahí (si no has abierto otra carpeta en el panel «Móvil»), y lo que traes al PC, en Descargas\SyncroUmbral.
- **Ventana de «Enviar al PC» nueva** y avisos de la app con el mismo diseño.
- **El móvil explica qué datos usa antes de pedirlos**: al abrir la app y antes de cada permiso aparece un aviso con qué se transmite, para qué y que va solo a tu PC, con la opción de no aceptar.
- **«Configurar paso a paso»** en Permisos: recorre los permisos que faltan y, si Android bloquea uno por haber instalado desde un APK, explica cómo desbloquearlo y abre la pantalla.
- La sección Info tiene la política de privacidad y las instrucciones actualizadas.
- La lista de aplicaciones del PC muestra las que tienen icono en el móvil.

### Detalles técnicos
- Preparación para Google Play (ver `docs/PLAY.md`): `targetSdk` 36, Android Gradle Plugin 8.9.1 y Gradle 8.11.1, servicio en primer plano `connectedDevice`, `<queries>` en lugar de `QUERY_ALL_PACKAGES`, sin `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, telefonía opcional, se genera el `.aab`.
- Corregido: «Hacer sonar» fallaba en Android 8 (`setLooping` es de Android 9).

## 0.7.7 — 2026-11-25

### Qué ha cambiado
- **Aviso cuando hay una versión nueva**: además de la franja dentro de la ventana, aparece un aviso emergente (aunque SyncroUmbral esté en la bandeja) con el botón «Actualizar ahora». Sale una vez por versión, cuando la aplicación está desbloqueada, y queda en Notificaciones. Se comprueba al abrir y cada 6 horas.
- **El aviso emergente ya no sale cortado** en pantallas con escalado (125 %, 150 %, típico en portátiles): el primer aviso se colocaba antes de conocer la escala y se salía por la derecha y por abajo.

### Detalles técnicos
- `toast_on_ui` recoloca la ventana emergente cuando ya existe (30, 150 y 500 ms). El móvil no cambia salvo el número de versión.

## 0.7.6 — 2026-11-24

### Qué ha cambiado
- **Botón «Silenciar» en las llamadas**: si te llaman y no quieres contestar, pulsa «Silenciar» y el PC deja de sonar sin colgar. La llamada sigue sonando en el móvil y puedes contestarla o rechazarla después. La siguiente llamada vuelve a sonar normal.
- **Los botones de arriba a la derecha explican para qué sirven**: al pasar el ratón por el del portapapeles («envía al móvil el texto que copiaste en el PC») y por el del sonido («hace sonar el móvil al máximo para que lo encuentres»), la explicación aparece bajo el título.
- **El repositorio ahora es https://github.com/JDR404/syncroumbral** (la cuenta de GitHub cambió de nombre; los enlaces antiguos redirigen). Las actualizaciones automáticas aceptan ambos nombres. Si tienes la 0.7.5, no verá esta versión como actualización: instala el `setup.exe` de la 0.7.6 una vez a mano y desde ahí vuelve a actualizarse sola.
- **La web ahora es https://www.syncroapp.dev/syncroumbral/** (antes `/umbral/`); los enlaces antiguos siguen funcionando. La página dice con claridad que Windows se bloquea al alejarte pero se abre con tu clave de Windows: SyncroUmbral no desbloquea Windows.

### Detalles técnicos
- `Core::silence_ring` y bandera `ring_silenced` (se reinicia cuando ya no hay llamada entrante); `Pill` con `hint` y `hovered`.
- 62 pruebas (nueva: `silencing_a_call_stops_the_pc_ring_without_ending_it`). El móvil no cambia salvo el número de versión.

## 0.7.5 — 2026-11-23

### Qué ha cambiado
- **Inicio con Windows explicado**: en Móviles y ajustes, debajo de «Iniciar con Windows», SyncroUmbral te dice si arrancará solo y, si no, por qué (Windows lo tiene desactivado, la ruta ya no existe, apunta a otra copia...). Con un botón para abrir la pantalla de Inicio de Windows.
- **Espacio en disco**: nueva tarjeta con lo que ocupan tus datos y las sesiones de mensajería. Si quedan datos de la versión anterior de SyncroUmbral (más de 1 GB en algunos equipos), ofrece borrarlos con confirmación; no se pierde nada porque la versión actual no los usa.
- **Vuelta atrás automática**: si una actualización no llega a arrancar bien dos veces seguidas, SyncroUmbral vuelve solo a la versión anterior y te avisa.
- Se actualizó una biblioteca interna (`url`) por un fallo de seguridad publicado el 20 de noviembre.

### Detalles técnicos
- Nuevo flujo de integración continua `.github/workflows/ci.yml` en cada push y pull request: pruebas y compilación en Windows, prueba de instalación y desinstalación silenciosas, `cargo audit` (con la excepción documentada RUSTSEC-2026-0387) y compilación del móvil (R8).
- `autostart::classify` y `Estado` (función pura con pruebas); `StartupApproved` se lee para detectar «desactivado en Windows».
- Vuelta atrás: marca `update-pending` («versión anterior
intentos»); se borra al llegar a «listo». Con un intento fallido previo, la copia nueva restaura `.old` (`rollback_files`), libera el puerto de instancia única y lanza la anterior con `--rolled-back=`. Con pruebas.
- 61 pruebas en total.

## 0.7.4 — 2026-11-22

### Qué ha cambiado
- **Panel de novedades dentro de la aplicación**: después de actualizar, SyncroUmbral se abre siempre con la ventana visible y muestra qué trae la versión nueva. Antes, con el actualizador anterior, se quedaba oculta en la bandeja sin decir nada.
- En Móviles y ajustes > Acerca de, el botón **«Novedades de esta versión»** abre ese mismo panel cuando quieras, sin conexión a Internet. «Todas las versiones» abre la lista completa en GitHub.
- El panel se cierra con «Entendido», con la X o pulsando fuera.

### Detalles técnicos
- Las notas salen de este `CHANGELOG.md`, incluido en el programa (`whats_new_text` en `glue.rs`, con pruebas).
- Si se detecta un cambio de versión al arrancar (por el archivo `last-version` o por `--updated-from`), la ventana se muestra aunque se haya lanzado con `--background`.

## 0.7.3 — 2026-11-22

### Qué ha cambiado
- Al actualizar, SyncroUmbral te avisa: «SyncroUmbral se actualizó a la versión X», con un botón para ver las novedades.
- La actualización ya no puede dejar la aplicación cerrada si la versión vieja y la nueva chocan al arrancar.
- Las pruebas automáticas de la comunicación con el móvil vuelven a ejecutarse: más seguridad de que vincular, bloquear y enviar archivos siguen funcionando bien en cada versión.

### Detalles técnicos
#### Actualizaciones
- Tras actualizar, la app se abre con la ventana visible y una franja **«SyncroUmbral se actualizó a la versión X (antes Y)»** con botón «Ver novedades» (notas de esa versión en GitHub). Antes se reabría oculta en la bandeja sin decir nada.
- La versión nueva espera a que la anterior libere el puerto de instancia única en vez de pedirle que se muestre (evita que la actualización termine sin ninguna copia en marcha).
- La app recuerda la última versión ejecutada (`last-version`): el aviso aparece también si se actualiza con el instalador o desde una versión antigua del actualizador.

#### Pruebas
- Las 26 pruebas de punta a punta del servidor y del protocolo (vinculación, código de un solo uso, límites antes de autenticar, bloqueo tras fallos, archivos compartidos, llamadas...) vuelven a ejecutarse: ahora usan una interfaz vacía en lugar del entorno de Tauri y corren con la versión Slint y en la CI (54 pruebas en total).
- Corregido: en las compilaciones de prueba en modo `--release` la carpeta de recepción de pruebas se ignoraba y la prueba escribía en `Descargas\SyncroUmbral`.

## 0.7.2 — 2026-11-22

### Instalador de Windows
- Nuevo instalador NSIS **por usuario, sin administrador** (`instalador/syncroumbral.nsi`, se genera con `instalador/compilar.ps1` y en CI): instala en `%LOCALAPPDATA%\SyncroUmbral`, se registra en «Aplicaciones instaladas» con metadatos completos, crea el acceso directo del menú Inicio (escritorio opcional), activa el inicio con Windows respetando si el usuario lo desactivó, y admite instalación y desinstalación silenciosas (`/S`).
- El desinstalador quita programa, accesos directos, inicio con Windows (solo si apunta a esta instalación) y el menú «Enviar al móvil», y pregunta antes de borrar los datos del usuario (en silencioso los conserva).
- La actualización automática actualiza también la versión mostrada en «Aplicaciones instaladas».
- Nueva tarjeta **Acerca de** en Móviles y ajustes: versión instalada, «Buscar actualizaciones» (dice si ya tienes la última) y enlaces a novedades, web, código en GitHub y privacidad.
- Probado de forma automática (instalación y desinstalación silenciosas, inicio desactivado respetado); pendiente la prueba con doble clic y reinicio en un Windows real.

### Arranque con Windows (causa raíz del fallo de inicio automático)
- `instalar.ps1` escribía la entrada de inicio con `reg.exe` desde Windows PowerShell 5.1, que pierde las comillas incrustadas (el valor quedaba **sin comillas** y, si la ruta tenía espacios, ni se escribía). Ahora usa `Set-ItemProperty` y comprueba lo escrito. Defecto real, pero **no era la causa** del fallo observado en el equipo de desarrollo.
- Causa del fallo en el equipo de desarrollo (verificada el 2026-11-21 con cinco reinicios): las instalaciones se hacían desde una terminal hija de la app de escritorio de Claude, que es un paquete MSIX. Windows **virtualiza** lo que esos procesos escriben en `%LOCALAPPDATA%`, `%APPDATA%` y `HKCU` (va a `%LOCALAPPDATA%\Packages\Claude_*\LocalCache` y `SystemAppData\Helium\User.dat`). Explorer, que lanza el inicio de sesión, no ve ni el ejecutable ni la entrada `Run`; ninguna entrada de prueba creada así arrancó, mientras que las de otras apps sí. **Instalar siempre desde una terminal normal o ejecutando el `.exe` publicado.** Validado: tras instalar desde una PowerShell abierta desde el menú Inicio y reiniciar, la app arrancó sola en la bandeja.
- La app **verifica en cada arranque** su entrada de inicio (comillas, ruta existente) y la **repara** si está mal; nunca la recrea si el usuario la desactivó (se recuerda en `autostart-off`) ni toca una entrada que apunte a otra copia existente.
- `startup.log` registra ahora el contexto del arranque (ejecutable, carpeta de trabajo, usuario, versión) y el estado de la entrada de inicio.
- Pruebas unitarias de la lógica de reparación (`autostart.rs`).

## 0.7.1 — 2026-11-20

### Arranque con Windows
- El arranque ya no se rinde en silencio: si al iniciar sesión el puerto de «una sola copia» está ocupado, o el agente o la ventana tardan en poder crearse, **reintenta unos segundos** y, si aun así no puede comprobar copias duplicadas, arranca igualmente.
- Nuevo registro de arranque `startup.log` (en `%APPDATA%pp.syncroapp.umbral`, máx. ~64 KB) con el motivo si la app no llega a abrirse. Corrige y diagnostica el caso de que, tras encender el PC, la app no apareciera en la bandeja.

## 0.7.0 — 2026-11-20

### Interfaz del PC
- **Archivos con vista previa**: las imágenes (y, del móvil, también los vídeos) muestran su miniatura en ambos paneles, que van apareciendo poco a poco. Botón para alternar entre **lista** y **cuadrícula** en cada panel; en cuadrícula el nombre completo (y tamaño y fecha) aparece al pasar el ratón, y la casilla de la esquina marca el elemento.
- **Zona de arrastre** en el panel derecho (reemplaza el «Consejo»): se ilumina al arrastrar un archivo sobre la ventana y dice claramente dónde queda cada cosa (carpeta abierta del móvil, `Descargas\SyncroUmbral` en el PC y destino de «Traer al PC»).
- **Notificaciones en columnas**: las tarjetas se reparten por el ancho de la ventana en vez de ocupar una fila entera cada una.
- Galería: los botones de álbum quedan siempre por encima de las fotos al hacer scroll.

### Distribución y licencia
- Licencia **GPL-3.0-or-later** (`LICENSE`), compatible con Slint bajo GPLv3.
- Página del proyecto: https://www.syncroapp.dev/umbral/, con política de firma (`#firma`) y **política de privacidad propia** (https://www.syncroapp.dev/umbral/privacidad).
- Ficha del repositorio en GitHub actualizada: página web, descripción y temas.
- La compilación del `.exe` en GitHub Actions se probó con éxito (pruebas + compilación + artefacto sin firmar).
- Compilación del `.exe` en **GitHub Actions** (`.github/workflows/build-windows.yml`): pruebas, compilación y huella SHA-256 del ejecutable.
- Firma de Windows con **SignPath Foundation**: solicitud enviada el 2026-11-19; preparada pero inactiva hasta que aprueben el proyecto (`.signpath/artifact-configuration.xml`, trabajo `firmar` condicionado a variables del repositorio). Guía en `docs/FIRMA.md`. Mientras tanto los ejecutables siguen **sin firma de Windows**.

## 0.6.0 — 2026-11-19

### Correcciones importantes
- **Quitar un móvil lo desvincula de verdad.** Antes, al quitarlo de la lista del PC, la sesión ya abierta seguía conectada y el móvil seguía creyéndose vinculado.
  Ahora el PC corta la sesión en el siguiente latido (≤ 2 s) y el móvil, al recibir «dispositivo no vinculado», borra su vinculación y deja de reconectar.
- **Ajustes de la 0.4.0 y 0.5.0 pisaban los del agente** (ambos usaban `settings.json`): el agente registraba «MANIPULADO» y descartaba sus ajustes (modo completo, silenciar en llamadas, apps silenciadas). Los de la interfaz pasan a `ui-settings.json`; al arrancar se migra el archivo viejo.
  Si usabas «Modo completo» o tenías apps silenciadas, vuelve a activarlos.
- **Portapapeles del móvil al PC fiable**: el botón «Copiar al PC» reintenta leer el portapapeles (Android da el foco con retraso) y el PC deja el texto directamente en su portapapeles.

### Archivos
- Una carpeta se abre con **un clic**; una casilla marca cualquier elemento. Antes un clic marcaba la carpeta y no se podía entrar.
- **Filtro por nombre** y «Marcar todo» en cada panel; se ve a qué carpeta irá cada copia («Enviar al móvil a: ...», «Traer al PC a: ...»).
- La barra de desplazamiento ya no tapa botones ni mensajes en Archivos, Llamadas y Mensajes.

### Mensajería
- Diseño en tarjetas con varias columnas; más servicios (Mensajes de Google con SMS y RCS, Discord, Slack, X, LinkedIn, Gmail, Outlook, Teams).
- **Añade tus propios servicios**: nombre y dirección https; se abren aislados en Edge con la sesión guardada. Se pueden quitar.

### Seguridad (ver [docs/SEGURIDAD.md](docs/SEGURIDAD.md))
- El PC solo atiende conexiones de la red local (privadas, enlace local, Tailscale o el propio equipo): se cortan las de direcciones públicas.
- **Actualizaciones firmadas**: la lista de huellas debe llevar la firma ECDSA P-256 del autor; una cuenta de GitHub comprometida ya no basta para colar un ejecutable.
- El móvil limita las llamadas (6 cada 10 min) y los SMS (15 cada 10 min) que puede pedir el PC.
- Nueva prueba: quitar un móvil corta su sesión.
- Botón «Copiar el código» de vinculación (para vincular sin cámara).

## 0.5.0 — 2026-11-19

### Rediseño de la interfaz
- **Notificaciones**: cada una en una sola línea (los correos y resúmenes ya no se montan unos sobre otros).
- **Pantalla completa**: las páginas usan todo el ancho; en pantallas grandes aparece un **panel derecho** con la batería del móvil y **acciones rápidas** (portapapeles al móvil, hacer sonar, ir a Archivos o a la galería).
- **Acciones rápidas siempre visibles** en la cabecera de cada página (antes el portapapeles estaba escondido en Ajustes).
- **Galería por álbumes**: todas las carpetas con fotos o vídeos (cámara, capturas, WhatsApp, descargas...), no solo la cámara. La cuadrícula se ajusta al ancho.
- **Aplicaciones**: mosaico con los **iconos reales** de las apps y búsqueda.
- **Tipografía Inter** incrustada (más nítida que la del sistema) e **iconos vectoriales** en menú y botones; menú plegado solo con iconos.
- **Ajustes**: cada tarjeta explica lo que hace; en pantalla ancha se reparten en dos columnas; las explicaciones ya no se cortan.
- Móvil (0.5.0): la galería consulta MediaStore para ver todos los álbumes.
- Licencias de terceros: fuente Inter (SIL OFL 1.1) e iconos Material Design (Apache 2.0); ver `docs/SLINT.md`.

## 0.4.0 — 2026-11-19

### Paridad con Phone Link
- **Galería** con miniaturas y vídeos, "cargar más" y traer lo seleccionado al PC.
- **Contactos, llamadas y historial**: marcar desde el PC, llamar a un contacto o devolver una llamada.
- **Mensajes SMS**: conversaciones y mensajes; enviar. Solo SMS (ver [docs/FUNCIONES.md](docs/FUNCIONES.md)).
- **Arrastrar y soltar** archivos desde el Explorador sobre la ventana, y **«Enviar al móvil con SyncroUmbral»** en el clic derecho.
- **Portapapeles** en ambos sentidos: botón «Enviar portapapeles al móvil» en el PC y «Copiar al PC» en la notificación del móvil.

### Mejoras propias
- **Códigos de verificación**: botón «Copiar código» en notificaciones y SMS.
- **Buscar el móvil**: lo hace sonar al máximo hasta un minuto.
- **Bloquear Windows al alejarte** (opcional), **ocultar el contenido de los avisos** y **silenciar avisos por palabras**.
- **Copia automática de fotos nuevas** al PC (opcional).
- **Actualización automática**: aviso de versión nueva y reemplazo con verificación de huella.

### Interfaz y agente
- Nuevas páginas Galería, Llamadas y Mensajes; ajustes en tarjetas (Seguridad y avisos, Copias y envío rápido, Acciones del móvil).
- Icono de la ventana y del ejecutable.
- Móvil (0.4.0): permisos opcionales de contactos, llamar, registro de llamadas y SMS en la pestaña Permisos.

## 0.3.0 — 2026-11-19

### Interfaz nativa con Slint (sin WebView)
- **SyncroUmbral nativo** en [`desktop-slint/`](desktop-slint): un proceso y ~8 MB privados con la ventana abierta y el móvil conectado
  (la versión Tauri usa ~230 MB en 7 procesos). Misma carpeta de datos y mismos móviles vinculados. Ver [docs/SLINT.md](docs/SLINT.md).
- Archivos, notificaciones con respuesta y controles del reproductor, llamadas, aplicaciones del móvil en el PC, mensajería en una ventana
  aislada de Edge, vinculación por QR, ajustes, aviso emergente, bandeja e instancia única.
- Instalador de usuario: `desktop-slint/instalar.ps1`.

### Agente
- El agente ya no depende de Tauri: nuevo trait `Ui` (`ui.rs`) y módulos compartidos (`api`, `boot`, `autostart`, `services`). La versión
  Tauri lo implementa con `tauri_ui.rs`. Sin cambios de comportamiento: las 43 pruebas siguen pasando.

## 0.2.0 — 2026-11-17

### Nuevo
- **Botones Bloquear y Desbloquear en la notificación del móvil** (y en "Acciones rápidas" de la app): se bloquea o desbloquea SyncroUmbral
  del PC sin abrir la app. Desbloquear exige tener el teléfono desbloqueado. Nuevo mensaje `unlock_pc` en el [protocolo](docs/PROTOCOLO.md),
  atendido solo dentro de una sesión autenticada y con el móvil presente.
- Listas de archivos y apps manejables con teclado (flechas, Espacio, Intro); Escape cierra los diálogos; roles ARIA y foco visible.

### Interfaz del PC
- El panel lateral se pliega solo en ventanas estrechas (860 px ya era inutilizable en Archivos).
- Nombres de archivo legibles: tamaño y fecha en dos líneas, nombre completo al pasar el ratón.
- Barras de portapapeles y de Aplicaciones que se ajustan en vez de partir el texto; marca "SyncroUmbral" ya no se corta.
- El aviso "El móvil no está conectado" se lee entero dentro del panel.
- La pantalla de llamada respeta el panel plegado.
- Los avisos periódicos (mensajería web, apps abiertas) se pausan con la ventana oculta; se respeta "reducir movimiento".

### App Android
- Los márgenes respetan las barras del sistema (Android 15 dibuja a pantalla completa): la barra inferior ya no choca con los gestos.
- Se conserva la sección abierta al girar el móvil.
- Si el PC no aparece, la espera entre reintentos crece de 3 s a 30 s (antes, cada 3 s sin parar: gastaba batería con el PC apagado).
- Los hilos de peticiones se cierran al detener la conexión.

### Audio (corrección importante)
- El silenciado del resto de sonidos durante una llamada ya **no toca mejoradores o mezcladores de audio** (FxSound, Voicemeeter...): por
  ellos pasa todo el audio del PC y silenciarlos lo dejaba mudo, también el timbre.
- Las pruebas automáticas ya no pueden silenciar el audio real (antes, al terminar el programa de pruebas, el hilo se cortaba antes de
  restaurar y dejaba sesiones mudas). Las dos pruebas que lo usan de verdad son `#[ignore]`.
- Nueva prueba de reparación: `cargo test --manifest-path desktop/src-tauri/Cargo.toml repair_audio -- --ignored`.

### Documentación
- README reescrito (cómo funciona, estructura, compilar y probar, hoja de ruta) y nuevo [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md).

### Verificación
- 43 pruebas automáticas del PC pasan (3 ignoradas a propósito por tocar el audio real).
- App Android de producción firmada, no depurable, probada en un Pixel 9 Pro con Android 17: vinculación, conexión estable y los dos botones
  de la notificación contra el PC.

## 0.1.0 — 2026-11-07

Primera versión: presencia y bloqueo, archivos, compartir, notificaciones con respuesta, llamadas, apps del móvil en el PC,
mensajería web, modos básico y completo, y la auditoría de seguridad inicial.
