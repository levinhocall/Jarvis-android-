package com.jarvis.assistant.ui.chat

internal object ChatHistorySelection {
    fun editableDraft(userTranscript: String): String? {
        val normalized = ChatDraftPolicy.normalize(userTranscript)
        return normalized.takeUnless { it.isBlank() || it == "(Audio query)" }
    }
}
