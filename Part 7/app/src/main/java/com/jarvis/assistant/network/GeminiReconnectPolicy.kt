package com.jarvis.assistant.network

data class GeminiReconnectPlan(
    val shouldRetry: Boolean,
    val delayMillis: Long
)

/**
 * Bounds automatic Live reconnection so a bad network or server response cannot loop forever.
 * Authentication and setup failures are stopped by the caller before reaching this policy.
 */
object GeminiReconnectPolicy {
    const val MAX_AUTOMATIC_RETRIES = 5
    private const val NORMAL_BASE_DELAY_MS = 500L
    private const val COOLDOWN_BASE_DELAY_MS = 5_000L
    private const val MAX_DELAY_MS = 30_000L

    fun plan(attempt: Int, cooldown: Boolean): GeminiReconnectPlan {
        if (attempt !in 0 until MAX_AUTOMATIC_RETRIES) {
            return GeminiReconnectPlan(shouldRetry = false, delayMillis = 0L)
        }
        val base = if (cooldown) COOLDOWN_BASE_DELAY_MS else NORMAL_BASE_DELAY_MS
        val multiplier = 1L shl attempt.coerceAtMost(6)
        return GeminiReconnectPlan(
            shouldRetry = true,
            delayMillis = (base * multiplier).coerceAtMost(MAX_DELAY_MS)
        )
    }
}
