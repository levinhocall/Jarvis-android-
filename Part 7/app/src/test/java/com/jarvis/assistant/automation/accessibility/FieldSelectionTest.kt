package com.jarvis.assistant.automation.accessibility

import org.junit.Assert.*
import org.junit.Test

class FieldSelectionTest {
    private val first = FieldSelection.Field("demo", 42, "draft", 0, 0, 100, 40)

    @Test fun overlappingAndPartialTreesCannotAuthorizeTyping() {
        val a = first to 1
        assertEquals(a, FieldSelection.unique(listOf(a), true))
        assertNull(FieldSelection.unique(listOf(a, first to 2), true))
        assertNull(FieldSelection.unique(listOf(a), false))
        assertTrue(first.contains(99, 39))
        assertFalse(first.contains(100, 40))
    }

    @Test fun requireSameWindowAndSameFieldOnReadback() {
        for (other in listOf(first.copy(pkg="other"), first.copy(window=4),
            first.copy(id="another"), first.copy(top=5))) {
            assertNull(FieldSelection.unique(listOf(other to 1), true, first))
        }
    }

    @Test fun preserveSpacingAndRejectPartialReadback() {
        assertTrue(FieldSelection.exact("नमस्ते\r\nworld", "नमस्ते\nworld"))
        assertFalse(FieldSelection.exact("hello", "hello world"))
        assertFalse(FieldSelection.exact("a b", "a  b"))
        assertFalse(FieldSelection.exact(null, "hey"))
        assertFalse(FieldSelection.exact("", ""))
    }
}
