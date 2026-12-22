package com.jarvis.assistant.ui.chat

/** The only verifiable claim here is an expected system app appearing in a new window. */
internal data class SettingsHandoff(
    val expectedPackage: String,
    val label: String,
    val previousRevision: Long,
    val generation: Long,
    val startedAt: Long
) {
    enum class Result { WAIT, OBSERVED, EXPIRED, INVALIDATED }

    fun evaluate(
        active: Boolean,
        currentGeneration: Long,
        now: Long,
        revision: Long,
        packageName: String,
        windowChanged: Boolean
    ): Result = when {
        !active || generation != currentGeneration -> Result.INVALIDATED
        now < startedAt || now - startedAt >= TIMEOUT -> Result.EXPIRED
        !windowChanged || revision <= previousRevision -> Result.WAIT
        expectedPackage.isBlank() || packageName != expectedPackage -> Result.WAIT
        else -> Result.OBSERVED
    }

    fun receipt(result: Result): String = when (result) {
        Result.OBSERVED -> "Android Settings appeared after your $label request. Switch state not checked."
        Result.WAIT -> "Requested $label settings. Waiting for Android."
        Result.EXPIRED -> "$label settings requested. Could not confirm the window. No automatic retry."
        Result.INVALIDATED -> "$label check stopped. No automatic retry."
    }

    companion object { const val TIMEOUT = 5000L }
}
