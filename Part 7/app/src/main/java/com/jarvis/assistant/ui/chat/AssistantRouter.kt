package com.jarvis.assistant.ui.chat

import com.jarvis.assistant.automation.command.LocalRequest

internal enum class ChatMode {
    AUTO, LOCAL, LIVE;
    fun next() = entries[(ordinal + 1) % entries.size]
}

internal enum class RequestRoute { LOCAL, LIVE, UNAVAILABLE }

internal object AssistantRouter {
    /** Stop is always local. Auto keeps recognized private utilities on the device. */
    fun route(mode: ChatMode, request: LocalRequest, liveReady: Boolean): RequestRoute {
        if (request == LocalRequest.Stop) return RequestRoute.LOCAL
        return when (mode) {
            ChatMode.LOCAL -> RequestRoute.LOCAL
            ChatMode.LIVE -> if (liveReady) RequestRoute.LIVE else RequestRoute.UNAVAILABLE
            ChatMode.AUTO -> when {
                request !is LocalRequest.Unknown -> RequestRoute.LOCAL
                liveReady -> RequestRoute.LIVE
                else -> RequestRoute.UNAVAILABLE
            }
        }
    }
}
