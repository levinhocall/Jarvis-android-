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

class TaskCancellationTest {
    private val engine = AgentTaskEngine
    @Before fun start() { engine.begin("First test task") }
    @After fun cleanup() { engine.resetForSession() }

    @Test fun stopCannotBeReversedByLateResults() {
        engine.requestCancellation()
        engine.requestCancellation()
        engine.failCurrentStep("late failure")
        engine.updateActivity("stale progress")
        engine.recordCompletionEvidence(AgentTaskEngine.CompletionEvidence.VERIFIED_GOAL, "late success")
        assertFalse(engine.finish(AgentTaskEngine.State.COMPLETED))
        assertFalse(engine.resumeTask())
        assertFalse(engine.markItemProcessed("one", true))
        assertEquals("CANCELLED", engine.taskState.value?.currentStatus)
        assertEquals(AgentTaskEngine.CompletionEvidence.CANCELLED, engine.current()?.completionEvidence)
    }

    @Test fun completedTaskSurvivesSessionStop() {
        engine.recordCompletionEvidence(AgentTaskEngine.CompletionEvidence.VERIFIED_GOAL, "observed")
        assertTrue(engine.finish(AgentTaskEngine.State.COMPLETED))
        engine.requestCancellation()
        assertEquals("COMPLETED", engine.taskState.value?.currentStatus)
    }

    @Test fun stopWakesPausedWorkWithoutExecution() = runBlocking {
        assertTrue(engine.pauseTask())
        val queued = async(start = CoroutineStart.UNDISPATCHED) {
            engine.executeUiMutation("paused") { error("cancelled work ran") }
        }
        engine.requestCancellation()
        assertFalse(withTimeout(1500) { queued.await() })
    }

    @Test fun replacementInvalidatesPausedWork() = runBlocking {
        engine.pauseTask()
        val queued = async(start = CoroutineStart.UNDISPATCHED) { engine.awaitIfRunnable() }
        engine.begin("second test task")
        assertFalse(withTimeout(1500) { queued.await() })
        assertTrue(engine.awaitIfRunnable())
    }

    @Test fun lateResultCannotCompleteReplacement() = runBlocking {
        val dispatch = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val first = async {
            engine.executeUiMutation("synthetic") {
                dispatch.complete(Unit)
                release.await()
                true
            }
        }
        withTimeout(3000) { dispatch.await() }
        engine.requestCancellation()
        val replacement = engine.begin("new goal")
        release.complete(Unit)
        assertFalse(withTimeout(3000) { first.await() })
        assertEquals(replacement.taskId, engine.taskState.value?.taskId)
        assertEquals(0, replacement.consecutiveFailureCount)
    }

    @Test fun stopInvalidatesDelayedReadbackAfterNextTaskStarts() {
        val previous = SerializedActionExecutor.generation()
        engine.requestCancellation()
        assertFalse(SerializedActionExecutor.accepts(previous))
        engine.begin("another task")
        assertFalse(SerializedActionExecutor.accepts(previous))
        assertTrue(SerializedActionExecutor.accepts(SerializedActionExecutor.generation()))
    }
}
