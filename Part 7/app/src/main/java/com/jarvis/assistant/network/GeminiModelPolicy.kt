package com.jarvis.assistant.network

import com.jarvis.assistant.data.model.GeminiConstants

data class GeminiModelResolution(
    val requested: String,
    val effective: String,
    val fallbackReason: String? = null
) {
    val usedFallback: Boolean get() = requested != effective
}

object GeminiModelPolicy {
    private val liveModels = setOf(
        GeminiConstants.MODEL_3_1_FLASH,
        GeminiConstants.MODEL_3_8_LIVE
    )

    fun resolve(requested: String): GeminiModelResolution {
        val clean = requested.trim()
        return when {
            clean in liveModels -> GeminiModelResolution(clean, clean)
            clean == GeminiConstants.MODEL_3_1_FLASH_AGENT ->
                GeminiModelResolution(clean, GeminiConstants.DEFAULT_MODEL,
                    "The selected agent model is not a Live audio model.")
            clean.isBlank() -> GeminiModelResolution(clean, GeminiConstants.DEFAULT_MODEL,
                "No Live model was selected.")
            else -> GeminiModelResolution(clean, GeminiConstants.DEFAULT_MODEL,
                "The saved model is not supported by this Live client.")
        }
    }
}
