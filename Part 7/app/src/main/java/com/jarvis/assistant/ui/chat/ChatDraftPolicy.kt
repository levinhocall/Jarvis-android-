package com.jarvis.assistant.ui.chat

internal object ChatDraftPolicy {
    const val MAX_LENGTH = 4_000

    fun normalize(value: CharSequence?): String =
        value?.toString()?.take(MAX_LENGTH).orEmpty()
}
