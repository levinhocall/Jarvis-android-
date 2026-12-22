package com.jarvis.assistant.vision

import org.junit.Assert.*
import org.junit.Test

class LabelGuardTest {
    private val rows = listOf(LabelGuard.Candidate(1, "Open", ""), LabelGuard.Candidate(2, "", "Back"))

    @Test fun stalePositionCannotFallThroughToAnotherControl() {
        assertTrue(LabelGuard.permits(rows, "Back", 2))
        assertFalse(LabelGuard.permits(rows, "Back", 1))
        assertFalse(LabelGuard.permits(rows, "", 1))
        assertFalse(LabelGuard.permits(rows, "Unknown", 3))
        assertFalse(LabelGuard.permits(rows, "Open file", 1))
    }

    @Test fun duplicateLabelsAreAmbiguousEvenWithAnOrdinal() {
        val repeated = rows + LabelGuard.Candidate(3, "", "OPEN")
        assertFalse(LabelGuard.permits(repeated, "open", 1))
        assertFalse(LabelGuard.permits(repeated, "Open", null))
        assertTrue(LabelGuard.permits(repeated, "Back", null))
    }

    @Test fun hindiVowelsAndMarksRemainSignificant() {
        val controls = listOf(LabelGuard.Candidate(1, "खोलो", ""), LabelGuard.Candidate(2, "खाली", ""))
        assertTrue(LabelGuard.permits(controls, "खोलो", 1))
        assertFalse(LabelGuard.permits(controls, "खाली", 1))
        assertNotEquals(LabelGuard.canonical("दिन"), LabelGuard.canonical("दीन"))
    }
}
