package com.jarvis.assistant.vision

import java.text.Normalizer
import java.util.Locale

internal object LabelGuard {
    val punctuation = Regex("""[^\p{L}\p{N}\p{M}]""")
    data class Candidate(val id: Int, val text: String, val description: String)

    fun canonical(value: String): String =
        Normalizer.normalize(value.take(512), Normalizer.Form.NFC)
            .lowercase(Locale.ROOT).replace(punctuation, "")

    fun permits(candidates: List<Candidate>, requested: String, id: Int?): Boolean {
        val key = canonical(requested)
        if (key.isBlank() || requested.length > 120) return false
        val numbered = id != null && id > 0
        val matches = candidates.filter {
            canonical(it.text) == key || canonical(it.description) == key
        }
        if (matches.size > 1) return false
        if (!numbered) return true
        if (candidates.count { it.id == id } != 1) return false
        return matches.singleOrNull()?.id == id
    }
}
