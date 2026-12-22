package com.jarvis.assistant.util

/** Only event codes and wall-clock timestamps are persisted. Order follows callbacks. */
internal object ConnectionHistory {
    enum class Event(val label: String) {
        BIND("Service connected"),
        UNBIND("Service disconnected"),
        GAP("App restarted after the last connection with no recorded disconnect"),
        WAIT("Enabled, awaiting connection"),
        OFF("Switch observed off"),
        UNKNOWN("Could not check Android settings")
    }

    data class Entry(val time: Long, val event: Event)

    fun decode(value: String): List<Entry> = value.takeLast(512).split('|').mapNotNull { item ->
        val epoch = item.substringBefore(':').toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        val code = item.substringAfter(':', "")
        val event = Event.values().firstOrNull { it.name == code } ?: return@mapNotNull null
        Entry(epoch, event)
    }.takeLast(8)

    fun append(value: String, event: Event, now: Long): String {
        val rows = decode(value)
        val next = if (now <= 0 || rows.lastOrNull()?.event == event) rows
            else rows + Entry(now, event)
        return next.takeLast(8).joinToString("|") { it.time.toString() + ":" + it.event.name }
    }

    fun sample(value: String, bound: Long, unbound: Long, processStart: Long,
               status: AccessibilityStatus, now: Long): String {
        var log = value
        val prior = decode(value)
        val mostRecent = prior.lastOrNull()?.time ?: 0
        val events = listOf(Entry(bound, Event.BIND), Entry(unbound, Event.UNBIND))
        for (entry in events.sortedBy { it.time }) {
            if (entry.time > mostRecent && entry.time <= now) log = append(log, entry.event, entry.time)
        }
        if (bound > unbound && processStart > bound && processStart <= now && processStart > mostRecent &&
            status != AccessibilityStatus.CONNECTED) log = append(log, Event.GAP, processStart)
        val event = when (status) {
            AccessibilityStatus.OFF -> Event.OFF
            AccessibilityStatus.WAITING -> Event.WAIT
            AccessibilityStatus.UNKNOWN -> Event.UNKNOWN
            AccessibilityStatus.CONNECTED -> Event.BIND
        }
        return append(log, event, now)
    }
}
