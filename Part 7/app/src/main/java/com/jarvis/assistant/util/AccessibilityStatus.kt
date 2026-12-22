package com.jarvis.assistant.util

enum class AccessibilityStatus {
    OFF, WAITING, CONNECTED, UNKNOWN;

    companion object {
        fun resolve(bound: Boolean, selected: Boolean?, listed: Boolean?) = when {
            bound -> CONNECTED
            selected == true || listed == true -> WAITING
            selected == false -> OFF
            else -> UNKNOWN
        }
    }
}
