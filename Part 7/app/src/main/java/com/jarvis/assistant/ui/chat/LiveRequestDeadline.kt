package com.jarvis.assistant.ui.chat

internal data class LiveRequestDeadline(
    val baselineTurns: Int,
    val sentAt: Long,
    val originalDraft: String = ""
) {
    enum class State { WAITING, COMPLETED, TIMED_OUT, CANCELLED }

    fun recoverDraft(currentDraft: String): String =
        if (currentDraft.isBlank()) originalDraft else currentDraft

    fun evaluate(now: Long, turns: Int, liveReady: Boolean, stillCurrent: Boolean): State = when {
        !stillCurrent || !liveReady -> State.CANCELLED
        turns > baselineTurns -> State.COMPLETED
        now < sentAt || now - sentAt >= TIMEOUT_MS -> State.TIMED_OUT
        else -> State.WAITING
    }

    companion object { const val TIMEOUT_MS = 20_000L }
}
