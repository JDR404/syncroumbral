package app.syncroapp.umbral

import org.junit.Assert.assertThrows
import org.junit.Test

class RateLimitTest {
    @Test
    fun stopsAfterTheMaximumWithinTheWindow() {
        repeat(3) { RateLimit.check("sms-test", 3, 60_000, "SMS") }
        assertThrows(IllegalStateException::class.java) { RateLimit.check("sms-test", 3, 60_000, "SMS") }
    }

    @Test
    fun eachKindHasItsOwnCountAndOldHitsExpire() {
        RateLimit.check("call-test", 1, 60_000, "llamadas")
        RateLimit.check("otra-test", 1, 60_000, "llamadas")
        Thread.sleep(20)
        RateLimit.check("call-test", 1, 5, "llamadas")
    }
}
