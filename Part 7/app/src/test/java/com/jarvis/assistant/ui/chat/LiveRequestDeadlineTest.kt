package com.jarvis.assistant.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveRequestDeadlineTest {
    private val ticket = LiveRequestDeadline(baselineTurns = 3, sentAt = 100)

    @Test fun aNewTurnCompletesWithoutRetry() {
        assertEquals(LiveRequestDeadline.State.WAITING, ticket.evaluate(101, 3, true, true))
        assertEquals(LiveRequestDeadline.State.COMPLETED, ticket.evaluate(101, 4, true, true))
    }

    @Test fun deadlineUsesMonotonicTimeAndHasExactBoundary() {
        assertEquals(LiveRequestDeadline.State.WAITING,
            ticket.evaluate(100 + LiveRequestDeadline.TIMEOUT_MS - 1, 3, true, true))
        assertEquals(LiveRequestDeadline.State.TIMED_OUT,
            ticket.evaluate(100 + LiveRequestDeadline.TIMEOUT_MS, 3, true, true))
        assertEquals(LiveRequestDeadline.State.TIMED_OUT, ticket.evaluate(99, 3, true, true))
    }

    @Test fun disconnectOrReplacementCancelsTheWait() {
        assertEquals(LiveRequestDeadline.State.CANCELLED, ticket.evaluate(101, 3, false, true))
        assertEquals(LiveRequestDeadline.State.CANCELLED, ticket.evaluate(101, 3, true, false))
    }

    @Test fun recoveryRestoresOriginalOnlyWhenCurrentInputIsEmpty() {
        val pending = LiveRequestDeadline(3, 100, "explain quantum computing")
        assertEquals("explain quantum computing", pending.recoverDraft(""))
        assertEquals("new draft", pending.recoverDraft("new draft"))
    }
}
