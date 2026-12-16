package app.syncroapp.umbral

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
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
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import com.google.zxing.integration.android.IntentIntegrator
import org.json.JSONObject

/**
 * Aplicación de gestión de SyncroUmbral en el móvil, separada en cuatro secciones:
 * Inicio (estado y acciones rápidas), Permisos, Ajustes (modo, conexión, vinculación, pruebas) e Información.
 */
/** Identificador de la app antes de la 0.9.0. */
private const val OLD_PACKAGE = "app.syncroapp.umbral"

class MainActivity : Activity() {
    private companion object {
        const val BG = 0xFF0E1415.toInt()
        const val SURFACE = 0xFF171D1E.toInt()
        const val SURFACE2 = 0xFF1F2A2C.toInt()
        const val PRIMARY = 0xFF4FD8EB.toInt()
        const val ON_PRIMARY = 0xFF00363D.toInt()
        const val TEXT = 0xFFDEE3E5.toInt()
        const val MUTED = 0xFFA3ADAF.toInt()
        const val OK = 0xFF78DC77.toInt()
        const val OK_BG = 0xFF12301A.toInt()
        const val BAD = 0xFFFFB4AB.toInt()
        const val BAD_BG = 0xFF3A1B18.toInt()
        const val WARN = 0xFFFFD8A8.toInt()
        const val WARN_BG = 0xFF3A2A14.toInt()
        const val SITE = "https://www.syncroapp.dev/syncroumbral/"
        const val REQ_PICK = 10
        const val AUTOSTART = "Inicio automático"
        val PAGES = listOf("Inicio", "Permisos", "Ajustes", "Info")
    }

    private lateinit var store: Store
    private lateinit var connView: TextView
    private lateinit var connSub: TextView
    private lateinit var permAlert: LinearLayout
    private lateinit var permAlertText: TextView
    private lateinit var a11yAlert: LinearLayout
    private lateinit var a11yText: TextView
    private lateinit var batteryAlert: TextView
    private lateinit var pairCard: LinearLayout
    private lateinit var quickCard: LinearLayout
    private lateinit var permSummary: TextView
    private lateinit var linkedText: TextView
    private lateinit var unpairButton: Button
    private lateinit var keepAliveSwitch: Switch
    private lateinit var modeBasic: Button
    private lateinit var modeAdvanced: Button
    private lateinit var modeText: TextView
    private lateinit var wizardButton: Button
    private lateinit var notifAlert: LinearLayout
    private var listenerDownSince = 0L
    private var lastRebind = 0L
    private val rows = ArrayList<PermRow>()
    private val wizard = ArrayDeque<PermRow>()
    private var wizardTotal = 0
    private var waiting: PermRow? = null
    private val pages = ArrayList<View>()
    private val navButtons = ArrayList<TextView>()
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
        lateinit var pill: TextView
        lateinit var button: Button
        lateinit var revoke: Button
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun shape(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun text(s: String, sp: Float, color: Int = TEXT, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = sp
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun lp(top: Int = 0, bottom: Int = 0) =
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(top); bottomMargin = dp(bottom)
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = shape(SURFACE, 24)
        setPadding(dp(18), dp(16), dp(18), dp(16))
        layoutParams = lp(bottom = 12)
    }

    /** Botón redondeado: relleno (acción principal) o con contorno. */
    private fun pill(label: String, filled: Boolean = true, color: Int = PRIMARY, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 14f
        setTextColor(if (filled) ON_PRIMARY else color)
        minHeight = dp(44)
        minimumHeight = dp(44)
        setPadding(dp(20), 0, dp(20), 0)
        background = if (filled) shape(color, 22) else GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = dp(22).toFloat()
            setStroke(dp(1), 0xFF3F4849.toInt())
        }
        stateListAnimator = null
        setOnClickListener { onClick() }
    }

    private fun styleSeg(b: Button, active: Boolean) {
        b.background = shape(if (active) PRIMARY else SURFACE2, 22)
        b.setTextColor(if (active) ON_PRIMARY else TEXT)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        KeyManager.ensureKey()
        buildRows()
        if (savedInstanceState == null) warnOldApp()

        val outer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(BG) }

