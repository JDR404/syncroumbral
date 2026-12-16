package app.syncroapp.umbral

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import app.syncroapp.umbral.NotifPolicy.Level

/** «Qué notificaciones van al PC»: interruptor general, protección de códigos y elección por app. */
class NotifPrivacyActivity : Activity() {
    private lateinit var prefs: NotifPrefs
    private lateinit var list: LinearLayout
    private lateinit var defaultRow: TextView
    private var filter = ""
    private var apps: List<Pair<String, String>> = emptyList()

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun text(s: String, sp: Float, color: Int) = TextView(this).apply {
        text = s
        textSize = sp
        setTextColor(color)
    }

    /** Fila que se puede tocar: alta (48 dp como mínimo) y accesible como botón. */
    private fun row(onClick: () -> Unit) = text("", 15f, FG).apply {
        minHeight = dp(56)
        setPadding(0, dp(8), 0, dp(8))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = NotifPrefs(this)
        val rules = prefs.rules()
        val c = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(24)) }
        c.addView(text("Notificaciones que van al PC", 22f, ACCENT))
        c.addView(text(
            "Lo que excluya aquí no sale del teléfono. El PC no puede cambiar esta elección.", 14f, MUTED
        ).apply { setPadding(0, dp(6), 0, dp(12)) })
        c.addView(switch("Enviar notificaciones al PC (incluye el aviso de llamadas)", rules.enabled) { v ->
            change { prefs.setEnabled(v) }
        })
        c.addView(switch("Ocultar el contenido de códigos de verificación (el PC no podrá copiarlos)", rules.protectSensitive) { v ->
            change { prefs.setProtect(v) }
        })
        c.addView(text(
            "La detección no es infalible. Para una app delicada (banco, autenticador), elija «Solo el nombre» o «No enviar». " +
                "No afecta a los SMS que abra en Mensajes si dio ese permiso.", 12f, MUTED
        ))
        defaultRow = row {
            choose("Apps sin elección propia", prefs.rules().defaultLevel, false) { l -> change { prefs.setDefault(l ?: Level.FULL) } }
        }
        c.addView(defaultRow)
        c.addView(EditText(this).apply {
            hint = "Buscar app"
            setSingleLine()
            setTextColor(FG)
            setHintTextColor(MUTED)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    filter = s.toString().trim()
                    fill()
                }
            })
        })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(list)
        val scroll = ScrollView(this).apply { addView(c); setBackgroundColor(BG) }
        setContentView(scroll)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val b = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        loadApps()
        fill()
    }

    private fun switch(label: String, on: Boolean, set: (Boolean) -> Unit) = Switch(this).apply {
        text = label
        textSize = 15f
        setTextColor(FG)
        minHeight = dp(56)
        isChecked = on
        setOnCheckedChangeListener { _, v -> set(v) }
    }

    /** Apps con icono en el lanzador y las que ya publicaron alguna notificación. */
    private fun loadApps() {
        val pm = packageManager
        val launchable = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.packageName }
        apps = (launchable + prefs.seen() + prefs.rules().apps.keys).distinct().map { pkg ->
            val label = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: Exception) { pkg }
            pkg to label
        }.sortedBy { it.second.lowercase() }
    }

    private fun fill() {
        val rules = prefs.rules()
        defaultRow.text = "Apps sin elección propia\n${name(rules.defaultLevel)}"
        list.removeAllViews()
        // Primero las que tienen elección propia.
        val shown = apps.filter { it.second.contains(filter, true) }.sortedByDescending { it.first in rules.apps }
        for ((pkg, label) in shown) {
            val own = rules.apps[pkg]
            val r = row { choose(label, prefs.rules().apps[pkg], true) { l -> change { prefs.setApp(pkg, l) } } }
            r.text = "$label\n${if (own == null) "Predeterminado: ${name(rules.defaultLevel)}" else name(own)}"
            r.setTextColor(if (own == null) MUTED else FG)
            list.addView(r, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        list.visibility = if (rules.enabled) View.VISIBLE else View.GONE
    }

    private fun name(l: Level) = when (l) {
        Level.FULL -> "Contenido completo"
        Level.BASIC -> "Solo el nombre de la app"
        Level.NONE -> "No enviar"
    }

    private fun choose(title: String, current: Level?, withDefault: Boolean, set: (Level?) -> Unit) {
        val options: List<Level?> = (if (withDefault) listOf<Level?>(null) else emptyList()) + listOf(Level.FULL, Level.BASIC, Level.NONE)
        val labels = options.map { if (it == null) "Predeterminado" else name(it) }.toTypedArray()
        AlertDialog.Builder(this).setTitle(title)
            .setSingleChoiceItems(labels, options.indexOf(current)) { d, i -> set(options[i]); d.dismiss() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Aplica el cambio y retira del PC lo que deja de compartirse. */
    private fun change(block: () -> Unit) {
        val svc = NotifService.instance
        if (svc != null) svc.applyChange(block) else block()
        fill()
    }

    private companion object {
        const val BG = 0xFF0E1415.toInt()
        const val FG = 0xFFDEE3E5.toInt()
        const val MUTED = 0xFFA3ADAF.toInt()
        const val ACCENT = 0xFF4FD8EB.toInt()
    }
}
