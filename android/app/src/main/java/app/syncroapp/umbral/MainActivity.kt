package app.syncroapp.umbral

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.ViewCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.navigation.NavigationBarView
import com.google.android.material.navigationrail.NavigationRailView
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.zxing.integration.android.IntentIntegrator
import org.json.JSONObject
import com.google.android.material.R as M

/**
 * Aplicación de gestión de SyncroUmbral en el móvil, separada en cuatro secciones:
 * Inicio (estado y acciones rápidas), Permisos, Ajustes (modo, conexión, vinculación, pruebas) e Información.
 */
/** Identificador de la app antes de la 0.9.0. */
private const val OLD_PACKAGE = "app.syncroapp.umbral"

class MainActivity : AppCompatActivity() {
    private companion object {
        const val SITE = "https://www.syncroapp.dev/syncroumbral/"
        const val REQ_PICK = 10
        const val AUTOSTART = "Inicio automático"
        val PAGES = listOf("Inicio", "Permisos", "Ajustes", "Info")
        val PAGE_IDS = listOf(R.id.nav_home, R.id.nav_permissions, R.id.nav_settings, R.id.nav_info)
        val PAGE_ICONS = listOf(R.drawable.ic_home, R.drawable.ic_shield, R.drawable.ic_tune, R.drawable.ic_info)
    }

