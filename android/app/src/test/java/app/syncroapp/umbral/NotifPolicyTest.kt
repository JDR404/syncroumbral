package app.syncroapp.umbral

import app.syncroapp.umbral.NotifPolicy.Level
import app.syncroapp.umbral.NotifPolicy.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifPolicyTest {
    private val bank = "com.banco"

    @Test
    fun excludedAppSharesNothingEvenIfOthersDo() {
        val r = Rules(apps = mapOf(bank to Level.NONE))
        assertEquals(Level.NONE, NotifPolicy.level(r, bank, false, "Pago", "de 10"))
        assertEquals(Level.FULL, NotifPolicy.level(r, "com.chat", false, "Ana", "hola"))
    }

    @Test
    fun masterSwitchWinsOverEveryApp() {
        val r = Rules(enabled = false, apps = mapOf(bank to Level.FULL))
        assertEquals(Level.NONE, NotifPolicy.appLevel(r, bank))
    }

    @Test
    fun allowListWhenDefaultIsNone() {
        val r = Rules(defaultLevel = Level.NONE, apps = mapOf("com.chat" to Level.FULL))
        assertEquals(Level.FULL, NotifPolicy.appLevel(r, "com.chat"))
        assertEquals(Level.NONE, NotifPolicy.appLevel(r, "com.nueva"))
    }

    @Test
    fun codesAreHiddenByDefaultButProtectionNeverRaisesTheLevel() {
        assertEquals(Level.BASIC, NotifPolicy.level(Rules(), bank, false, "Banco", "Su código es 123456"))
        assertEquals(Level.BASIC, NotifPolicy.level(Rules(), bank, true, "Banco", "movimiento"))
        assertEquals(Level.FULL, NotifPolicy.level(Rules(protectSensitive = false), bank, false, "Su código es 123456"))
        assertEquals(Level.NONE, NotifPolicy.level(Rules(apps = mapOf(bank to Level.NONE)), bank, true, "código 1234"))
    }

    @Test
    fun recognisesCommonCodesAndIgnoresOrdinaryText() {
        for (s in listOf("G-482913 is your Google verification code", "Tu clave dinámica: 123 456", "PIN 4821", "OTP: 99-88-77")) {
            assertTrue(s, NotifPolicy.looksSensitive(s))
        }
        for (s in listOf("Nos vemos a las 3", "Pedido 123456 en camino", "¿Me pasas el código del portón?", "")) {
            assertFalse(s, NotifPolicy.looksSensitive(s))
        }
        assertTrue("el título y el texto se miran juntos", NotifPolicy.looksSensitive("Código de verificación", "482913", null))
    }

    @Test
    fun basicKeyHidesTheAndroidKey() {
        val key = "0|com.chat|1|57300@s.example|10001"
        val hidden = NotifPolicy.publicKey(key, Level.BASIC)
        assertFalse(hidden.contains("57300"))
        assertEquals(hidden, NotifPolicy.publicKey(key, Level.BASIC))
        assertNotEquals(hidden, NotifPolicy.publicKey(key + "1", Level.BASIC))
        assertEquals(key, NotifPolicy.publicKey(key, Level.FULL))
    }
}
