package com.jarvis.assistant.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatDraftPolicyTest {
    @Test fun preservesWhitespaceAndMultilingualDrafts() {
        val draft = "  Hindi हिन्दी aur English\nnext line  "
        assertEquals(draft, ChatDraftPolicy.normalize(draft))
    }

    @Test fun nullBecomesEmptyAndLongDraftIsBounded() {
        assertEquals("", ChatDraftPolicy.normalize(null))
        val long = "x".repeat(ChatDraftPolicy.MAX_LENGTH + 50)
        assertEquals(ChatDraftPolicy.MAX_LENGTH, ChatDraftPolicy.normalize(long).length)
    }
}
