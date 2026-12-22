package com.jarvis.assistant.vision

/** Limits for untrusted image input and read-only text. No links or commands are parsed. */
internal object OcrPreview {
    private const val MAX_SIDE = 2048
    private val privateContact = Regex("""(?i)@|(?:\p{Nd}\D{0,3}){6}|(?:api[_ -]?key|bearer|token|secret|password|passcode|otp|pin|cvv)\b""")
    fun sample(width: Int, height: Int): Int? {
        if (width !in 1..20000 || height !in 1..20000 || width.toLong() * height > 64000000L) return null
        var factor = 1
        while (maxOf(width, height) > MAX_SIDE * factor) factor *= 2
        return factor
    }

    fun format(raw: String): String {
        val lines = raw.take(12000).lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
            .take(41).toList()
        val preview = lines.take(40).joinToString("\n") { line ->
            if (line.length > 512 || privateContact.containsMatchIn(line)) "[hidden]"
            else ScreenPolicy.label(line)
        }
        if (preview.isBlank()) return "No readable text found. Try a clearer crop."
        return if (lines.size > 40 || raw.length > 12000) "$preview\n[Preview shortened]" else preview
    }
}