        // Cabecera: el logo va dentro de un recuadro con margen interno para que respire junto al título.
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(48), dp(20), dp(8))
        }
        header.addView(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.ic_logo)
            contentDescription = "SyncroUmbral"
            background = shape(SURFACE, 14)
            setPadding(dp(7), dp(7), dp(7), dp(7))
        }, LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(14) })
        header.addView(text("SyncroUmbral", 26f, PRIMARY, true))
        outer.addView(header)

        val body = FrameLayout(this)
        pages += scroll(buildHome())
        pages += scroll(buildPermissions())
        pages += scroll(buildSettings())
        pages += scroll(buildInfo())
        for (p in pages) body.addView(p)
        outer.addView(body, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // Barra inferior de secciones
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(SURFACE)
            setPadding(dp(8), dp(6), dp(8), dp(18))
        }
        PAGES.forEachIndexed { i, name ->
            val t = text(name, 14f, MUTED, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(12))
                setOnClickListener { show(i) }
            }
            navButtons += t
            nav.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        }
        outer.addView(nav)
        setContentView(outer)
        // Android 15 dibuja bajo las barras del sistema: los márgenes se calculan con las barras reales (y el recorte de la cámara).
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(outer) { _, insets ->
            val bars = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout()
            )
            header.setPadding(dp(20) + bars.left, bars.top + dp(16), dp(20) + bars.right, dp(8))
            nav.setPadding(dp(8) + bars.left, dp(6), dp(8) + bars.right, bars.bottom + dp(8))
            insets
        }
        outer.requestApplyInsets()
        show(savedInstanceState?.getInt("page") ?: 0)

        if (store.hasPc) LinkService.start(this)
        // Primer arranque (o actualización desde una versión sin este aviso): se explica qué datos se usan antes de pedir nada.
        if (!store.consent && savedInstanceState == null) withConsent { show(1) }
        handleIntent(intent)
    }

    private fun scroll(content: View) = ScrollView(this).apply {
        isVerticalScrollBarEnabled = false
        addView(content)
    }

    private fun column() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(8), dp(18), dp(20))
    }

    private fun show(i: Int) {
        page = i
        pages.forEachIndexed { n, v -> v.visibility = if (n == i) View.VISIBLE else View.GONE }
        navButtons.forEachIndexed { n, t ->
            t.setTextColor(if (n == i) ON_PRIMARY else MUTED)
            t.background = if (n == i) shape(PRIMARY, 20) else null
        }
    }

    // ------------------------------------------------------------------ Inicio

    private fun buildHome(): View {
        val c = column()

        val conn = card()
        connView = text("", 20f, TEXT, true)
        connSub = text("", 14f, MUTED).apply { setPadding(0, dp(2), 0, 0) }
        conn.addView(connView)
        conn.addView(connSub)
        c.addView(conn)

        // Avisos compactos: solo aparecen si hay algo que decir
        permAlert = alertRow("Revisar") { show(1) }.also { permAlertText = it.getChildAt(0) as TextView }
        c.addView(permAlert)
        a11yAlert = alertRow("Entendido") {
            store.dismissedA11y = accessibilityPackages().joinToString(",")
            render()
        }.also { a11yText = it.getChildAt(0) as TextView }
        c.addView(a11yAlert)
        notifAlert = alertRow("Reactivar") {
            NotifService.ensureBound(this)
            toast("Pidiendo a Android que reactive las notificaciones…")
        }.also {
            (it.getChildAt(0) as TextView).text =
                "El lector de notificaciones está detenido: al PC no le llega ninguna. Si no se reactiva, quite y vuelva a dar el acceso a las notificaciones."
        }
        c.addView(notifAlert)
        batteryAlert = text("", 13f, WARN).apply {
            background = shape(WARN_BG, 20)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = lp(bottom = 12)
        }
        c.addView(batteryAlert)

        // Sin PC vinculado: vincular es lo único que importa
        pairCard = card()
        pairCard.addView(text("Vincular con el PC", 17f, TEXT, true))
        pairCard.addView(text("En el PC: Móviles y ajustes, \"Generar código\". ¿No tienes SyncroUmbral en el PC? Mira la sección Info.", 13f, MUTED)
            .apply { setPadding(0, dp(2), 0, dp(10)) })
        addPairingControls(pairCard)
        c.addView(pairCard)

        // Acciones rápidas (solo con el PC conectado)
        quickCard = card()
        quickCard.addView(text("Acciones rápidas", 17f, TEXT, true).apply { setPadding(0, 0, 0, dp(8)) })
        quickCard.addView(pill("Enviar archivo al PC") { pickFiles() }, lp(bottom = 8))
        quickCard.addView(pill("Enviar portapapeles al PC", filled = false) { sendClipboard() }, lp(bottom = 8))
        quickCard.addView(pill("Bloquear SyncroUmbral en el PC", filled = false, color = BAD) { lockPc() }, lp(bottom = 8))
        quickCard.addView(pill("Desbloquear SyncroUmbral en el PC", filled = false) { unlockPc() })
        c.addView(quickCard)
        return c
    }

    /** Fila de aviso: texto + botón corto a la derecha. */
    private fun alertRow(button: String, onClick: () -> Unit) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        background = shape(WARN_BG, 20)
        setPadding(dp(16), dp(8), dp(8), dp(8))
        layoutParams = lp(bottom = 12)
        addView(text("", 13f, WARN), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(Button(context).apply {
            text = button
            isAllCaps = false
            textSize = 13f
            setTextColor(WARN)
            background = null
            minHeight = dp(40); minimumHeight = dp(40)
            setOnClickListener { onClick() }
        })
    }

    private fun addPairingControls(target: LinearLayout) {
        target.addView(pill("Escanear QR del PC") { scan() })
        val manual = EditText(this).apply {
            hint = "…o pega aquí el código de vinculación"
            setHintTextColor(MUTED)
            setTextColor(TEXT)
            textSize = 13f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            background = shape(SURFACE2, 16)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        target.addView(manual, lp(top = 10, bottom = 8))
        target.addView(pill("Vincular con el código", filled = false) { pair(manual.text.toString().trim()) })
    }

    // ---------------------------------------------------------------- Permisos

    private fun buildPermissions(): View {
        val c = column()
        val permCard = card()
        permCard.addView(text("Permisos", 17f, TEXT, true))
        permSummary = text("", 13f, MUTED).apply { setPadding(0, dp(2), 0, dp(6)) }
        permCard.addView(permSummary)
        wizardButton = pill("Configurar paso a paso") { startWizard() }
        permCard.addView(wizardButton, lp(bottom = 4))
        for (r in rows) permCard.addView(buildRow(r))
        c.addView(permCard)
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
        AlertDialog.Builder(this).setTitle(title).setMessage(message).setCancelable(false)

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

    private fun buildRow(r: PermRow): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(SURFACE2, 18)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = lp(top = 8)
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(text(r.title, 15f, TEXT, true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        r.pill = text("", 12f, OK, true).apply { setPadding(dp(12), dp(4), dp(12), dp(4)) }
        top.addView(r.pill)
        box.addView(top)
        box.addView(text(r.desc, 12f, MUTED).apply { setPadding(0, dp(2), 0, 0) })
        r.button = pill("Permitir") { endWizard(); disclose(r, null, null) }
        box.addView(r.button, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(8) })
        // Concedido: Android no deja que una app se quite permisos sola; se lleva a la pantalla donde se quita.
        r.revoke = pill("Quitar", filled = false, color = MUTED) { confirmRevoke(r) }
        r.revoke.contentDescription = "Quitar el permiso: ${r.title}"
        box.addView(r.revoke, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(8) })
        return box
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

    private fun buildSettings(): View {
        val c = column()

        // Modo de uso (se sincroniza con el PC)
        val mode = card()
        mode.addView(text("Modo de uso", 17f, TEXT, true))
        val seg = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, dp(6)) }
        modeBasic = pill("Básico", filled = false) { chooseMode(false) }
        modeAdvanced = pill("Avanzado", filled = false) { chooseMode(true) }
        seg.addView(modeBasic, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) })
        seg.addView(modeAdvanced, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        mode.addView(seg)
        modeText = text("", 12f, MUTED)
        mode.addView(modeText)
        c.addView(mode)

        // Privacidad de las notificaciones: se decide aquí, en el móvil.
        val notif = card()
        notif.addView(text("Notificaciones que van al PC", 17f, TEXT, true))
        notif.addView(text("Elija qué apps se envían y con cuánto detalle. Lo excluido no sale del teléfono.", 12f, MUTED)
            .apply { setPadding(0, dp(2), 0, dp(10)) })
        notif.addView(pill("Elegir apps", filled = false) { startActivity(Intent(this, NotifPrivacyActivity::class.java)) })
        c.addView(notif)

        // Conexión estable
        val keepCard = card()
        keepAliveSwitch = Switch(this).apply {
            text = "Mantener la conexión con la pantalla apagada"
            setTextColor(TEXT)
            textSize = 14f
            isChecked = store.keepAlive
            setOnCheckedChangeListener { _, on ->
                store.keepAlive = on
                if (!on) KeepAlive.release()
            }
        }
        keepCard.addView(keepAliveSwitch)
        keepCard.addView(text("Evita que el PC se bloquee y desbloquee solo cuando el móvil duerme. Gasta algo de batería.", 12f, MUTED)
            .apply { setPadding(0, dp(4), 0, 0) })
        c.addView(keepCard)

        // Dispositivo vinculado
        val linked = card()
        linked.addView(text("PC vinculado", 17f, TEXT, true))
        linkedText = text("", 13f, MUTED).apply { setPadding(0, dp(2), 0, dp(10)) }
        linked.addView(linkedText)
        unpairButton = pill("Desvincular", filled = false, color = BAD) { unpair() }
        linked.addView(unpairButton, lp(bottom = 8))
        linked.addView(text("Vincular otro PC", 14f, TEXT, true).apply { setPadding(0, dp(8), 0, dp(6)) })
        addPairingControls(linked)
        c.addView(linked)

        // Pruebas
        val tests = card()
        tests.addView(text("Pruebas", 17f, TEXT, true))
        tests.addView(text("Publica una notificación de prueba en este móvil para ver cómo llega al PC.", 12f, MUTED)
            .apply { setPadding(0, dp(2), 0, dp(10)) })
        tests.addView(pill("Enviar notificación de prueba", filled = false) { TestNotification.post(this) })
        c.addView(tests)
        return c
    }

    private fun chooseMode(advanced: Boolean) {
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

    private fun buildInfo(): View {
        val c = column()
        val what = card()
        what.addView(text("Qué es SyncroUmbral", 17f, TEXT, true))
        what.addView(text(
            "Este móvil es la llave de SyncroUmbral en el PC: mientras esté en su red, la aplicación se mantiene abierta; si se " +
                "aleja, se bloquea (y, si lo activa en el PC, también Windows, que se abre con su clave). Además muestra en el PC " +
                "sus notificaciones (con respuesta), contesta llamadas, comparte archivos y portapapeles y deja ver los archivos del móvil.",
            13f, MUTED
        ).apply { setPadding(0, dp(4), 0, 0) })
        c.addView(what)

        val privacy = card()
        privacy.addView(text("Privacidad", 17f, TEXT, true))
        privacy.addView(text("Todo va cifrado por su red local, solo a su PC. Sin servidores, cuentas ni telemetría.", 13f, MUTED)
            .apply { setPadding(0, dp(4), 0, dp(10)) })
        privacy.addView(pill("Política de privacidad", filled = false) { openPrivacy() }, lp(bottom = 8))
        privacy.addView(pill("Qué datos usa la app", filled = false) {
            dialog("Qué datos usa SyncroUmbral", Disclosures.GENERAL).setPositiveButton("Entendido", null).show()
        })
        c.addView(privacy)

        val download = card()
        download.addView(text("Instalar el programa del PC", 17f, TEXT, true))
        download.addView(text(
            "Necesita la parte de Windows (10 u 11, 64 bits). Descargue el instalador desde la página del proyecto:\n$SITE\n\n" +
                "1. Instálelo en el PC y ábralo (se queda en la bandeja y arranca con Windows).\n" +
                "2. Cree la clave de respaldo.\n" +
                "3. En «Móviles y ajustes» pulse «Generar código».\n" +
                "4. Aquí, en Inicio, pulse «Escanear QR del PC» y confirme que la huella coincide.",
            13f, MUTED
        ).apply { setPadding(0, dp(4), 0, dp(10)) })
        download.addView(pill("Copiar enlace de la página", filled = false) {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("SyncroUmbral", SITE))
            toast("Enlace copiado")
        })
        c.addView(download)

        val basic = card()
        basic.addView(text("Modo básico: lo mínimo", 17f, TEXT, true))
        basic.addView(text(
            "1. Esta app en el móvil (Android 8 o superior) y SyncroUmbral en el PC (Windows 10 u 11).\n" +
                "2. Los dos en la misma red WiFi (las redes de invitados suelen impedirlo).\n" +
                "3. Vincular con el código QR del PC.\n\n" +
                "No hace falta activar la depuración ni instalar nada más.\n\n" +
                "Adicional, según lo que quiera usar (pestaña Permisos, «Configurar paso a paso»): archivos, notificaciones, llamadas, " +
                "contactos, SMS, mostrar sobre otras apps, uso en segundo plano y, en Xiaomi, «Inicio automático».",
            13f, MUTED
        ).apply { setPadding(0, dp(4), 0, 0) })
        c.addView(basic)

        val full = card()
        full.addView(text("Modo avanzado: además", 17f, TEXT, true))
        full.addView(text(
            "Sirve para abrir las apps del móvil en ventanas del PC y detenerlas, borrar sus datos, desinstalarlas o extraer su APK.\n\n" +
                "En el PC: en «Móviles y ajustes», tarjeta «Modo completo», pulse «Instalar adb» e «Instalar scrcpy».\n\n" +
                "En el móvil: active las Opciones de desarrollador (Ajustes, Acerca del teléfono, toque 7 veces «Número de compilación»; " +
                "en Xiaomi, «Versión de HyperOS»).\n\n" +
                "Con cable: active «Depuración USB» (en Xiaomi también «Instalar vía USB»), conecte el cable y acepte el aviso.\n\n" +
                "Sin cable: active «Depuración inalámbrica», toque «Vincular dispositivo con código», deje esa pantalla abierta y en el PC " +
                "pulse «Buscar el móvil», escriba el código y pulse «Emparejar».\n\n" +
                "Ojo: la depuración da al PC emparejado control total del móvil y algunas apps de bancos no abren con ella. " +
                "Actívela solo cuando la necesite.",
            13f, MUTED
        ).apply { setPadding(0, dp(4), 0, dp(10)) })
        full.addView(pill("Abrir Opciones de desarrollador", filled = false) { openDeveloperOptions() })
        c.addView(full)

        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (_: Exception) { "?" }
        c.addView(text("SyncroUmbral $version · SyncroApp", 12f, MUTED).apply { setPadding(dp(6), dp(4), 0, 0) })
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
        AlertDialog.Builder(this)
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
        connView.setTextColor(if (store.hasPc && connected) OK else TEXT)
        // Conectado ya lo dice el título; el subtítulo solo aporta cuando algo falta o está en curso.
        connSub.text = when {
            !store.hasPc -> "Escanea el QR del PC para empezar."
            connected -> "SyncroUmbral en el PC se mantiene abierta mientras el móvil esté en la red."
            else -> "${Status.text}${if (store.paired) "" else "  ·  pendiente de confirmar"}"
        }
        pairCard.visibility = if (store.hasPc) View.GONE else View.VISIBLE
        quickCard.visibility = if (store.hasPc && connected) View.VISIBLE else View.GONE
        unpairButton.visibility = if (store.hasPc) View.VISIBLE else View.GONE
        linkedText.text = if (store.hasPc) "${store.pcName}  ·  huella ${store.fingerprint.take(12).chunked(4).joinToString("-")}" else "Ninguno."

        var done = 0
        for (r in rows) {
            val ok = r.granted()
            if (ok) done++
            r.pill.text = if (ok) "Permitido" else "Falta"
            r.pill.setTextColor(if (ok) OK else BAD)
            r.pill.background = shape(if (ok) OK_BG else BAD_BG, 14)
            r.button.visibility = if (ok) View.GONE else View.VISIBLE
            r.revoke.visibility = if (ok) View.VISIBLE else View.GONE
        }
        val missing = rows.size - done
        permSummary.text = if (missing == 0) "Todos los permisos concedidos. Puedes quitar cualquiera con «Quitar»." else "$done de ${rows.size} concedidos. Pulsa \"Permitir\" en los que faltan."
        permSummary.setTextColor(if (missing == 0) OK else MUTED)
        wizardButton.visibility = if (missing == 0) View.GONE else View.VISIBLE
        navButtons[1].text = if (missing == 0) "Permisos" else "Permisos ($missing)"
        permAlert.visibility = if (missing == 0) View.GONE else View.VISIBLE
        permAlertText.text = if (missing == 1) "Falta 1 permiso." else "Faltan $missing permisos."

        if (keepAliveSwitch.isChecked != store.keepAlive) keepAliveSwitch.isChecked = store.keepAlive
        styleSeg(modeBasic, !store.advanced)
        styleSeg(modeAdvanced, store.advanced)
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
        batteryAlert.text = battery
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
        AlertDialog.Builder(this)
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
                show(0)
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
