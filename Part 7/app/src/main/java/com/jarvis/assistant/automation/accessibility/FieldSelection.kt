package com.jarvis.assistant.automation.accessibility

/** Candidates are ephemeral. Never keep user input or a node beyond the current inspection. */
internal object FieldSelection {
    data class Field(val pkg: String, val window: Int, val id: String,
                     val left: Int, val top: Int, val right: Int, val bottom: Int) {
        fun contains(x: Int, y: Int) = x in left until right && y in top until bottom
    }

    fun <T> unique(matches: List<Pair<Field, T>>, complete: Boolean, previous: Field? = null): Pair<Field, T>? {
        if (!complete) return null
        return matches.singleOrNull()?.takeIf { previous == null || it.first == previous }
    }

    fun exact(actual: CharSequence?, requested: String): Boolean {
        if (requested.isBlank() || actual == null) return false
        return actual.toString().replace("\r\n", "\n") == requested.replace("\r\n", "\n")
    }
}
