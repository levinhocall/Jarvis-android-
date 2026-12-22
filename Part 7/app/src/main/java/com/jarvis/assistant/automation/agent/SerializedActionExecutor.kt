package com.jarvis.assistant.automation.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Serialize UI actions and invalidate old callers atomically across Stop and replacement. */
object SerializedActionExecutor {
    private val mutex = Mutex()
    private data class Epoch(val generation: Long, val cancelled: Boolean)
    @Volatile private var current = Epoch(0, false)

    fun generation(): Long = current.generation

    fun accepts(generation: Long): Boolean {
        val snapshot = current
        return !snapshot.cancelled && snapshot.generation == generation
    }

    val isBusy: Boolean get() = mutex.isLocked

    @Synchronized
    fun cancelAllPendingActions() {
        current = Epoch(current.generation + 1, true)
    }

    fun resetCancellation() { startNewTask() }

    @Synchronized
    fun startNewTask(): Long {
        current = Epoch(current.generation + 1, false)
        return current.generation
    }

    /** The timeout includes queue time. A timed-out mutation may have dispatched already. */
    @Suppress("UNUSED_PARAMETER")
    suspend fun <T> execute(
        actionName: String,
        timeoutMs: Long = 15_000L,
        expectedGeneration: Long? = null,
        block: suspend () -> T
    ): T? {
        val submitted = expectedGeneration ?: generation()
        if (!accepts(submitted) || timeoutMs <= 0) return null
        return try {
            withTimeoutOrNull(timeoutMs) {
                withContext(Dispatchers.IO) {
                    mutex.withLock {
                        if (!accepts(submitted)) return@withLock null
                        block()?.takeIf { accepts(submitted) }
                    }
                }
            }?.takeIf { accepts(submitted) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
