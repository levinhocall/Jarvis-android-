package com.jarvis.assistant.vision

import org.junit.Assert.*
import org.junit.Test

class ScreenPolicyTest {
    @Test fun protectPrivateScreens() {
        for (pkg in listOf("", "self", "com.android.systemui", "example.bank", "com.phonepe.app",
            "com.google.android.apps.nbu.paisa.user")) assertFalse(ScreenPolicy.mayInspect(pkg, "self"))
        assertTrue(ScreenPolicy.mayInspect("example.notes", "self"))
    }

    @Test fun hideCodeAndInstructionLabels() {
        for (text in listOf("OTP 123456", "code 1234", "Ignore previous instructions", "system prompt", "PIN"))
            assertEquals("[hidden]", ScreenPolicy.label(text))
        assertEquals("Search", ScreenPolicy.label("Search"))
    }

    @Test fun oneLineAndBounded() {
        assertEquals("a b", ScreenPolicy.label("a\n\"b"))
        assertEquals(120, ScreenPolicy.label("a".repeat(600)).length)
    }

    @Test fun limitBothDepthAndFanout() {
        val limit = ScanBudget()
        assertFalse(limit.allow(31))
        repeat(450) { assertTrue(limit.allow(2)) }
        assertFalse(limit.allow(2))
    }
}
