package com.jarvis.assistant.network

import com.jarvis.assistant.data.model.GeminiConstants
import org.junit.Assert.*
import org.junit.Test

class GeminiModelPolicyTest {
    @Test fun supportedLiveChoicesStaySelected() {
        for (model in listOf(GeminiConstants.MODEL_3_1_FLASH, GeminiConstants.MODEL_3_8_LIVE)) {
            val result = GeminiModelPolicy.resolve(model)
            assertEquals(model, result.effective)
            assertFalse(result.usedFallback)
            assertNull(result.fallbackReason)
        }
    }

    @Test fun agentModelGetsAnExplicitLiveCompatibilityFallback() {
        val result = GeminiModelPolicy.resolve(GeminiConstants.MODEL_3_1_FLASH_AGENT)
        assertEquals(GeminiConstants.DEFAULT_MODEL, result.effective)
        assertTrue(result.usedFallback)
        assertTrue(result.fallbackReason!!.contains("not a Live"))
    }

    @Test fun blankAndUnknownValuesFailClosedToThePinnedDefault() {
        for (model in listOf("", " ", "models/removed-preview", "models/gemini-2.5-old")) {
            val result = GeminiModelPolicy.resolve(model)
            assertEquals(GeminiConstants.DEFAULT_MODEL, result.effective)
            assertTrue(result.fallbackReason!!.isNotBlank())
        }
    }
}
