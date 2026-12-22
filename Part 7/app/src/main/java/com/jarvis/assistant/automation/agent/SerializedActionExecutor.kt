package com.jarvis.assistant.automation.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Ensures strict sequential execution of all UI mutation actions.
 * Guarantees that clicks, text inputs, scrolls, and key presses NEVER run concurrently,
 * preventing race conditions, overlapping gestures, and corrupted UI states.
 */
object SerializedActionExecutor {
    private val mutex = Mutex()
    private val isCancelled = AtomicBoolean(false)
    private val taskGeneration = AtomicLong(0L)

    fun generation(): Long = taskGeneration.get()

    fun accepts(generation: Long): Boolean =
        generation == taskGeneration.get() && !isCancelled.get()

    val isBusy: Boolean
        get() = mutex.isLocked

    fun cancelAllPendingActions() {

        isCancelled.set(true)
        taskGeneration.incrementAndGet()
    }

    fun resetCancellation() {
        taskGeneration.incrementAndGet()
        isCancelled.set(false)
    }

    /** Starts a fresh task epoch; actions queued by an older task remain invalid. */
    fun startNewTask(): Long {
        isCancelled.set(false)
        return taskGeneration.incrementAndGet()
    }

    /**
     * Executes the given UI mutation block exclusively under a Mutex.
     * Only one block can execute at a time across the entire application.
     */
    suspend fun <T> execute(
        actionName: String,
        timeoutMs: Long = 15_000L,
        expectedGeneration: Long? = null,
        block: suspend () -> T
    ): T? {
        // Capture before waiting for the mutex so cancellation followed by a new task
        // cannot accidentally revive an older queued mutation.
        val submittedGeneration = expectedGeneration ?: taskGeneration.get()
        return withContext(Dispatchers.IO) {
            if (isCancelled.get() || submittedGeneration != taskGeneration.get()) return@withContext null
            mutex.withLock {
                if (isCancelled.get() || submittedGeneration != taskGeneration.get()) return@withLock null
                try {
                    val result = withTimeoutOrNull(timeoutMs) { block() }
                    result?.takeIf { !isCancelled.get() && submittedGeneration == taskGeneration.get() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }
    }
}
