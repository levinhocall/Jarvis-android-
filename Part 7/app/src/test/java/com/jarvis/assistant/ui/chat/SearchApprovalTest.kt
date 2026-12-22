package com.jarvis.assistant.ui.chat

import org.junit.Assert.*
import org.junit.Test

class SearchApprovalTest {
    private fun ticket() = SearchApproval("sample", 8L, 10L)

    @Test fun approvalCanOnlyBeUsedOnce() {
        val t = ticket()
        assertTrue(t.consume("sample", 8, 30009, true))
        assertFalse(t.consume("sample", 8, 30009, true))
    }

    @Test fun backgroundEditsStopOrReplacementInvalidateApproval() {
        assertFalse(ticket().consume("sample", 8, 11, false))
        assertFalse(ticket().consume("another", 8, 11, true))
        assertFalse(ticket().consume("sample", 9, 11, true))
        val dismissed = ticket()
        dismissed.invalidate()
        assertFalse(dismissed.consume("sample", 8, 11, true))
    }

    @Test fun staleOrInvalidTimeIsRejected() {
        assertFalse(ticket().consume("sample", 8, 30010, true))
        assertFalse(ticket().consume("sample", 8, 9, true))
    }
}
