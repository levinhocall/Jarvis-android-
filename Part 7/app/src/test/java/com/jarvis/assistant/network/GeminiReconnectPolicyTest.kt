package com.jarvis.assistant.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiReconnectPolicyTest {
    @Test
    fun normalFailuresUseBoundedExponentialBackoff() {
        assertEquals(500L, GeminiReconnectPolicy.plan(0, cooldown = false).delayMillis)
        assertEquals(1_000L, GeminiReconnectPolicy.plan(1, cooldown = false).delayMillis)
        assertEquals(8_000L, GeminiReconnectPolicy.plan(4, cooldown = false).delayMillis)
    }

    @Test
    fun quotaCooldownStartsSlowAndCapsDelay() {
        assertEquals(5_000L, GeminiReconnectPolicy.plan(0, cooldown = true).delayMillis)
        assertEquals(30_000L, GeminiReconnectPolicy.plan(3, cooldown = true).delayMillis)
        assertEquals(30_000L, GeminiReconnectPolicy.plan(4, cooldown = true).delayMillis)
    }

    @Test
    fun automaticRetryStopsAfterFiveAttempts() {
        assertTrue(GeminiReconnectPolicy.plan(4, cooldown = false).shouldRetry)
        val exhausted = GeminiReconnectPolicy.plan(5, cooldown = false)
        assertFalse(exhausted.shouldRetry)
        assertEquals(0L, exhausted.delayMillis)
    }

    @Test
    fun negativeAttemptsAreRejected() {
        assertFalse(GeminiReconnectPolicy.plan(-1, cooldown = false).shouldRetry)
    }
}
