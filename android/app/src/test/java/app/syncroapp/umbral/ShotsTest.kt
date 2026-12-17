package app.syncroapp.umbral

import androidx.appcompat.app.AppCompatActivity
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.View.MeasureSpec
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import okhttp3.Request
import okhttp3.WebSocket
import okio.ByteString
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowEnvironment
import java.io.File
import java.security.Key
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.Security
import java.security.cert.Certificate
import java.util.Collections
import java.util.Date

/**
 * Dibuja las pantallas en memoria con datos inventados, sin emulador ni teléfono. Solo corre si existe la variable
 * SHOTS_DIR: `SHOTS_DIR=... ./gradlew testDebugUnitTest --tests '*ShotsTest'`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShotsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val out = System.getenv("SHOTS_DIR")

    @Before
    fun setUp() {
        assumeTrue(out != null)
        File(out!!).mkdirs()
        if (Security.getProvider("AndroidKeyStore") == null) Security.addProvider(FakeKeyStore())
        ShadowEnvironment.addExternalDir("sdcard")
    }

    @After
    fun tearDown() {
        Link.ws = null
        Status.set("Sin vincular")
    }

    private fun prefs(paired: Boolean, consent: Boolean = true) {
        val e = app.getSharedPreferences("umbral", Context.MODE_PRIVATE).edit().clear().putBoolean("consent", consent)
        if (paired) e.putString("fp", "ab12cd34ef56ab12cd34ef56").putString("hosts", "[\"10.255.255.1\"]")
            .putString("pcName", "PC de prueba").putBoolean("paired", true)
        e.commit()
    }

    private fun main(page: Int): AppCompatActivity {
        val c = Robolectric.buildActivity(MainActivity::class.java)
        c.create(Bundle().apply { putInt("page", page) }).start().resume().visible()
        shadowOf(Looper.getMainLooper()).idle()
        return c.get()
    }

    private fun draw(v: View, name: String, width: Int, height: Int, exact: Boolean = true) {
        repeat(2) {
            v.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, if (exact) MeasureSpec.EXACTLY else MeasureSpec.AT_MOST),
            )
            v.layout(0, 0, v.measuredWidth, v.measuredHeight)
            shadowOf(Looper.getMainLooper()).idle()
        }
        val bmp = Bitmap.createBitmap(v.measuredWidth, v.measuredHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF000000.toInt())
        v.draw(canvas)
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** [tall]: la pantalla entera sin desplazar. */
    private fun page(page: Int, name: String, tall: Boolean = false) {
        val a = main(page)
        val m = a.resources.displayMetrics
        draw(a.window.decorView, name, m.widthPixels, if (tall) (2200 * m.density).toInt() else m.heightPixels)
        a.finish()
    }

    private fun dialog(name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val d = ShadowDialog.getLatestDialog() ?: return
        val m = app.resources.displayMetrics
        draw(d.window!!.decorView, name, m.widthPixels - (24 * m.density).toInt(), m.heightPixels, exact = false)
        d.dismiss()
    }

    private fun find(v: View, text: String): View? {
        if (v.visibility != View.VISIBLE) return null
        if (v is TextView && v.text.toString() == text) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }

    private fun all(prefix: String) {
        val names = listOf("inicio", "permisos", "ajustes", "info")
        prefs(paired = false)
        names.forEachIndexed { i, n ->
            page(i, "$prefix$n")
            page(i, "$prefix$n-entera", tall = true)
        }
        prefs(paired = true)
        Status.set("Buscando el PC en la red…")
        page(0, "${prefix}buscando")
        Link.ws = FakeSocket()
        page(0, "${prefix}conectado")
        page(2, "${prefix}ajustes-vinculado", tall = true)
        Link.ws = null

        prefs(paired = false, consent = false)
        main(0).let { dialog("${prefix}consentimiento"); it.finish() }

        prefs(paired = false)
        val a = main(1)
        find(a.window.decorView, "Permitir")!!.performClick()
        dialog("${prefix}aviso-permiso")
        a.finish()

        val n = Robolectric.buildActivity(NotifPrivacyActivity::class.java).setup().get()
        val m = n.resources.displayMetrics
        draw(n.window.decorView, "${prefix}notificaciones-apps", m.widthPixels, m.heightPixels)

        val s = main(0)
        ShareSheet.show(s, "Enviar a PC de prueba", "2 archivo(s), 3,4 MB\n\nvacaciones.jpg\ninforme.pdf", {}, {})
        dialog("${prefix}compartir")
        s.finish()
    }

    @Test
    fun capturas() {
        RuntimeEnvironment.setQualifiers("es-rCO-w411dp-h891dp-night-420dpi")
        all("")
    }

    @Test
    fun claro() {
        RuntimeEnvironment.setQualifiers("es-rCO-w411dp-h891dp-night-420dpi")
        app.getSharedPreferences("umbral_ui", Context.MODE_PRIVATE).edit().putInt("mode", Appearance.LIGHT).commit()
        all("claro-")
    }

    /** Teléfono estrecho con la letra al máximo, tableta y apaisado: nada debe quedar cortado. */
    @Test
    fun tamanos() {
        RuntimeEnvironment.setQualifiers("es-rCO-w360dp-h740dp-night-xhdpi")
        RuntimeEnvironment.setFontScale(1.5f)
        prefs(paired = false)
        listOf("inicio", "permisos", "ajustes").forEachIndexed { i, n -> page(i, "letra150-$n", tall = true) }
        RuntimeEnvironment.setFontScale(1.0f)
        RuntimeEnvironment.setQualifiers("es-rCO-w891dp-h411dp-land-night-420dpi")
        page(0, "apaisado-inicio")
        page(2, "apaisado-ajustes")
        RuntimeEnvironment.setQualifiers("es-rCO-w800dp-h1280dp-night-xhdpi")
        page(0, "tableta-inicio")
        page(2, "tableta-ajustes")
    }

    private class FakeSocket : WebSocket {
        override fun cancel() {}
        override fun close(code: Int, reason: String?) = true
        override fun queueSize() = 0L
        override fun request() = Request.Builder().url("https://pc.invalid/").build()
        override fun send(bytes: ByteString) = true
        override fun send(text: String) = true
    }

    /** El almacén de claves de Android no existe en la JVM: basta con que diga que la clave ya está. */
    class FakeKeyStore : Provider("AndroidKeyStore", 1.0, "solo pruebas") {
        init {
            put("KeyStore.AndroidKeyStore", Spi::class.java.name)
        }

        class Spi : KeyStoreSpi() {
            override fun engineContainsAlias(alias: String?) = true
            override fun engineAliases() = Collections.emptyEnumeration<String>()
            override fun engineGetKey(alias: String?, password: CharArray?): Key? = null
            override fun engineGetCertificateChain(alias: String?): Array<Certificate>? = null
            override fun engineGetCertificate(alias: String?): Certificate? = null
            override fun engineGetCreationDate(alias: String?) = Date()
            override fun engineSetKeyEntry(alias: String?, key: Key?, password: CharArray?, chain: Array<out Certificate>?) {}
            override fun engineSetKeyEntry(alias: String?, key: ByteArray?, chain: Array<out Certificate>?) {}
            override fun engineSetCertificateEntry(alias: String?, cert: Certificate?) {}
            override fun engineDeleteEntry(alias: String?) {}
            override fun engineSize() = 1
            override fun engineIsKeyEntry(alias: String?) = true
            override fun engineIsCertificateEntry(alias: String?) = false
            override fun engineGetCertificateAlias(cert: Certificate?): String? = null
            override fun engineStore(stream: java.io.OutputStream?, password: CharArray?) {}
            override fun engineLoad(stream: java.io.InputStream?, password: CharArray?) {}
        }
    }
}
