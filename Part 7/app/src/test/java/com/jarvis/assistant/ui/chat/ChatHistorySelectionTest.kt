package com.jarvis.assistant.ui.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatHistorySelectionTest {
    @Test fun multilingualTextBecomesAnEditableDraft() {
        assertEquals(
            "कल की योजना explain karo",
            ChatHistorySelection.editableDraft("कल की योजना explain karo")
        )
    }

    @Test fun audioPlaceholderAndBlankTextAreNotEditable() {
        assertNull(ChatHistorySelection.editableDraft("(Audio query)"))
        assertNull(ChatHistorySelection.editableDraft("   "))
    }

    @Test fun selectedHistoryTextUsesTheDraftLengthBound() {
        val selected = ChatHistorySelection.editableDraft("x".repeat(ChatDraftPolicy.MAX_LENGTH + 10))
        assertEquals(ChatDraftPolicy.MAX_LENGTH, selected?.length)
    }
}
