package com.jarvis.assistant.data.repository

import com.jarvis.assistant.data.model.ChatTurn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class ChatHistoryMutationTest {
    private val first = ChatTurn("one", "पहला सवाल", "first answer", 1L)
    private val second = ChatTurn("two", "second question", "दूसरा जवाब", 2L)

    @Test fun removesOnlyTheSelectedTurnAndKeepsOrder() {
        assertEquals(listOf(second), ChatHistoryMutation.removeById(listOf(first, second), "one"))
        assertEquals(listOf(first), ChatHistoryMutation.removeById(listOf(first, second), "two"))
    }

    @Test fun unknownOrBlankIdLeavesTheSameSnapshotUntouched() {
        val turns = listOf(first, second)
        assertSame(turns, ChatHistoryMutation.removeById(turns, "missing"))
        assertSame(turns, ChatHistoryMutation.removeById(turns, ""))
    }
}
