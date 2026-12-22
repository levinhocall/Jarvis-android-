package com.jarvis.assistant.util

import android.content.Context

internal object AccessibilityHistory {
    private const val KEY = "connection_events"
    private fun prefs(context: Context) =
        context.getSharedPreferences("accessibility_health", Context.MODE_PRIVATE)

    // The Permissions page samples existing service timestamps. No background monitor.
    fun observe(context: Context, status: AccessibilityStatus) {
        runCatching {
            val preferences = prefs(context)
            val old = preferences.getString(KEY, "").orEmpty()
            val now = System.currentTimeMillis()
            val started = if (android.os.Build.VERSION.SDK_INT >= 24)
                now - (android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime()) else 0L
            val next = ConnectionHistory.sample(old, preferences.getLong("bound", 0),
                preferences.getLong("unbound", 0), started, status, now)
            if (next != old) preferences.edit().putString(KEY, next).apply()
        }
    }

    fun summary(context: Context): String = runCatching {
        val format = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.MEDIUM)
        val entries = ConnectionHistory.decode(prefs(context).getString(KEY, "").orEmpty())
        if (entries.isEmpty()) "" else entries.asReversed().joinToString(
            separator = "\n", prefix = "\n\nRecent changes on this phone\n"
        ) { format.format(java.util.Date(it.time)) + "  " + it.event.label }
    }.getOrDefault("")
}
