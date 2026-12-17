package app.syncroapp.umbral

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.color.MaterialColors
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.R as M

/**
 * Piezas comunes de la interfaz (Material 3). Los colores salen siempre del tema, así que claro, oscuro y colores del
 * fondo de pantalla funcionan sin tocar las pantallas. Los tamaños de letra son `sp` y siguen el ajuste del teléfono.
 */
class Ui(val ctx: Context) {
    fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    fun color(attr: Int) = MaterialColors.getColor(ctx, attr, "tema")
    fun res(id: Int) = ctx.getColor(id)

    val primary get() = color(androidx.appcompat.R.attr.colorPrimary)
    val onSurface get() = color(M.attr.colorOnSurface)
    val muted get() = color(M.attr.colorOnSurfaceVariant)
    val danger get() = color(androidx.appcompat.R.attr.colorError)

    fun lp(top: Int = 0, bottom: Int = 0, width: Int = MATCH_PARENT, height: Int = WRAP_CONTENT) =
        LinearLayout.LayoutParams(width, height).apply { topMargin = dp(top); bottomMargin = dp(bottom) }

    fun weight(end: Int = 0) = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(end) }

    fun column() = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    fun row() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    fun text(s: CharSequence, style: Int = M.style.TextAppearance_Material3_BodyMedium, color: Int = onSurface) =
        TextView(ctx).apply {
            setTextAppearance(style)
            text = s
            setTextColor(color)
        }

    fun title(s: String) = text(s, M.style.TextAppearance_Material3_TitleMedium).also { ViewCompat.setAccessibilityHeading(it, true) }

    fun body(s: CharSequence) = text(s, M.style.TextAppearance_Material3_BodyMedium, muted)

    /** Encabezado de un grupo de opciones. */
    fun section(s: String) = text(s, M.style.TextAppearance_Material3_TitleSmall, primary).apply {
        setPadding(dp(8), dp(12), dp(8), dp(8))
        ViewCompat.setAccessibilityHeading(this, true)
    }

    fun icon(res: Int, tint: Int, size: Int = 24) = ImageView(ctx).apply {
        setImageResource(res)
        imageTintList = ColorStateList.valueOf(tint)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    fun circle(color: Int) = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }

    /** Icono dentro de un círculo de color: encabeza filas y el estado de la conexión. */
    fun badgeIcon(res: Int, container: Int, tint: Int, size: Int = 40) = FrameLayout(ctx).apply {
        background = circle(container)
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        addView(icon(res, tint), FrameLayout.LayoutParams(dp(size * 11 / 20), dp(size * 11 / 20), Gravity.CENTER))
    }

    fun tint(badge: FrameLayout, res: Int, container: Int, tint: Int) {
        badge.background = circle(container)
        (badge.getChildAt(0) as ImageView).apply { setImageResource(res); imageTintList = ColorStateList.valueOf(tint) }
    }

    /** Tarjeta rellena; devuelve la columna donde se añade el contenido. */
    fun card(parent: ViewGroup, padding: Int = 16, onClick: (() -> Unit)? = null): LinearLayout {
        val card = MaterialCardView(ctx, null, M.attr.materialCardViewFilledStyle).apply {
            radius = dp(20).toFloat()
            setCardBackgroundColor(color(M.attr.colorSurfaceContainerLow))
            if (onClick != null) {
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
        }
        val inner = column().apply { setPadding(dp(padding), dp(padding), dp(padding), dp(padding)) }
        card.addView(inner)
        parent.addView(card, lp(bottom = 12))
        return inner
    }

    enum class Kind { FILLED, TONAL, OUTLINED, TEXT, DANGER }

    fun button(label: String, kind: Kind = Kind.FILLED, iconRes: Int = 0, onClick: () -> Unit): MaterialButton {
        val style = when (kind) {
            Kind.FILLED -> M.attr.materialButtonStyle
            Kind.TONAL -> M.attr.materialButtonTonalStyle
            Kind.OUTLINED, Kind.DANGER -> M.attr.materialButtonOutlinedStyle
            Kind.TEXT -> androidx.appcompat.R.attr.borderlessButtonStyle
        }
        return MaterialButton(ctx, null, style).apply {
            text = label
            isAllCaps = false
            minHeight = dp(48)
            minimumHeight = dp(48)
            if (iconRes != 0) {
                setIconResource(iconRes)
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
            }
            if (kind == Kind.DANGER) {
                setTextColor(danger)
                iconTint = ColorStateList.valueOf(danger)
            }
            setOnClickListener { onClick() }
        }
    }

    /** Fila que se toca entera: icono, título, explicación y, a la derecha, flecha. */
    fun listRow(iconRes: Int, title: String, subtitle: String?, trailing: Int = R.drawable.ic_chevron): LinearLayout = row().apply {
        minimumHeight = dp(56)
        addView(badgeIcon(iconRes, color(M.attr.colorSecondaryContainer), color(M.attr.colorOnSecondaryContainer)))
        val texts = column().apply { setPadding(dp(16), 0, dp(8), 0) }
        texts.addView(text(title, M.style.TextAppearance_Material3_TitleMedium))
        if (subtitle != null) texts.addView(body(subtitle))
        addView(texts, weight())
        if (trailing != 0) addView(icon(trailing, muted))
    }

    fun field(hint: String, iconRes: Int = 0, lines: Int = 1): Pair<TextInputLayout, TextInputEditText> {
        val box = TextInputLayout(ctx, null, M.attr.textInputOutlinedStyle)
        if (iconRes != 0) box.setStartIconDrawable(iconRes)
        val input = TextInputEditText(box.context)
        // En el campo de varias líneas la pista va dentro, para que con letra grande no se corte.
        if (lines > 1) {
            box.isHintEnabled = false
            input.hint = hint
            input.minLines = lines
            input.setPadding(dp(16), dp(12), dp(16), dp(12))
        } else {
            box.hint = hint
            input.isSingleLine = true
        }
        box.addView(input)
        return box to input
    }

    /** Pantalla desplazable con el contenido centrado y un ancho máximo, para que en tableta no se estire. */
    fun page(content: LinearLayout) = ScrollView(ctx).apply {
        isVerticalScrollBarEnabled = false
        clipToPadding = false
        content.setPadding(dp(16), dp(8), dp(16), dp(24))
        addView(MaxWidth(ctx, dp(640), content))
    }

    private class MaxWidth(context: Context, private val max: Int, child: View) : FrameLayout(context) {
        init {
            addView(child, LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL))
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = MeasureSpec.getSize(widthMeasureSpec)
            getChildAt(0).layoutParams.width = if (width > max) max else MATCH_PARENT
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
        }
    }
}
