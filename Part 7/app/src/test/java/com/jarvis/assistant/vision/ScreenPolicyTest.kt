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

    @Test fun rejectedWhenLockedDisconnectedOrNoValidWindow() {
        val w = ScreenPolicy.Window("demo.notes", 12, 100)
        assertTrue(ScreenPolicy.allowWindow(w, "self", false, true))
        assertFalse(ScreenPolicy.allowWindow(w, "self", true, true))
        assertFalse(ScreenPolicy.allowWindow(w, "self", false, false))
        assertFalse(ScreenPolicy.allowWindow(w.copy(id = -1), "self", false, true))
        assertFalse(ScreenPolicy.allowWindow(w.copy(pkg = "com.android.permissioncontroller"), "self", false, true))
    }

    @Test fun screenIdentityIncludesAppWindowAndUiRevision() {
        val w = ScreenPolicy.Window("demo.notes", 12, 100)
        assertNotEquals(w, w.copy(pkg = "demo.photos"))
        assertNotEquals(w, w.copy(id = 13))
        assertNotEquals(w, w.copy(revision = 101))
    }

    @Test fun privateLabelsInHindiAndOtherDigitSetsStayHidden() {
        for (text in listOf("कोड १२३४", "पासवर्ड", "ओटीपी", "٢٣٤٥", "1.2.3.4"))
            assertEquals("[hidden]", ScreenPolicy.label(text))
    }
}
