package com.kasirkupos.app

import com.kasirkupos.app.core.security.PinAttemptLimiter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinAttemptLimiterUnitTest {
    @Test
    fun locksProgressivelyAndResetsOnSuccess() {
        var now = 1_000_000L
        val limiter = PinAttemptLimiter { now }
        val key = "login:1"

        repeat(4) {
            assertEquals(0L, limiter.recordFailure(key))
            assertEquals(0L, limiter.remainingCooldownSeconds(key))
        }

        val softLock = limiter.recordFailure(key)
        assertEquals(30L, softLock)
        assertTrue(limiter.remainingCooldownSeconds(key) > 0L)

        now += 31_000L
        assertEquals(0L, limiter.remainingCooldownSeconds(key))

        repeat(4) { limiter.recordFailure(key) }
        val hardLock = limiter.recordFailure(key)
        assertEquals(300L, hardLock)

        limiter.reset(key)
        assertEquals(0L, limiter.remainingCooldownSeconds(key))
    }
}
