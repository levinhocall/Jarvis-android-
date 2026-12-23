package com.jarvis.assistant.automation.agent

import org.junit.Assert.*
import org.junit.Test

class ToolResultGateTest {
    @Test fun onlyCurrentRunningSessionMayReceiveResult() {
        assertTrue(ToolResultGate.accepts(4, 4, false, true, true))
        assertFalse(ToolResultGate.accepts(3, 4, false, true, true))
        assertFalse(ToolResultGate.accepts(4, 4, true, true, true))
        assertFalse(ToolResultGate.accepts(4, 4, false, false, true))
        assertFalse(ToolResultGate.accepts(4, 4, false, true, false))
    }

    @Test fun aNewTaskCannotReviveAnOldCallback() {
        val old = 12L
        assertFalse(ToolResultGate.accepts(old, old + 2, false, true, true))
        assertTrue(ToolResultGate.accepts(old + 2, old + 2, false, true, true))
    }
}
