package com.jarvis.assistant.automation.command

import java.text.Normalizer
import java.util.Locale

/** Narrow offline command set. A chat sentence or a displayed label is never an action. */
sealed interface LocalRequest {
    data object Stop : LocalRequest
    data object Help : LocalRequest
    data object Connection : LocalRequest
    data object Wifi : LocalRequest
    data object Bluetooth : LocalRequest
    data object Clock : LocalRequest
    data object MissingTopic : LocalRequest
    data object Unknown : LocalRequest
    data class Search(val topic: String) : LocalRequest

    companion object {
        private val space = Regex("[\\s\\p{Zs}]+")
        private val prefix = Regex("^(?:(?:hey |hi |ok |hello )?jarvis|(?:हे )?जार्विस)(?:, *| +)", RegexOption.IGNORE_CASE)
        private val stops = setOf(
            "stop", "cancel", "stop now", "please stop", "stop jarvis", "stop task", "stop the task",
            "stop automation", "cancel task", "cancel the task", "cancel automation", "abort", "emergency stop",
            "ruko", "ruk ja", "ruk jao", "bas karo", "thahar", "hold on", "band karo", "sab band karo",
            "task rok do", "task cancel karo", "रुको", "रुक जाओ", "बस करो", "काम रोक दो", "रोक दो"
        )
        private val searches = listOf(
            Regex("^search youtube for (.+)$", RegexOption.IGNORE_CASE),
            Regex("^search (.+) on youtube$", RegexOption.IGNORE_CASE),
            Regex("^youtube (?:pe|par|mein) (.+) (?:search karo|search kar do|dhundo|dhoondo|khojo)$", RegexOption.IGNORE_CASE),
            Regex("^(?:यूट्यूब|youtube) (?:पर|पे) (.+) (?:खोजो|सर्च करो)$", RegexOption.IGNORE_CASE)
        )

        fun parse(raw: String): LocalRequest {
            if (raw.length > 512 || raw.trim().any { it.isISOControl() }) return Unknown
            val original = Normalizer.normalize(raw, Normalizer.Form.NFC)
                .trim().replace(space, " ").replaceFirst(prefix, "").trimEnd('.', '?', '!', '।', ' ')
            val value = original.lowercase(Locale.ROOT)
            return when (value) {
                in stops -> Stop
                "help", "commands", "madad", "मदद" -> Help
                "accessibility", "accessibility status", "connection status", "status", "स्टेटस" -> Connection
                "time", "what time is it", "time kya hai", "कितने बजे हैं" -> Clock
                "open wifi settings", "open wi-fi settings", "wifi settings kholo", "wi-fi settings kholo",
                "वाईफाई सेटिंग्स खोलो", "वाई-फाई सेटिंग्स खोलो" -> Wifi
                "open bluetooth settings", "bluetooth settings kholo", "ब्लूटूथ सेटिंग्स खोलो" -> Bluetooth
                "search youtube for", "youtube pe search karo", "youtube par search karo", "यूट्यूब पर खोजो" -> MissingTopic
                else -> {
                    val query = searches.firstNotNullOfOrNull { it.matchEntire(original)?.groupValues?.get(1) }
                    when {
                        query == null -> Unknown
                        query.isBlank() -> MissingTopic
                        query.length > 200 || query.endsWith(" mat", ignoreCase = true) -> Unknown
                        else -> Search(query)
                    }
                }
            }
        }
    }
}