    private lateinit var store: Store
    private lateinit var appearance: Appearance
    private lateinit var ui: Ui
    private lateinit var nav: NavigationBarView
    private lateinit var statusBadge: FrameLayout
    private lateinit var connView: TextView
    private lateinit var connSub: TextView
    private lateinit var permAlert: View
    private lateinit var permAlertText: TextView
    private lateinit var a11yAlert: View
    private lateinit var a11yText: TextView
    private lateinit var batteryAlert: View
    private lateinit var batteryText: TextView
    private lateinit var pairCard: View
    private lateinit var quickCard: View
    private lateinit var permSummary: TextView
    private lateinit var permProgress: LinearProgressIndicator
    private lateinit var linkedText: TextView
    private lateinit var unpairButton: MaterialButton
    private lateinit var otherPcButton: MaterialButton
    private lateinit var otherPc: View
    private var showOtherPc = false
    private lateinit var keepAliveSwitch: MaterialSwitch
    private lateinit var modeToggle: MaterialButtonToggleGroup
    private var modeBasicId = 0
    private var modeAdvancedId = 0
    private lateinit var modeText: TextView
    private lateinit var wizardButton: MaterialButton
    private lateinit var notifAlert: View
    private var listenerDownSince = 0L
    private var lastRebind = 0L
    private val rows = ArrayList<PermRow>()
    private val wizard = ArrayDeque<PermRow>()
    private var wizardTotal = 0
    private var waiting: PermRow? = null
    private val pages = ArrayList<View>()
    private var page = 0
    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1000)
        }
    }

    /**
     * Una fila de la lista de permisos. [disclosure] es el aviso que se acepta antes de pedirlo; [restricted] marca los que
     * Android bloquea («ajustes restringidos») cuando la app se instaló desde un archivo APK.
     */
    private class PermRow(
        val title: String, val desc: String, val disclosure: String, val restricted: Boolean,
        val granted: () -> Boolean, val ask: () -> Unit,
    ) {
        lateinit var status: TextView
        lateinit var button: MaterialButton
        lateinit var revoke: MaterialButton
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Appearance.beforeCreate(this)
        super.onCreate(savedInstanceState)
        store = Store(this)
        appearance = Appearance(this)
        ui = Ui(this)
        KeyManager.ensureKey()
        buildRows()
        if (savedInstanceState == null) warnOldApp()

        // En pantallas anchas (tableta o apaisado) las secciones van en un lateral; en el teléfono, abajo.
        val wide = resources.configuration.screenWidthDp >= 600
        nav = if (wide) NavigationRailView(this) else com.google.android.material.bottomnavigation.BottomNavigationView(this)
        nav.labelVisibilityMode = NavigationBarView.LABEL_VISIBILITY_LABELED
        PAGES.forEachIndexed { i, name -> nav.menu.add(0, PAGE_IDS[i], i, name).setIcon(PAGE_ICONS[i]) }
        nav.setOnItemSelectedListener { show(PAGE_IDS.indexOf(it.itemId)); true }

        // Cabecera: el logo en su recuadro, con aire, junto al nombre.
        val bar = ui.row().apply { setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(12)) }
        bar.addView(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.ic_logo)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(ui.color(M.attr.colorSurfaceContainerHigh))
                cornerRadius = ui.dp(12).toFloat()
            }
            setPadding(ui.dp(6), ui.dp(6), ui.dp(6), ui.dp(6))
        }, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)).apply { marginEnd = ui.dp(12) })
        bar.addView(ui.text("SyncroUmbral", M.style.TextAppearance_Material3_TitleLarge, ui.primary).also {
            ViewCompat.setAccessibilityHeading(it, true)
        })

        val body = FrameLayout(this)
        pages += ui.page(buildHome())
        pages += ui.page(buildPermissions())
        pages += ui.page(buildSettings())
        pages += ui.page(buildInfo())
        for (p in pages) body.addView(p)

        // Sin esto, el campo del código toma el foco al abrir.
        val main = ui.column().apply { isFocusableInTouchMode = true }
        main.addView(bar)
        main.addView(body, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        val root = LinearLayout(this).apply { orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL }
        if (wide) {
            root.addView(nav, LinearLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT))
            root.addView(main, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f))
        } else {
            root.addView(main, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            root.addView(nav, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        setContentView(root)
        Appearance.systemBars(this)
        // Android 15 dibuja bajo las barras del sistema: los márgenes se calculan con las barras reales (y el recorte de la cámara).
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout()
            )
            main.setPadding(if (wide) 0 else bars.left, bars.top, bars.right, 0)
            if (wide) nav.setPadding(bars.left, bars.top, 0, bars.bottom) else nav.setPadding(bars.left, 0, bars.right, bars.bottom)
            insets
        }
        // La barra de navegación ya recibe sus márgenes arriba: que no los sume otra vez.
        ViewCompat.setOnApplyWindowInsetsListener(nav) { _, insets -> insets }
        root.requestApplyInsets()
        val first = savedInstanceState?.getInt("page") ?: 0
        nav.selectedItemId = PAGE_IDS[first]
        show(first)

        if (store.hasPc) LinkService.start(this)
        // Primer arranque (o actualización desde una versión sin este aviso): se explica qué datos se usan antes de pedir nada.
        if (!store.consent && savedInstanceState == null) withConsent { goTo(1) }
        handleIntent(intent)
    }

    private fun goTo(i: Int) {
        nav.selectedItemId = PAGE_IDS[i]
    }

    private fun show(i: Int) {
        page = i
        pages.forEachIndexed { n, v -> v.visibility = if (n == i) View.VISIBLE else View.GONE }
    }

    // ------------------------------------------------------------------ Inicio

    private fun buildHome(): LinearLayout {
        val c = ui.column()

        val conn = ui.card(c, padding = 20).apply { gravity = Gravity.CENTER_HORIZONTAL }
        statusBadge = ui.badgeIcon(R.drawable.ic_desktop, ui.color(M.attr.colorSurfaceContainerHighest), ui.muted, 72)
        conn.addView(statusBadge)
        connView = ui.text("", M.style.TextAppearance_Material3_HeadlineSmall).apply { gravity = Gravity.CENTER }
        connView.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        connSub = ui.body("").apply { gravity = Gravity.CENTER }
        conn.addView(connView, ui.lp(top = 12))
        conn.addView(connSub, ui.lp(top = 4))

        // Avisos compactos: solo aparecen si hay algo que decir
        alert(c, "Revisar") { goTo(1) }.let { permAlert = it.first; permAlertText = it.second }
        alert(c, "Entendido") {
            store.dismissedA11y = accessibilityPackages().joinToString(",")
            render()
        }.let { a11yAlert = it.first; a11yText = it.second }
        alert(c, "Reactivar") {
            NotifService.ensureBound(this)
            toast("Pidiendo a Android que reactive las notificaciones…")
        }.let {
            notifAlert = it.first
            it.second.text =
                "El lector de notificaciones está detenido: al PC no le llega ninguna. Si no se reactiva, quite y vuelva a dar el acceso a las notificaciones."
        }
        alert(c, null) {}.let { batteryAlert = it.first; batteryText = it.second }

        // Sin PC vinculado: vincular es lo único que importa
        val pair = ui.card(c)
        pair.addView(ui.title("Vincular con el PC"))
        pair.addView(ui.body("En el PC: Móviles y ajustes, \"Generar código\". ¿No tienes SyncroUmbral en el PC? Mira la sección Info."), ui.lp(top = 4, bottom = 12))
        addPairingControls(pair)
        pairCard = pair.parent as View

        // Acciones rápidas (solo con el PC conectado): dos por fila; una si la letra es muy grande o la pantalla, estrecha.
        val quick = ui.column()
        quick.addView(ui.section("Acciones rápidas"))
        val oneColumn = resources.configuration.fontScale > 1.15f || resources.configuration.screenWidthDp < 340
        val tiles = listOf(
            tile(R.drawable.ic_upload, "Enviar archivo al PC", true) { pickFiles() },
            tile(R.drawable.ic_clipboard, "Enviar portapapeles al PC", false) { sendClipboard() },
            tile(R.drawable.ic_lock, "Bloquear SyncroUmbral en el PC", false) { lockPc() },
            tile(R.drawable.ic_lock_open, "Desbloquear SyncroUmbral en el PC", false) { unlockPc() },
        )
        for (line in tiles.chunked(if (oneColumn) 1 else 2)) {
            val row = ui.row().apply { isBaselineAligned = false }
            line.forEachIndexed { n, t ->
                row.addView(t, LinearLayout.LayoutParams(0, MATCH_PARENT, 1f).apply { if (n > 0) marginStart = ui.dp(12) })
            }
            quick.addView(row, ui.lp(bottom = 12))
        }
        c.addView(quick)
        quickCard = quick
        return c
    }

    /** Botón grande de acción rápida: icono arriba y texto completo, sin recortes. */
    private fun tile(icon: Int, label: String, main: Boolean, onClick: () -> Unit): View {
        val card = com.google.android.material.card.MaterialCardView(this, null, M.attr.materialCardViewFilledStyle).apply {
            radius = ui.dp(20).toFloat()
            setCardBackgroundColor(ui.color(if (main) M.attr.colorPrimaryContainer else M.attr.colorSurfaceContainerHigh))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val fg = ui.color(if (main) M.attr.colorOnPrimaryContainer else M.attr.colorOnSurface)
        val inner = ui.column().apply { setPadding(ui.dp(16), ui.dp(16), ui.dp(16), ui.dp(16)); minimumHeight = ui.dp(104) }
        inner.addView(ui.icon(icon, fg, 28))
        inner.addView(ui.text(label, M.style.TextAppearance_Material3_TitleSmall, fg), ui.lp(top = 12))
        card.addView(inner)
        return card
    }

    /** Aviso: icono, texto y, si hay algo que hacer, un botón. Devuelve la tarjeta y su texto. */
    private fun alert(parent: ViewGroup, button: String?, onClick: () -> Unit): Pair<View, TextView> {
        val inner = ui.card(parent, padding = 12)
        val card = inner.parent as com.google.android.material.card.MaterialCardView
        card.setCardBackgroundColor(ui.res(R.color.su_warn_container))
        val warn = ui.res(R.color.su_warn)
        val line = ui.row()
        line.addView(ui.icon(R.drawable.ic_warning, warn))
        val message = ui.text("", M.style.TextAppearance_Material3_BodyMedium, warn).apply { setPadding(ui.dp(12), 0, ui.dp(4), 0) }
        line.addView(message, ui.weight())
        inner.addView(line)
        if (button != null) {
            val action = ui.button(button, Ui.Kind.TEXT) { onClick() }
            action.setTextColor(warn)
            // Al lado del texto si cabe; debajo con la letra grande.
            if (resources.configuration.fontScale > 1.15f) inner.addView(action, ui.lp(width = WRAP_CONTENT).apply { gravity = Gravity.END })
            else line.addView(action)
        }
        return card to message
    }

    private fun addPairingControls(target: LinearLayout) {
        target.addView(ui.button("Escanear QR del PC", iconRes = R.drawable.ic_qr) { scan() }, ui.lp())
        val (box, manual) = ui.field("…o pega aquí el código de vinculación", lines = 2)
        manual.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        target.addView(box, ui.lp(top = 12, bottom = 8))
        target.addView(ui.button("Vincular con el código", Ui.Kind.TONAL) { pair(manual.text.toString().trim()) }, ui.lp())
    }

    // ---------------------------------------------------------------- Permisos

    private fun buildPermissions(): LinearLayout {
        val c = ui.column()
        val head = ui.card(c)
        head.addView(ui.title("Permisos"))
        permSummary = ui.body("")
        head.addView(permSummary, ui.lp(top = 4))
        permProgress = LinearProgressIndicator(this).apply {
            max = rows.size
            trackCornerRadius = ui.dp(4)
            trackThickness = ui.dp(8)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        head.addView(permProgress, ui.lp(top = 12))
        wizardButton = ui.button("Configurar paso a paso", iconRes = R.drawable.ic_play) { startWizard() }
        head.addView(wizardButton, ui.lp(top = 12))
        for (r in rows) buildRow(c, r)
        return c
    }

    /** Los permisos que SyncroUmbral usa, qué hace cada uno y cómo se concede. */
    private fun buildRows() {
        rows += PermRow(
            "Acceso a los archivos", "Ver y copiar los archivos del móvil desde el PC.", Disclosures.FILES, false,
            { FileOps.hasAccess() }, { askFileAccess() }
        )
        rows += PermRow(
            "Acceso a las notificaciones", "Mostrar las notificaciones en el PC y responderlas.", Disclosures.NOTIFICATIONS, true,
            { NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName) }, { askNotifAccess() }
        )
        rows += PermRow(
            "Avisos de la app", "Mostrar el aviso de que SyncroUmbral está conectado.", Disclosures.APP_NOTICES, false,
            { Build.VERSION.SDK_INT < 33 || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED },
            { requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) }
        )
        rows += PermRow(
            "Contestar llamadas", "Contestar y colgar llamadas normales desde el PC.", Disclosures.ANSWER_CALLS, false,
            { CallOps.canAnswerPhone(this) }, { askAnswerCalls() }
        )
        rows += PermRow(
            "Contactos", "Ver tus contactos en el PC para llamarles (opcional).", Disclosures.CONTACTS, false,
            { checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED },
            { requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 4) }
        )
        rows += PermRow(
            "Llamar y registro de llamadas", "Marcar desde el PC y ver el historial de llamadas (opcional).", Disclosures.CALLS, true,
            {
                checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED &&
                    checkSelfPermission(Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED
            },
            { requestPermissions(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_CALL_LOG), 5) }
        )
        rows += PermRow(
            "Mensajes SMS", "Leer y enviar SMS desde el PC (opcional; no incluye MMS ni RCS).", Disclosures.SMS, true,
            {
                checkSelfPermission(Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
                    checkSelfPermission(Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
            },
            { requestPermissions(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS), 6) }
        )
        rows += PermRow(
            "Mostrar sobre otras apps", "Necesario para contestar llamadas de WhatsApp y similares desde el PC.", Disclosures.OVERLAY, true,
            { CallOps.canOverlay(this) }, { askOverlay() }
        )
        rows += PermRow(
            "Uso en segundo plano", "Que Android no corte la conexión al ahorrar batería.", Disclosures.BATTERY, false,
            { (getSystemService(POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(packageName) }, { openAppSettings() }
        )
        if (isXiaomi()) {
            rows += PermRow(
                AUTOSTART, "Imprescindible en este teléfono para que no se cierre.", Disclosures.AUTOSTART, false,
                { store.autostartDone }, { openAutostart() }
            )
        }
    }

    private fun isXiaomi() = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco")

    private fun openAutostart() {
        try {
            startActivity(Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
        } catch (_: Exception) {
            openAppSettings()
        }
    }

    // ------------------------------------------------- Consentimiento y asistente de permisos

    /** Aviso general de datos: sin aceptarlo no se vincula ningún PC ni se pide ningún permiso. */
    /**
     * Hasta la 0.8.x la app tenía otro identificador: Android las trata como dos apps distintas y la nueva no puede leer la
     * vinculación de la anterior. Si sigue instalada, se explica y se lleva a su ficha para desinstalarla.
     */
    private fun warnOldApp() {
        if (packageName == OLD_PACKAGE || runCatching { packageManager.getPackageInfo(OLD_PACKAGE, 0) }.isFailure) return
        dialog(
            "Tienes la versión anterior instalada",
            "Esta SyncroUmbral cambió de identificador y Android la trata como una app nueva: la vinculación y los permisos " +
                "no pasan solos.\n\n1. Desinstala la anterior (si no, las dos intentarán conectarse).\n" +
                "2. Vuelve a escanear el QR del PC.\n3. Da los permisos otra vez.\n\nTu PC y tus archivos no se tocan."
        )
            .setPositiveButton("Ver la anterior") { _, _ ->
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$OLD_PACKAGE")))
            }
            .setNegativeButton("Más tarde", null)
            .show()
    }

    private fun withConsent(then: () -> Unit) {
        if (store.consent) {
            then()
            return
        }
        dialog("Qué datos usa SyncroUmbral", Disclosures.GENERAL)
            .setPositiveButton("Aceptar") { _, _ -> store.consent = true; then() }
            .setNegativeButton("Ahora no") { _, _ -> endWizard() }
            .setNeutralButton("Privacidad") { _, _ -> openPrivacy() }
            .show()
    }

    /** No se cierra al tocar fuera ni con «atrás»: solo cuenta lo que el usuario elige con un botón. */
    private fun dialog(title: String, message: String) =
        MaterialAlertDialogBuilder(this).setTitle(title).setMessage(message).setCancelable(false)

    /** Aviso destacado del permiso y, solo si se acepta, la petición a Android. */
    private fun disclose(r: PermRow, step: String?, onSkip: (() -> Unit)?) = withConsent {
        val d = dialog(if (step == null) r.title else "$step · ${r.title}", r.disclosure)
            .setPositiveButton("Aceptar y permitir") { _, _ -> waiting = r; r.ask() }
            .setNegativeButton(if (onSkip == null) "Ahora no" else "Omitir") { _, _ -> onSkip?.invoke() }
        if (onSkip != null) d.setNeutralButton("Salir") { _, _ -> endWizard() }
        d.show()
    }

    private fun startWizard() = withConsent {
        endWizard()
        wizard.addAll(rows.filter { !it.granted() })
        wizardTotal = wizard.size
        nextStep()
    }

    private fun nextStep() {
        val r = wizard.removeFirstOrNull()
        if (r == null) {
            endWizard()
            toast("Configuración de permisos terminada")
            return
        }
        if (r.granted()) {
            nextStep()
            return
        }
        disclose(r, "Paso ${wizardTotal - wizard.size} de $wizardTotal") { nextStep() }
    }

    private fun endWizard() {
        wizard.clear()
        wizardTotal = 0
        waiting = null
    }

    /** Al volver de la pantalla o del diálogo de Android: si se concedió, siguiente paso; si no, se explica qué hacer. */
    private fun checkWaiting() {
        val r = waiting ?: return
        waiting = null
        if (r.title == AUTOSTART && !r.granted()) {
            dialog(AUTOSTART, "¿Activó «Inicio automático» para SyncroUmbral?")
                .setPositiveButton("Sí, quedó activado") { _, _ ->
                    store.autostartDone = true
                    if (wizardTotal > 0) nextStep()
                }
                .setNeutralButton("Abrir otra vez") { _, _ -> waiting = r; r.ask() }
                .setNegativeButton("Todavía no") { _, _ -> if (wizardTotal > 0) nextStep() }
                .show()
            return
        }
        if (r.granted()) {
            if (wizardTotal > 0) nextStep()
            return
        }
        val help = if (r.restricted && Build.VERSION.SDK_INT >= 33)
            "Si la opción aparece atenuada o Android dice que es un ajuste restringido (pasa al instalar desde un archivo APK):\n\n" +
                "1. Toque «Información de la app».\n2. Abra el menú de tres puntos (arriba a la derecha).\n" +
                "3. Elija «Permitir ajustes restringidos».\n4. Vuelva aquí y toque «Intentar de nuevo»."
        else
            "Android no lo concedió. Puede intentarlo de nuevo o activarlo en «Información de la app», en Permisos."
        dialog("Todavía falta: ${r.title}", help)
            .setPositiveButton("Intentar de nuevo") { _, _ -> waiting = r; r.ask() }
            .setNeutralButton("Información de la app") { _, _ -> waiting = r; openAppSettings() }
            .setNegativeButton(if (wizardTotal > 0) "Omitir" else "Cerrar") { _, _ -> if (wizardTotal > 0) nextStep() }
            .show()
    }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    private fun openDeveloperOptions() {
        try {
            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        } catch (_: Exception) {
            toast("Actívelas primero: Ajustes, Acerca del teléfono, 7 toques en «Número de compilación».")
        }
    }

    private fun openPrivacy() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Disclosures.PRIVACY_URL)))
        } catch (_: Exception) {
            toast(Disclosures.PRIVACY_URL)
        }
    }

    private fun permIcon(r: PermRow) = when (r.disclosure) {
        Disclosures.FILES -> R.drawable.ic_folder
        Disclosures.NOTIFICATIONS, Disclosures.APP_NOTICES -> R.drawable.ic_bell
        Disclosures.ANSWER_CALLS, Disclosures.CALLS -> R.drawable.ic_phone
        Disclosures.CONTACTS -> R.drawable.ic_person
        Disclosures.SMS -> R.drawable.ic_sms
        Disclosures.OVERLAY -> R.drawable.ic_layers
        Disclosures.BATTERY -> R.drawable.ic_battery
        else -> R.drawable.ic_play
    }

    private fun buildRow(parent: ViewGroup, r: PermRow) {
        val box = ui.card(parent)
        val line = ui.row().apply { gravity = Gravity.TOP }
        line.addView(ui.badgeIcon(permIcon(r), ui.color(M.attr.colorSecondaryContainer), ui.color(M.attr.colorOnSecondaryContainer)))
        val texts = ui.column().apply { setPadding(ui.dp(16), 0, 0, 0) }
        texts.addView(ui.title(r.title))
        texts.addView(ui.body(r.desc), ui.lp(top = 2))
        line.addView(texts, ui.weight())
        box.addView(line)

        val actions = ui.row().apply { setPadding(ui.dp(56), ui.dp(4), 0, 0) }
        r.status = ui.text("", M.style.TextAppearance_Material3_LabelLarge)
        actions.addView(r.status, ui.weight(end = 8))
        r.button = ui.button("Permitir", Ui.Kind.TONAL) { endWizard(); disclose(r, null, null) }
        r.button.contentDescription = "Permitir: ${r.title}"
        actions.addView(r.button)
        // Concedido: Android no deja que una app se quite permisos sola; se lleva a la pantalla donde se quita.
        r.revoke = ui.button("Quitar", Ui.Kind.TEXT) { confirmRevoke(r) }
        r.revoke.contentDescription = "Quitar el permiso: ${r.title}"
        actions.addView(r.revoke)
        box.addView(actions)
    }

    /** Antes de llevar a Android, se dice qué deja de funcionar y dónde. */
    private fun confirmRevoke(r: PermRow) {
        endWizard()
        dialog("¿Quitar «${r.title}»?", revokeEffect(r))
            .setPositiveButton("Continuar") { _, _ -> openRevoke(r) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun revokeEffect(r: PermRow): String = when {
        r.title == AUTOSTART -> "MUY IMPORTANTE en este teléfono.\n\nMóvil: el sistema puede cerrar SyncroUmbral y no volver a abrirla.\n" +
            "PC: se pierde la conexión y el PC puede bloquearse."
        r.disclosure == Disclosures.BATTERY -> "MUY IMPORTANTE.\n\nMóvil: Android puede cortar la conexión con la pantalla apagada.\n" +
            "PC: puede bloquearse y desbloquearse solo, y dejar de recibir todo."
        r.disclosure == Disclosures.NOTIFICATIONS -> "IMPORTANTE.\n\nPC: dejan de llegar las notificaciones del móvil, no se pueden " +
            "responder y no se avisa de las llamadas.\nMóvil: sigue funcionando igual."
        r.disclosure == Disclosures.FILES -> "IMPORTANTE.\n\nPC: no podrá ver, copiar ni enviar archivos del móvil.\n" +
            "Móvil: tus archivos no se tocan."
        r.disclosure == Disclosures.APP_NOTICES -> "Móvil: dejas de ver el aviso de que SyncroUmbral está conectado y los avisos de la app.\n" +
            "PC: sigue funcionando."
        r.disclosure == Disclosures.ANSWER_CALLS -> "Opcional.\n\nPC: no podrá contestar ni colgar llamadas normales.\n" +
            "Móvil: las llamadas siguen igual."
        r.disclosure == Disclosures.CONTACTS -> "Opcional.\n\nPC: no verá tus contactos ni los nombres en los SMS.\n" +
            "Móvil: tus contactos no se tocan."
        r.disclosure == Disclosures.CALLS -> "Opcional.\n\nPC: no podrá marcar ni ver el historial de llamadas.\n" +
            "Móvil: sigue funcionando igual."
        r.disclosure == Disclosures.SMS -> "Opcional.\n\nPC: no podrá leer ni enviar SMS.\nMóvil: tus mensajes no se tocan."
        r.disclosure == Disclosures.OVERLAY -> "Opcional.\n\nPC: no podrá contestar llamadas de WhatsApp y similares.\n" +
            "Móvil: sigue funcionando igual."
        else -> "Dejará de funcionar lo que usa este permiso."
    }

    private fun openRevoke(r: PermRow) {
        when {
            r.title == AUTOSTART -> openAutostart()
            r.disclosure == Disclosures.FILES && Build.VERSION.SDK_INT >= 30 -> askFileAccess()
            r.disclosure == Disclosures.NOTIFICATIONS -> askNotifAccess()
            r.disclosure == Disclosures.OVERLAY -> askOverlay()
            else -> {
                toast(if (r.disclosure == Disclosures.BATTERY) "Entra en «Uso de batería de la app» para cambiarlo."
                    else "Entra en «Permisos» para quitarlo.")
                openAppSettings()
            }
        }
    }

    // ----------------------------------------------------------------- Ajustes

    private fun toggle(labels: List<String>, checked: Int, onPick: (Int) -> Unit): Pair<MaterialButtonToggleGroup, List<Int>> {
        val group = MaterialButtonToggleGroup(this).apply { isSingleSelection = true; isSelectionRequired = true }
        val ids = labels.map { label ->
            val b = ui.button(label, Ui.Kind.OUTLINED) {}
            b.setOnClickListener(null)
            b.id = View.generateViewId()
            b.setPadding(ui.dp(4), b.paddingTop, ui.dp(4), b.paddingBottom)
            group.addView(b, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            b.id
        }
        group.check(ids[checked])
        group.addOnButtonCheckedListener { _, id, isChecked -> if (isChecked) onPick(ids.indexOf(id)) }
        return group to ids
    }

    private fun switch(label: String, checked: Boolean, set: (Boolean) -> Unit) = MaterialSwitch(this).apply {
        text = label
        setTextAppearance(M.style.TextAppearance_Material3_TitleMedium)
        setTextColor(ui.onSurface)
        minHeight = ui.dp(48)
        isChecked = checked
        setOnCheckedChangeListener { _, on -> set(on) }
    }

    private fun buildSettings(): LinearLayout {
        val c = ui.column()

        c.addView(ui.section("Conexión"))
        // Modo de uso (se sincroniza con el PC)
        val mode = ui.card(c)
        mode.addView(ui.title("Modo de uso"))
        val (group, ids) = toggle(listOf("Básico", "Avanzado"), if (store.advanced) 1 else 0) { chooseMode(it == 1) }
        modeToggle = group
        modeBasicId = ids[0]
        modeAdvancedId = ids[1]
        mode.addView(group, ui.lp(top = 8, bottom = 8))
        modeText = ui.body("")
        mode.addView(modeText)

        // Conexión estable
        val keep = ui.card(c)
        keepAliveSwitch = switch("Mantener la conexión con la pantalla apagada", store.keepAlive) { on ->
            store.keepAlive = on
            if (!on) KeepAlive.release()
        }
        keep.addView(keepAliveSwitch, ui.lp())
        keep.addView(ui.body("Evita que el PC se bloquee y desbloquee solo cuando el móvil duerme. Gasta algo de batería."), ui.lp(top = 4))

        // Dispositivo vinculado
        val linked = ui.card(c)
        linked.addView(ui.title("PC vinculado"))
        linkedText = ui.body("")
        linked.addView(linkedText, ui.lp(top = 4, bottom = 8))
        otherPcButton = ui.button("Vincular otro PC", Ui.Kind.TONAL, R.drawable.ic_qr) { showOtherPc = !showOtherPc; render() }
        linked.addView(otherPcButton, ui.lp())
        unpairButton = ui.button("Desvincular", Ui.Kind.DANGER) { confirmUnpair() }
        linked.addView(unpairButton, ui.lp(top = 8))
        val other = ui.column()
        addPairingControls(other)
        otherPc = other
        linked.addView(other, ui.lp(top = 12))

        c.addView(ui.section("Privacidad"))
        // Privacidad de las notificaciones: se decide aquí, en el móvil.
        val notif = ui.card(c, onClick = { startActivity(Intent(this, NotifPrivacyActivity::class.java)) })
        notif.addView(ui.listRow(R.drawable.ic_bell, "Notificaciones que van al PC",
            "Elija qué apps se envían y con cuánto detalle. Lo excluido no sale del teléfono."))

        c.addView(ui.section("Apariencia"))
        val look = ui.card(c)
        look.addView(ui.title("Tema"))
        val (themes, _) = toggle(listOf("Sistema", "Claro", "Oscuro"), appearance.mode) {
            appearance.mode = it
            AppCompatDelegate.setDefaultNightMode(appearance.nightMode)
        }
        look.addView(themes, ui.lp(top = 8))
        if (DynamicColors.isDynamicColorAvailable()) {
            look.addView(switch("Colores de tu fondo de pantalla", appearance.wallpaperColors) {
                appearance.wallpaperColors = it
                recreate()
            }, ui.lp(top = 8))
        }

        c.addView(ui.section("Pruebas"))
        val tests = ui.card(c, onClick = { TestNotification.post(this) })
        tests.addView(ui.listRow(R.drawable.ic_play, "Enviar notificación de prueba",
            "Publica una notificación de prueba en este móvil para ver cómo llega al PC.", trailing = 0))
        return c
    }

    private fun confirmUnpair() {
        dialog("¿Desvincular ${store.pcName}?",
            "Este móvil deja de conectarse con ese PC. Para volver a usarlo tendrá que escanear de nuevo su código QR.")
            .setPositiveButton("Desvincular") { _, _ -> unpair(); render() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun chooseMode(advanced: Boolean) {
        if (advanced == store.advanced) return
        // El modo no quita permisos; lo que da control del teléfono es la depuración, que solo se apaga en Android.
        if (!advanced && store.advanced) {
            dialog(
                "Modo básico",
                "Las apps del móvil que estén abiertas en el PC se cerrarán y ya no podrá abrir otras; lo demás sigue funcionando.\n\nSi activaste la depuración USB o " +
                    "inalámbrica para el modo avanzado, apágala: es la que permite controlar el teléfono desde el PC."
            )
                .setPositiveButton("Ver depuración") { _, _ -> openDeveloperOptions() }
                .setNegativeButton("Entendido", null)
                .show()
        }
        store.advanced = advanced
        // Si hay conexión, el PC lo recibe al momento; si no, lo recibe al conectar.
        Link.send(JSONObject().put("t", "mode").put("advanced", advanced))
        render()
    }

    // -------------------------------------------------------------------- Info

    /** Tarjeta que se abre y se cierra, para que la información no sea una pared de texto. */
    private fun topic(parent: ViewGroup, icon: Int, title: String, open: Boolean = false, fill: (LinearLayout) -> Unit) {
        val card = ui.card(parent)
        val content = ui.column()
        val header = ui.listRow(icon, title, null, trailing = R.drawable.ic_expand)
        val arrow = header.getChildAt(header.childCount - 1)
        fun set(visible: Boolean) {
            content.visibility = if (visible) View.VISIBLE else View.GONE
            arrow.rotation = if (visible) 180f else 0f
            ViewCompat.setStateDescription(header, if (visible) "Abierto" else "Cerrado")
        }
        header.isClickable = true
        header.isFocusable = true
        val ripple = android.util.TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
        header.setBackgroundResource(ripple.resourceId)
        header.setOnClickListener { set(content.visibility != View.VISIBLE) }
        set(open)
        card.addView(header)
        fill(content)
        card.addView(content, ui.lp(top = 8))
    }

    private fun buildInfo(): LinearLayout {
        val c = ui.column()
        topic(c, R.drawable.ic_info, "Qué es SyncroUmbral", open = true) {
            it.addView(ui.body(
                "Este móvil es la llave de SyncroUmbral en el PC: mientras esté en su red, la aplicación se mantiene abierta; si se " +
                    "aleja, se bloquea (y, si lo activa en el PC, también Windows, que se abre con su clave). Además muestra en el PC " +
                    "sus notificaciones (con respuesta), contesta llamadas, comparte archivos y portapapeles y deja ver los archivos del móvil."
            ))
        }

        topic(c, R.drawable.ic_shield, "Privacidad", open = true) {
            it.addView(ui.body("Todo va cifrado por su red local, solo a su PC. Sin servidores, cuentas ni telemetría."), ui.lp(bottom = 12))
            it.addView(ui.button("Política de privacidad", Ui.Kind.TONAL) { openPrivacy() }, ui.lp(bottom = 8))
            it.addView(ui.button("Qué datos usa la app", Ui.Kind.OUTLINED) {
                dialog("Qué datos usa SyncroUmbral", Disclosures.GENERAL).setPositiveButton("Entendido", null).show()
            }, ui.lp())
        }

        topic(c, R.drawable.ic_desktop, "Instalar el programa del PC") {
            it.addView(ui.body(
                "Necesita la parte de Windows (10 u 11, 64 bits). Descargue el instalador desde la página del proyecto:\n$SITE\n\n" +
                    "1. Instálelo en el PC y ábralo (se queda en la bandeja y arranca con Windows).\n" +
                    "2. Cree la clave de respaldo.\n" +
                    "3. En «Móviles y ajustes» pulse «Generar código».\n" +
                    "4. Aquí, en Inicio, pulse «Escanear QR del PC» y confirme que la huella coincide."
            ), ui.lp(bottom = 12))
            it.addView(ui.button("Copiar enlace de la página", Ui.Kind.TONAL) {
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("SyncroUmbral", SITE))
                toast("Enlace copiado")
            }, ui.lp())
        }

        topic(c, R.drawable.ic_check, "Modo básico: lo mínimo") {
            it.addView(ui.body(
                "1. Esta app en el móvil (Android 8 o superior) y SyncroUmbral en el PC (Windows 10 u 11).\n" +
                    "2. Los dos en la misma red WiFi (las redes de invitados suelen impedirlo).\n" +
                    "3. Vincular con el código QR del PC.\n\n" +
                    "No hace falta activar la depuración ni instalar nada más.\n\n" +
                    "Adicional, según lo que quiera usar (pestaña Permisos, «Configurar paso a paso»): archivos, notificaciones, llamadas, " +
                    "contactos, SMS, mostrar sobre otras apps, uso en segundo plano y, en Xiaomi, «Inicio automático»."
            ))
        }

        topic(c, R.drawable.ic_tune, "Modo avanzado: además") {
            it.addView(ui.body(
                "Sirve para abrir las apps del móvil en ventanas del PC y detenerlas, borrar sus datos, desinstalarlas o extraer su APK.\n\n" +
                    "En el PC: en «Móviles y ajustes», tarjeta «Modo completo», pulse «Instalar adb» e «Instalar scrcpy».\n\n" +
                    "En el móvil: active las Opciones de desarrollador (Ajustes, Acerca del teléfono, toque 7 veces «Número de compilación»; " +
                    "en Xiaomi, «Versión de HyperOS»).\n\n" +
                    "Con cable: active «Depuración USB» (en Xiaomi también «Instalar vía USB»), conecte el cable y acepte el aviso.\n\n" +
                    "Sin cable: active «Depuración inalámbrica», toque «Vincular dispositivo con código», deje esa pantalla abierta y en el PC " +
                    "pulse «Buscar el móvil», escriba el código y pulse «Emparejar».\n\n" +
                    "Ojo: la depuración da al PC emparejado control total del móvil y algunas apps de bancos no abren con ella. " +
                    "Actívela solo cuando la necesite."
            ), ui.lp(bottom = 12))
            it.addView(ui.button("Abrir Opciones de desarrollador", Ui.Kind.OUTLINED) { openDeveloperOptions() }, ui.lp())
        }

        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "?" }
        c.addView(ui.body("SyncroUmbral $version · SyncroApp").apply { gravity = Gravity.CENTER })
        return c
    }

    // ---------------------------------------------------------- Acciones rápidas

    private fun pickFiles() {
        if (Link.ws == null) { toast("Sin conexión con el PC"); return }
        val i = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
        }
        startActivityForResult(Intent.createChooser(i, "Elige qué enviar al PC"), REQ_PICK)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        IntentIntegrator.parseActivityResult(requestCode, resultCode, data)?.let { scanned ->
            scanned.contents?.let { pair(it) } // sin contenido: se cerró el lector sin leer nada
            return
        }
        if (requestCode != REQ_PICK || resultCode != RESULT_OK || data == null) return
        val uris = ArrayList<Uri>()
        data.data?.let { uris += it }
        data.clipData?.let { cd -> for (n in 0 until cd.itemCount) uris += cd.getItemAt(n).uri }
        if (uris.isEmpty()) return
        // Se reutiliza el flujo de "Compartir" (confirmación incluida), que mantiene el permiso de lectura mientras envía.
        val send = Intent(this, ShareActivity::class.java).apply {
            action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
            type = "*/*"
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0]) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newRawUri("", uris[0]).also { cd -> for (u in uris.drop(1)) cd.addItem(ClipData.Item(u)) }
        }
        startActivity(send)
    }

    private fun sendClipboard() {
        if (Link.ws == null) { toast("Sin conexión con el PC"); return }
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
        if (t.isNullOrBlank()) { toast("El portapapeles está vacío"); return }
        startActivity(Intent(this, ShareActivity::class.java).apply {
            action = Intent.ACTION_SEND
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, t)
        })
    }

    private fun lockPc() {
        if (Link.ws == null) { toast("Sin conexión con el PC"); return }
        MaterialAlertDialogBuilder(this)
            .setTitle("Bloquear SyncroUmbral")
            .setMessage("La aplicación SyncroUmbral del PC se bloquea y solo abre con la clave de respaldo. No bloquea Windows.")
            .setPositiveButton("Bloquear") { _, _ ->
                toast(if (Link.send(JSONObject().put("t", "lock_pc"))) "Bloqueo enviado al PC" else "Sin conexión con el PC")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun unlockPc() {
        toast(if (Link.send(JSONObject().put("t", "unlock_pc"))) "Desbloqueo enviado al PC" else "Sin conexión con el PC")
    }

    // Al girar el móvil se conserva la sección abierta.
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("page", page)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Permite publicar la notificación de prueba desde adb: `am start -a app.syncroapp.umbral.TEST_NOTIF`. */
    private fun handleIntent(intent: Intent?) {
        // Solo en compilaciones de depuración: en la versión final otra app no puede disparar esto.
        val debuggable = applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable && intent?.action == "app.syncroapp.umbral.TEST_NOTIF") TestNotification.post(this)
        if (debuggable && intent?.action == "app.syncroapp.umbral.TEST_CALL") TestNotification.postCall(this)
        // La pantalla que abriría "Contestar" de una llamada de prueba: deja constancia en el registro y cierra la notificación.
        if (debuggable && intent?.action == "app.syncroapp.umbral.TEST_CALL_ANSWERED") {
            android.util.Log.i("UmbralCall", "CONTESTADA: la pantalla se abrio desde segundo plano")
            getSystemService(android.app.NotificationManager::class.java).cancel(4002)
        }
        // `am start -a app.syncroapp.umbral.TEST_PAIR --es payload '<json>'`: muestra el mismo diálogo de confirmación que el QR.
        if (debuggable && intent?.action == "app.syncroapp.umbral.TEST_PAIR") intent.getStringExtra("payload")?.let { pair(it) }
        // Una intención de prueba se atiende una sola vez: al recrearse la pantalla no debe repetirse (el código de vinculación es de un solo uso).
        if (debuggable && intent?.action?.startsWith("app.syncroapp.umbral.TEST_") == true) setIntent(Intent())
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresh)
        // Un momento para que Android actualice el estado del permiso recién cambiado.
        if (waiting != null) handler.postDelayed({ if (!isFinishing) checkWaiting() }, 500)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    private fun render() {
        val connected = Link.ws != null
        connView.text = when {
            !store.hasPc -> "Sin vincular"
            connected -> "Conectado a ${store.pcName}"
            else -> "Buscando a ${store.pcName}…"
        }
        connView.setTextColor(if (store.hasPc && connected) ui.res(R.color.su_ok) else ui.onSurface)
        // Conectado ya lo dice el título; el subtítulo solo aporta cuando algo falta o está en curso.
        connSub.text = when {
            !store.hasPc -> "Escanea el QR del PC para empezar."
            connected -> "SyncroUmbral en el PC se mantiene abierta mientras el móvil esté en la red."
            else -> "${Status.text}${if (store.paired) "" else "  ·  pendiente de confirmar"}"
        }
        val searching = store.hasPc && !connected
        val linkedNow = store.hasPc && connected
        ui.tint(
            statusBadge,
            if (!store.hasPc) R.drawable.ic_qr else if (connected) R.drawable.ic_check else R.drawable.ic_desktop,
            if (linkedNow) ui.res(R.color.su_ok_container)
            else ui.color(if (searching) M.attr.colorSecondaryContainer else M.attr.colorSurfaceContainerHighest),
            if (linkedNow) ui.res(R.color.su_ok)
            else ui.color(if (searching) M.attr.colorOnSecondaryContainer else M.attr.colorOnSurfaceVariant),
        )
        pairCard.visibility = if (store.hasPc) View.GONE else View.VISIBLE
        quickCard.visibility = if (linkedNow) View.VISIBLE else View.GONE
        unpairButton.visibility = if (store.hasPc) View.VISIBLE else View.GONE
        otherPcButton.visibility = if (store.hasPc) View.VISIBLE else View.GONE
        otherPc.visibility = if (!store.hasPc || showOtherPc) View.VISIBLE else View.GONE
        linkedText.text = if (store.hasPc) "${store.pcName}  ·  huella ${store.fingerprint.take(12).chunked(4).joinToString("-")}" else "Ninguno."

        var done = 0
        for (r in rows) {
            val ok = r.granted()
            if (ok) done++
            r.status.text = if (ok) "Permitido" else "Falta"
            r.status.setTextColor(if (ok) ui.res(R.color.su_ok) else ui.danger)
            r.button.visibility = if (ok) View.GONE else View.VISIBLE
            r.revoke.visibility = if (ok) View.VISIBLE else View.GONE
        }
        val missing = rows.size - done
        permSummary.text = if (missing == 0) "Todos los permisos concedidos. Puedes quitar cualquiera con «Quitar»." else "$done de ${rows.size} concedidos. Pulsa \"Permitir\" en los que faltan."
        permSummary.setTextColor(if (missing == 0) ui.res(R.color.su_ok) else ui.muted)
        permProgress.progress = done
        wizardButton.visibility = if (missing == 0) View.GONE else View.VISIBLE
        if (missing == 0) nav.removeBadge(R.id.nav_permissions)
        else nav.getOrCreateBadge(R.id.nav_permissions).number = missing
        permAlert.visibility = if (missing == 0) View.GONE else View.VISIBLE
        permAlertText.text = if (missing == 1) "Falta 1 permiso." else "Faltan $missing permisos."

        if (keepAliveSwitch.isChecked != store.keepAlive) keepAliveSwitch.isChecked = store.keepAlive
        val wanted = if (store.advanced) modeAdvancedId else modeBasicId
        if (modeToggle.checkedButtonId != wanted) modeToggle.check(wanted)
        modeText.text = if (store.advanced)
            "Avanzado: además abre apps del móvil en el PC y permite detenerlas (necesita depuración USB o inalámbrica)."
        else "Básico: todo funciona sin depuración. Las acciones con adb en el PC están apagadas."

        // Se avisa solo si lleva unos segundos caído (al abrir la app tarda un instante en conectarse).
        val down = NotifService.instance == null && NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        if (!down) listenerDownSince = 0L
        else {
            val now = System.currentTimeMillis()
            if (listenerDownSince == 0L) listenerDownSince = now
            // Mientras siga caído se insiste cada 5 s (con o sin PC): a la tercera se fuerza el reenlace del componente.
            if (now - lastRebind > 5000) {
                lastRebind = now
                NotifService.ensureBound(this)
            }
        }
        notifAlert.visibility = if (down && System.currentTimeMillis() - listenerDownSince > 4000) View.VISIBLE else View.GONE

        val battery = batteryWarning()
        batteryAlert.visibility = if (battery.isEmpty()) View.GONE else View.VISIBLE
        batteryText.text = battery
        val a11y = accessibilityPackages()
        val show = a11y.isNotEmpty() && a11y.joinToString(",") != store.dismissedA11y
        a11yAlert.visibility = if (show) View.VISIBLE else View.GONE
        a11yText.text = "Accesibilidad activa (${a11y.joinToString(", ")}): puede pulsar botones por ti, incluidas las confirmaciones de SyncroUmbral."
    }

    /** El ahorro de batería es la causa típica de que la conexión se corte con la pantalla apagada. */
    private fun batteryWarning(): String {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isPowerSaveMode) return ""
        return "El ahorro de batería está activo: Android puede cortar la conexión con el PC al apagarse la pantalla."
    }

    /**
     * Los servicios de accesibilidad pueden leer la pantalla y pulsar botones por el usuario, incluidos los de
     * confirmación de SyncroUmbral. No se bloquea nada (muchos son legítimos); se avisa una vez y se puede descartar.
     */
    private fun accessibilityPackages(): List<String> {
        val raw = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return raw.split(':').mapNotNull { it.substringBefore('/').takeIf { p -> p.isNotBlank() } }.distinct()
    }

    private fun scan() {
        // La cámara se lee dentro de la app; la pantalla del lector pide el permiso la primera vez.
        IntentIntegrator(this)
            .setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            .setPrompt("Apunta al código QR de SyncroUmbral en tu PC")
            .setBeepEnabled(false)
            .setOrientationLocked(false)
            .initiateScan()
    }

    /**
     * Valida lo leído del QR y pide confirmación mostrando a qué PC se va a vincular: un QR ajeno (un cartel, una imagen
     * recibida) no debe poder vincular el móvil sin que el usuario lo vea. La huella corta se compara con la del PC.
     */
    private fun pair(payload: String) = withConsent { confirmPair(payload) }

    private fun confirmPair(payload: String) {
        val p = try {
            Store.parsePairing(payload)
        } catch (e: Exception) {
            toast("Código inválido")
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("Vincular con este PC")
            .setMessage(
                "Nombre: ${p.name}\nDirección: ${p.hosts.joinToString(", ")}\nHuella: ${p.shortFp}\n\n" +
                    "Confirma que la huella es la misma que muestra SyncroUmbral en tu PC. Quien se vincula puede ver tus " +
                    "archivos y notificaciones. Si no fuiste tú quien mostró este código, cancela."
            )
            .setPositiveButton("Vincular") { _, _ ->
                store.savePairing(p)
                LinkService.stop(this)
                LinkService.start(this)
                toast("Vinculando con ${store.pcName}…")
                showOtherPc = false
                goTo(0)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun unpair() {
        LinkService.stop(this)
        store.clear()
        KeyManager.reset()
        KeyManager.ensureKey()
        Status.set("Sin vincular")
        toast("Desvinculado")
    }

    /** Permiso para contestar y colgar llamadas normales (línea del operador) desde el PC. */
    private fun askAnswerCalls() {
        requestPermissions(arrayOf(Manifest.permission.ANSWER_PHONE_CALLS), 3)
    }

    /** Sin este permiso Android no deja contestar una llamada de WhatsApp (u otra app) cuando SyncroUmbral está en segundo plano. */
    private fun askOverlay() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    private fun askNotifAccess() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    private fun askFileAccess() {
        if (Build.VERSION.SDK_INT >= 30) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
            )
        } else {
            requestPermissions(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 2
            )
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
}
