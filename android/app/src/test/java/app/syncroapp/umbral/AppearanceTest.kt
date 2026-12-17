package app.syncroapp.umbral

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowEnvironment
import java.security.Security
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Comportamientos de la interfaz: tema guardado, contraste de colores, confirmación al desvincular. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppearanceTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        if (Security.getProvider("AndroidKeyStore") == null) Security.addProvider(ShotsTest.FakeKeyStore())
        ShadowEnvironment.addExternalDir("sdcard")
    }

    @After
    fun tearDown() = AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

    private fun paired() = app.getSharedPreferences("umbral", Context.MODE_PRIVATE).edit()
        .putBoolean("consent", true).putString("fp", "ab12cd34ef56ab12cd34ef56").putString("hosts", "[\"10.255.255.1\"]")
        .putString("pcName", "PC de prueba").putBoolean("paired", true).commit()

    private fun open(page: Int) = Robolectric.buildActivity(MainActivity::class.java).also {
        it.create(Bundle().apply { putInt("page", page) }).start().resume().visible()
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun find(v: View, text: String): TextView? {
        if (v.visibility != View.VISIBLE) return null
        if (v is TextView && v.text.toString() == text) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }

    private fun click(a: MainActivity, text: String) {
        find(a.window.decorView, text)!!.performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun `por defecto es oscuro y la eleccion se guarda aunque se desvincule`() {
        assertEquals(Appearance.DARK, Appearance(app).mode)
        assertFalse(Appearance(app).wallpaperColors)
        paired()
        val c = open(2)
        click(c.get(), "Claro")
        assertEquals(Appearance.LIGHT, Appearance(app).mode)
        assertEquals(AppCompatDelegate.MODE_NIGHT_NO, AppCompatDelegate.getDefaultNightMode())
        Store(app).clear()
        assertEquals(Appearance.LIGHT, Appearance(app).mode)
    }

    @Test
    fun `desvincular pide confirmacion y cancelar no borra nada`() {
        paired()
        val c = open(2)
        click(c.get(), "Desvincular")
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(Store(app).hasPc)

        click(c.get(), "Desvincular")
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(Store(app).hasPc)
    }

    @Test
    fun `refrescar la pantalla no abre avisos y cambiar a basico si`() {
        paired()
        Store(app).advanced = false
        val c = open(2)
        assertNull(ShadowDialog.getLatestDialog())
        click(c.get(), "Avanzado")
        assertTrue(Store(app).advanced)
        assertNull(ShadowDialog.getLatestDialog())
        click(c.get(), "Básico")
        assertFalse(Store(app).advanced)
        assertTrue((ShadowDialog.getLatestDialog() as AlertDialog).isShowing)
    }

    private fun luminance(color: Int): Double {
        fun channel(v: Int) = (v / 255.0).let { if (it <= 0.04045) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
        return 0.2126 * channel(color shr 16 and 255) + 0.7152 * channel(color shr 8 and 255) + 0.0722 * channel(color and 255)
    }

    private fun contrast(a: Int, b: Int): Double {
        val x = luminance(a)
        val y = luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    @Test
    fun `el texto se lee en claro y en oscuro`() {
        val pairs = listOf(
            R.color.su_on_surface to R.color.su_surface, R.color.su_on_surface to R.color.su_surface_low,
            R.color.su_on_surface_variant to R.color.su_surface_low, R.color.su_primary to R.color.su_surface_low,
            R.color.su_on_primary to R.color.su_primary, R.color.su_on_primary_container to R.color.su_primary_container,
            R.color.su_on_secondary_container to R.color.su_secondary_container, R.color.su_error to R.color.su_surface_low,
            R.color.su_ok to R.color.su_surface_low, R.color.su_ok to R.color.su_ok_container,
            R.color.su_warn to R.color.su_warn_container,
        )
        for (mode in listOf("notnight", "night")) {
            RuntimeEnvironment.setQualifiers("+$mode")
            for ((fg, bg) in pairs) {
                val ratio = contrast(app.getColor(fg), app.getColor(bg))
                val name = app.resources.getResourceEntryName(fg) + " sobre " + app.resources.getResourceEntryName(bg)
                assertTrue("$mode: $name = $ratio", ratio >= 4.5)
            }
        }
    }
}
