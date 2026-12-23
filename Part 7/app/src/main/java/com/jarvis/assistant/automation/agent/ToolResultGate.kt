package com.jarvis.assistant.automation.agent

/** Pure gate for callbacks that finish after Stop, replacement, disconnect or session end. */
internal object ToolResultGate {
    fun accepts(
        submitted: Long,
        current: Long,
        hardStopped: Boolean,
        sessionActive: Boolean,
        jobActive: Boolean
    ): Boolean = submitted == current && !hardStopped && sessionActive && jobActive
}
