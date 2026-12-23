package com.jarvis.assistant.data.repository

import com.jarvis.assistant.data.model.ChatTurn

internal object ChatHistoryMutation {
    fun removeById(turns: List<ChatTurn>, id: String): List<ChatTurn> {
        if (id.isBlank()) return turns
        val index = turns.indexOfFirst { it.id == id }
        if (index < 0) return turns
        return turns.toMutableList().apply { removeAt(index) }
    }
}
