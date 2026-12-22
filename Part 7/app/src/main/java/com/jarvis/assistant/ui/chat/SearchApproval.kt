package com.jarvis.assistant.ui.chat

/** Bound to one visible prompt, one unchanged draft and one execution generation. */
internal class SearchApproval(
    private val draft: String,
    private val generation: Long,
    private val openedAt: Long
) {
    private var open = true

    @Synchronized fun invalidate() { open = false }

    @Synchronized
    fun consume(value: String, current: Long, now: Long, visible: Boolean): Boolean {
        if (!open) return false
        open = false
        return visible && value == draft && generation == current && now >= openedAt &&
            now - openedAt in 0L until 30_000L
    }
}
