package com.jarvis.assistant.ui.home

internal enum class LiveErrorAction {
    API_SETTINGS,
    ACCESSIBILITY_SETTINGS,
    PERMISSIONS,
    RETRY
}

internal object LiveErrorActionPolicy {
    fun actionFor(errorCode: String?): LiveErrorAction = when (errorCode) {
        "API_KEY_INVALID", "API_KEY_MISSING", "QUOTA_EXCEEDED" -> LiveErrorAction.API_SETTINGS
        "ACCESSIBILITY_DISABLED" -> LiveErrorAction.ACCESSIBILITY_SETTINGS
        "PERMISSIONS_MISSING" -> LiveErrorAction.PERMISSIONS
        else -> LiveErrorAction.RETRY
    }
}
