package com.jarvis.assistant.ui.chat

import com.jarvis.assistant.automation.command.LocalRequest
import org.junit.Assert.assertEquals
import org.junit.Test

class AssistantRouterTest {
    @Test fun stopNeverDependsOnNetworkOrSelectedMode() {
        for (mode in ChatMode.entries) for (live in listOf(false, true)) {
            assertEquals(RequestRoute.LOCAL, AssistantRouter.route(mode, LocalRequest.Stop, live))
        }
    }

    @Test fun autoKeepsRecognizedEnglishHindiAndHinglishUtilitiesLocal() {
        val samples = listOf(
            "status", "कितने बजे हैं", "wifi settings kholo",
            "ब्लूटूथ सेटिंग्स खोलो", "YouTube pe Ghost Builds search karo"
        )
        for (sample in samples) {
            val request = LocalRequest.parse(sample)
            assertEquals(RequestRoute.LOCAL, AssistantRouter.route(ChatMode.AUTO, request, true))
            assertEquals(RequestRoute.LOCAL, AssistantRouter.route(ChatMode.AUTO, request, false))
        }
    }

    @Test fun autoUsesLiveOnlyForOpenQuestionsAndKeepsDraftOffline() {
        val openQuestion = LocalRequest.parse("explain quantum computing")
        assertEquals(RequestRoute.LIVE, AssistantRouter.route(ChatMode.AUTO, openQuestion, true))
        assertEquals(RequestRoute.UNAVAILABLE, AssistantRouter.route(ChatMode.AUTO, openQuestion, false))
    }

    @Test fun explicitModesArePredictable() {
        val unknown = LocalRequest.Unknown
        assertEquals(RequestRoute.LOCAL, AssistantRouter.route(ChatMode.LOCAL, unknown, false))
        assertEquals(RequestRoute.UNAVAILABLE, AssistantRouter.route(ChatMode.LIVE, unknown, false))
        assertEquals(RequestRoute.LIVE, AssistantRouter.route(ChatMode.LIVE, unknown, true))
        assertEquals(ChatMode.LOCAL, ChatMode.AUTO.next())
        assertEquals(ChatMode.LIVE, ChatMode.LOCAL.next())
        assertEquals(ChatMode.AUTO, ChatMode.LIVE.next())
    }
}
