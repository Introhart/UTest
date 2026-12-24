package hart.mart.utest.data.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileThrottleTest {
    @Test
    fun rateLimitHonorsRetryAfterAcrossConcurrentResponses() {
        var now = 0L
        val throttle = TileThrottle { now }
        throttle.record(429, "120")
        throttle.record(403, null)
        now = 119_999
        assertTrue(throttle.isBlocked())
        now++
        assertFalse(throttle.isBlocked())
    }

    @Test
    fun forbiddenPausesDownloadsButTemporaryFailuresAllowManualRetry() {
        var now = 0L
        val throttle = TileThrottle { now }
        throttle.record(503, null)
        assertFalse(throttle.isBlocked())
        throttle.record(403, null)
        assertTrue(throttle.isBlocked())
        now = 60_000
        assertFalse(throttle.isBlocked())
    }
}
