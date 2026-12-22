package com.jarvis.assistant.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessibilityStatusTest {
    @Test fun bindingSurvivesDelayedSettingsUpdate() {
        assertEquals(AccessibilityStatus.CONNECTED, AccessibilityStatus.resolve(true, false, false))
    }

    @Test fun selectionAloneIsNotAConnection() {
        assertEquals(AccessibilityStatus.WAITING, AccessibilityStatus.resolve(false, true, false))
        assertEquals(AccessibilityStatus.WAITING, AccessibilityStatus.resolve(false, null, true))
    }

    @Test fun unknownIsNotOff() {
        assertEquals(AccessibilityStatus.UNKNOWN, AccessibilityStatus.resolve(false, null, false))
        assertEquals(AccessibilityStatus.OFF, AccessibilityStatus.resolve(false, false, false))
    }

    @Test fun disconnectAndRebind() {
        val states = listOf(false, true, false, true).map { AccessibilityStatus.resolve(it, true, true) }
        assertEquals(listOf(AccessibilityStatus.WAITING, AccessibilityStatus.CONNECTED,
            AccessibilityStatus.WAITING, AccessibilityStatus.CONNECTED), states)
    }
}
