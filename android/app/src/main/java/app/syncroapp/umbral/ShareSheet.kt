package app.syncroapp.umbral

import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.R as M

/** Hoja inferior de confirmación para «Compartir con SyncroUmbral». */
object ShareSheet {
    fun show(activity: AppCompatActivity, title: String, summary: String, onSend: () -> Unit, onCancel: () -> Unit) {
        val dialog = BottomSheetDialog(activity)
        val ui = Ui(dialog.context)
        // Con el tema de la hoja, el botón principal saldría sin relleno: los botones usan el de la app.
        val buttons = Ui(activity)
        val root = ui.column().apply { setPadding(ui.dp(24), ui.dp(24), ui.dp(24), ui.dp(24)) }

        val head = ui.row()
        head.addView(ui.badgeIcon(R.drawable.ic_upload, ui.color(M.attr.colorPrimaryContainer), ui.color(M.attr.colorOnPrimaryContainer)))
        head.addView(ui.text(title, M.style.TextAppearance_Material3_TitleLarge).apply { setPadding(ui.dp(16), 0, 0, 0) }, ui.weight())
        root.addView(head)

        // La primera línea del resumen es la cabecera («1 archivo(s), 0,4 MB»); el resto, los nombres o el texto.
        val first = summary.substringBefore("\n\n")
        val rest = summary.substringAfter("\n\n", "")
        root.addView(ui.body(first), ui.lp(top = 16, bottom = 8))
        if (rest.isNotEmpty()) {
            val box = ScrollView(dialog.context).apply {
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(ui.color(M.attr.colorSurfaceContainerHighest))
                    cornerRadius = ui.dp(16).toFloat()
                }
                addView(ui.text(rest, M.style.TextAppearance_Material3_BodyLarge).apply { setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12)) })
            }
            // Con un texto largo, la caja se desplaza y los botones siguen a la vista.
            val lines = rest.lines().size + rest.length / 40
            root.addView(box, LinearLayout.LayoutParams(MATCH_PARENT, if (lines > 7) ui.dp(180) else WRAP_CONTENT))
        }
        root.addView(ui.body("Llega a Descargas, carpeta SyncroUmbral, en el PC."), ui.lp(top = 12, bottom = 16))

        var sending = false
        val row = ui.row()
        row.addView(buttons.button("Cancelar", Ui.Kind.OUTLINED) { dialog.cancel() }, ui.weight(end = 12))
        row.addView(buttons.button("Enviar", Ui.Kind.FILLED) { sending = true; dialog.dismiss(); onSend() }, ui.weight())
        root.addView(row)

        dialog.setContentView(ScrollView(dialog.context).apply { addView(root) })
        dialog.setOnCancelListener { if (!sending) onCancel() }
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dialog.behavior.skipCollapsed = true
        dialog.show()
    }
}
