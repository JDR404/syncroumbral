package app.syncroapp.umbral

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import app.syncroapp.umbral.NotifPolicy.Level
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 30, 35])
class PrivacyAndPermissionsTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val prefs = NotifPrefs(app)

    private fun sbn(pkg: String, title: String, text: String): StatusBarNotification {
        val pi = PendingIntent.getBroadcast(app, 0, Intent("x"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(app).setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title).setContentText(text).setSubText("cuenta@ejemplo")
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?, "Copiar 482913", pi).build())
            .build()
        @Suppress("DEPRECATION")
        return StatusBarNotification(pkg, pkg, 7, "573001112233", 1000, 1, 0, n, Process.myUserHandle(), 1L)
    }

    private fun json(pkg: String, title: String, text: String) = NotifOps.toJson(app, sbn(pkg, title, text), null)

    @Test
    fun excludedAppProducesNothingAtAll() {
        prefs.setApp("com.banco", Level.NONE)
        assertNull(json("com.banco", "Pago", "Pagaste 10"))
        assertNotNull(json("com.chat", "Ana", "hola"))
        prefs.setEnabled(false)
        assertNull(json("com.chat", "Ana", "hola"))
    }

    @Test
    fun basicSendsNoContentAnywhereInTheMessage() {
        prefs.setApp("com.chat", Level.BASIC)
        val out = json("com.chat", "Ana Pérez", "te veo a las 8")!!.toString()
        for (secret in listOf("Ana", "a las 8", "cuenta@ejemplo", "573001112233", "482913", "Copiar")) {
            assertTrue("$secret no debe salir: $out", !out.contains(secret))
        }
    }

    @Test
    fun verificationCodesLeaveTheirContentOnThePhone() {
        val out = json("com.banco", "Banco", "Tu código de verificación es 482913")!!
        assertTrue(!out.toString().contains("482913"))
        assertEquals(0, out.getJSONArray("actions").length())
        prefs.setProtect(false)
        assertTrue(json("com.banco", "Banco", "Tu código es 482913")!!.toString().contains("482913"))
    }

    @Test
    fun preferencesSurviveUnpairingAndUnknownValuesShareNothing() {
        prefs.setApp("com.banco", Level.NONE)
        prefs.setDefault(Level.BASIC)
        Store(app).clear()
        val again = NotifPrefs(app).rules()
        assertEquals(Level.NONE, again.apps["com.banco"])
        assertEquals(Level.BASIC, again.defaultLevel)
        app.getSharedPreferences("umbral_notif", 0).edit().putString("app:com.x", "ALGO_NUEVO").commit()
        assertEquals(Level.NONE, NotifPrefs(app).rules().apps["com.x"])
    }

    @Test
    fun smsCallLogContactsAndDialNeedTheirPermissionEveryTime() {
        val phone = listOf("contacts" to JSONObject(), "calllog" to JSONObject(), "dial" to JSONObject().put("number", "123"))
        val sms = listOf("sms_threads" to JSONObject(), "sms_list" to JSONObject().put("address", "123"),
            "sms_send" to JSONObject().put("address", "123").put("text", "hola"))
        for ((op, a) in phone) assertThrows(op, IllegalStateException::class.java) { PhoneOps.handle(app, op, a) }
        for ((op, a) in sms) assertThrows(op, IllegalStateException::class.java) { SmsOps.handle(app, op, a) }

        // Con permiso, una orden mal formada se rechaza; al revocarlo vuelve a no hacer nada.
        shadowOf(app).grantPermissions(Manifest.permission.SEND_SMS, Manifest.permission.CALL_PHONE)
        assertThrows(IllegalArgumentException::class.java) {
            SmsOps.handle(app, "sms_send", JSONObject().put("address", "x;rm").put("text", "hola"))
        }
        assertThrows(IllegalArgumentException::class.java) {
            SmsOps.handle(app, "sms_send", JSONObject().put("address", "123").put("text", "a".repeat(1001)))
        }
        assertThrows(IllegalArgumentException::class.java) { PhoneOps.handle(app, "dial", JSONObject().put("number", "tel:1")) }
        shadowOf(app).denyPermissions(Manifest.permission.SEND_SMS)
        assertThrows(IllegalStateException::class.java) {
            SmsOps.handle(app, "sms_send", JSONObject().put("address", "123").put("text", "hola"))
        }
    }

    @Test
    fun pairingDataIsStoredAndErasedOnUnpair() {
        val p = Store.parsePairing(
            JSONObject().put("v", 1).put("hosts", org.json.JSONArray(listOf("192.168.1.5"))).put("port", 47600)
                .put("fp", "a".repeat(64)).put("tok", "b".repeat(32)).put("name", "PC <b>").toString()
        )
        val store = Store(app)
        store.savePairing(p)
        store.consent = true
        assertTrue(Store(app).hasPc && !Store(app).paired)
        assertEquals("PC b", Store(app).pcName)
        store.clear()
        assertTrue(!Store(app).hasPc && !Store(app).consent && Store(app).pendingToken == null)
    }

    @Test
    fun hostileQrIsRejected() {
        fun qr(change: JSONObject.() -> Unit) = JSONObject().put("v", 1).put("hosts", org.json.JSONArray(listOf("10.0.0.2")))
            .put("port", 47600).put("fp", "a".repeat(64)).put("tok", "b".repeat(32)).apply(change).toString()
        Store.parsePairing(qr {})
        for (bad in listOf(
            qr { put("v", 2) }, qr { put("port", 22) }, qr { put("fp", "zz") }, qr { put("tok", "1") },
            qr { put("hosts", org.json.JSONArray(listOf("127.0.0.1"))) }, qr { put("hosts", org.json.JSONArray(listOf("evil.example"))) },
            qr { put("hosts", org.json.JSONArray()) }, "no es json",
        )) assertThrows(bad, Exception::class.java) { Store.parsePairing(bad) }
    }

    @Test
    fun onlyTheCertificateFromTheQrIsTrusted() {
        val factory = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as java.security.KeyStore?)
        val certs = (factory.trustManagers[0] as javax.net.ssl.X509TrustManager).acceptedIssuers
        val good = certs[0]
        PinnedTls(KeyManager.sha256Hex(good.encoded)).trustManager.checkServerTrusted(arrayOf(good), "EC")
        assertThrows(java.security.cert.CertificateException::class.java) {
            PinnedTls("0".repeat(64)).trustManager.checkServerTrusted(arrayOf(good), "EC")
        }
    }
}
