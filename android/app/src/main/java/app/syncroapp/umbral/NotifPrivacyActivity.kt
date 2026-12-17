package app.syncroapp.umbral

import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import app.syncroapp.umbral.NotifPolicy.Level
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.R as M

/** «Qué notificaciones van al PC»: interruptor general, protección de códigos y elección por app. */
class NotifPrivacyActivity : AppCompatActivity() {
    private class App(val pkg: String, val label: String, val icon: Drawable?)

    private lateinit var ui: Ui
    private lateinit var prefs: NotifPrefs
    private lateinit var list: LinearLayout
    private lateinit var choices: View
    private lateinit var defaultValue: TextView
    private var filter = ""
    private var apps: List<App> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        Appearance.beforeCreate(this)
        super.onCreate(savedInstanceState)
        ui = Ui(this)
        prefs = NotifPrefs(this)
        val rules = prefs.rules()

        val c = ui.column()
        c.addView(ui.body("Lo que excluya aquí no sale del teléfono. El PC no puede cambiar esta elección."), ui.lp(bottom = 12))
        val general = ui.card(c)
        general.addView(switch("Enviar notificaciones al PC (incluye el aviso de llamadas)", rules.enabled) { v ->
            change { prefs.setEnabled(v) }
        }, ui.lp())
        general.addView(switch("Ocultar el contenido de códigos de verificación (el PC no podrá copiarlos)", rules.protectSensitive) { v ->
            change { prefs.setProtect(v) }
        }, ui.lp(top = 8))
        general.addView(ui.body(
            "La detección no es infalible. Para una app delicada (banco, autenticador), elija «Solo el nombre» o «No enviar». " +
                "No afecta a los SMS que abra en Mensajes si dio ese permiso."
        ), ui.lp(top = 8))

        // Con el envío apagado, la elección por app no aplica: se oculta entera.
        val perApp = ui.column()
        choices = perApp
        val defaults = ui.card(perApp, onClick = {
            choose("Apps sin elección propia", prefs.rules().defaultLevel, false) { l -> change { prefs.setDefault(l ?: Level.FULL) } }
        })
        val defaultsRow = ui.listRow(R.drawable.ic_tune, "Apps sin elección propia", " ")
        defaultValue = (defaultsRow.getChildAt(1) as LinearLayout).getChildAt(1) as TextView
        defaults.addView(defaultsRow)
        val (box, search) = ui.field("Buscar app", R.drawable.ic_search)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                filter = s.toString().trim()
                fill()
            }
        })
        perApp.addView(box, ui.lp(bottom = 8))
        list = ui.column()
        perApp.addView(list)
        c.addView(perApp)

        val bar = MaterialToolbar(this).apply {
            title = "Notificaciones que van al PC"
            isTitleCentered = false
            setNavigationIcon(R.drawable.ic_back)
            navigationIcon?.setTint(ui.onSurface)
            navigationContentDescription = "Volver"
            setNavigationOnClickListener { finish() }
        }
        val root = ui.column()
        root.addView(bar)
        root.addView(ui.page(c), LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(root)
        Appearance.systemBars(this)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val b = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or androidx.core.view.WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
        loadApps()
        fill()
    }

    private fun switch(label: String, on: Boolean, set: (Boolean) -> Unit) = MaterialSwitch(this).apply {
        text = label
        setTextAppearance(M.style.TextAppearance_Material3_BodyLarge)
        setTextColor(ui.onSurface)
        minHeight = ui.dp(56)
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
            val icon = try { pm.getApplicationIcon(pkg) } catch (_: Exception) { null }
            App(pkg, label, icon)
        }.sortedBy { it.label.lowercase() }
    }

    private fun fill() {
        val rules = prefs.rules()
        defaultValue.text = name(rules.defaultLevel)
        list.removeAllViews()
        // Primero las que tienen elección propia.
        val shown = apps.filter { it.label.contains(filter, true) }.sortedByDescending { it.pkg in rules.apps }
        for (app in shown) {
            val own = rules.apps[app.pkg]
            val row = ui.row().apply {
                minimumHeight = ui.dp(64)
                setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8))
                isClickable = true
                isFocusable = true
                val ripple = android.util.TypedValue()
                theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
                setBackgroundResource(ripple.resourceId)
                setOnClickListener { choose(app.label, prefs.rules().apps[app.pkg], true) { l -> change { prefs.setApp(app.pkg, l) } } }
            }
            row.addView(ImageView(this).apply {
                setImageDrawable(app.icon)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(ui.dp(40), ui.dp(40)))
            val texts = ui.column().apply { setPadding(ui.dp(16), 0, 0, 0) }
            texts.addView(ui.text(app.label, M.style.TextAppearance_Material3_BodyLarge))
            texts.addView(ui.text(
                if (own == null) "Predeterminado: ${name(rules.defaultLevel)}" else name(own),
                M.style.TextAppearance_Material3_BodyMedium, if (own == null) ui.muted else ui.primary,
            ))
            row.addView(texts, ui.weight())
            list.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        if (shown.isEmpty()) list.addView(ui.body("Ninguna app coincide con la búsqueda.").apply { setPadding(ui.dp(8), ui.dp(16), 0, 0) })
        choices.visibility = if (rules.enabled) View.VISIBLE else View.GONE
    }

    private fun name(l: Level) = when (l) {
        Level.FULL -> "Contenido completo"
        Level.BASIC -> "Solo el nombre de la app"
        Level.NONE -> "No enviar"
    }

    private fun choose(title: String, current: Level?, withDefault: Boolean, set: (Level?) -> Unit) {
        val options: List<Level?> = (if (withDefault) listOf<Level?>(null) else emptyList()) + listOf(Level.FULL, Level.BASIC, Level.NONE)
        val labels = options.map { if (it == null) "Predeterminado" else name(it) }.toTypedArray()
        MaterialAlertDialogBuilder(this).setTitle(title)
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
}
