package com.jarvis.assistant.automation.agent

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class RecoveryTest {
    private val engine = AgentTaskEngine
    private val queue = SerializedActionExecutor
    private val flags = mutableListOf<Boolean>()

    @Before fun prepare() {
        engine.resetForSession()
        engine.attachCheckpoint { flags.add(it) }
    }

    @After fun clean() {
        engine.attachCheckpoint(null)
        engine.resetForSession()
    }

    @Test fun onlyActiveAndSettledTransitionsAreWritten() {
        val first = engine.begin("fixture task")
        assertSame(first, engine.begin("  Fixture   task "))
        engine.pauseTask()
        engine.begin("replacement task")
        assertEquals(listOf(true), flags)
        engine.requestCancellation()
        engine.requestCancellation()
        assertEquals(listOf(true, false), flags)
        engine.begin("next")
        engine.resetForSession()
        assertEquals(listOf(true, false, true, false), flags)
        assertNull(engine.current())
    }

    @Test fun stateSetterCannotMarkUnverifiedWorkComplete() {
        engine.begin("fixture")
        engine.setState(AgentTaskEngine.State.COMPLETED)
        assertNotEquals(AgentTaskEngine.State.COMPLETED, engine.current()?.status)
        assertEquals(listOf(true), flags)
        engine.recordCompletionEvidence(AgentTaskEngine.CompletionEvidence.VERIFIED_GOAL, "fixture reached")
        engine.setState(AgentTaskEngine.State.COMPLETED)
        assertEquals(AgentTaskEngine.State.COMPLETED, engine.current()?.status)
        assertEquals(listOf(true, false), flags)
    }

    @Test fun failedStorageCannotBlockStop() {
        engine.attachCheckpoint { throw IllegalStateException("storage unavailable") }
        val task = engine.begin("sample")
        engine.requestCancellation()
        assertTrue(task.cancellationRequested)
        assertFalse(queue.accepts(task.actionGeneration))
    }

    @Test fun deadlineIncludesTimeWaitingForTheActionQueue() = runBlocking {
        engine.begin("fixture")
        val acquired = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val first = async { queue.execute("held") { acquired.complete(Unit); release.await(); true } }
        var calls = 0
        try {
            withTimeout(3000L) { acquired.await() }
            val late = withTimeout(3000L) { queue.execute("expired", 100L) { calls++; true } }
            assertNull(late)
            assertEquals(0, calls)
        } finally {
            release.complete(Unit)
        }
        assertEquals(true, first.await())
        assertEquals(0, calls)
    }

    @Test fun queuedWorkDoesNotReviveWhenAnotherTaskStarts() = runBlocking {
        val old = engine.begin("one").actionGeneration
        val acquired = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val first = async { queue.execute("in flight") { acquired.complete(Unit); release.await(); true } }
        withTimeout(3000L) { acquired.await() }
        var calls = 0
        val late = async(start = CoroutineStart.UNDISPATCHED) {
            queue.execute("stale", expectedGeneration = old) { calls++; true }
        }
        engine.requestCancellation()
        val next = engine.begin("two")
        release.complete(Unit)
        assertNull(first.await())
        assertNull(late.await())
        assertEquals(0, calls)
        assertEquals(true, queue.execute("fresh", expectedGeneration = next.actionGeneration) { true })
    }

    @Test fun blockedWorkCannotSilentlySwitchBackToActing() = runBlocking {
        engine.begin("fixture")
        engine.setState(AgentTaskEngine.State.BLOCKED)
        engine.setState(AgentTaskEngine.State.ACTING)
        assertFalse(engine.awaitIfRunnable())
        assertEquals(AgentTaskEngine.State.BLOCKED, engine.current()?.status)
        assertEquals(listOf(true), flags)
    }
}
