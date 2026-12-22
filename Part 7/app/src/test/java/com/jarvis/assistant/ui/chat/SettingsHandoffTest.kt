package com.jarvis.assistant.ui.chat

import org.junit.Assert.*
import org.junit.Test

class SettingsHandoffTest {
    private val request = SettingsHandoff("fixture.settings", "Wi-Fi", 15L, 3L, 500L)

    @Test fun rejectOldRevisionUnrelatedWindowOrContentChange() {
        for (event in listOf(
            request.evaluate(true, 3, 501, 15, "fixture.settings", true),
            request.evaluate(true, 3, 501, 16, "fixture.other", true),
            request.evaluate(true, 3, 501, 16, "fixture.settings", false)
        )) assertEquals(SettingsHandoff.Result.WAIT, event)
    }

    @Test fun stopOrDisconnectInvalidateLateEvents() {
        assertEquals(SettingsHandoff.Result.INVALIDATED, request.evaluate(true, 4, 502, 16, "fixture.settings", true))
        assertEquals(SettingsHandoff.Result.INVALIDATED, request.evaluate(false, 3, 502, 16, "fixture.settings", true))
    }

    @Test fun deadlineAndClockAnomalyFailClosed() {
        assertEquals(SettingsHandoff.Result.EXPIRED, request.evaluate(true, 3, 5500, 16, "fixture.settings", true))
        assertEquals(SettingsHandoff.Result.EXPIRED, request.evaluate(true, 3, 499, 16, "fixture.settings", true))
    }

    @Test fun matchingWindowDoesNotProveSwitchState() {
        val result = request.evaluate(true, 3, 510, 16, "fixture.settings", true)
        assertEquals(SettingsHandoff.Result.OBSERVED, result)
        assertTrue(request.receipt(result).contains("Switch state not checked"))
    }
}
