package com.jarvis.assistant.util

import com.jarvis.assistant.util.ConnectionHistory.Event
import org.junit.Assert.assertEquals
import org.junit.Test

class ConnectionHistoryTest {
    @Test fun uncleanProcessExitLeavesOneGapWithoutClaimingSwitchOff() {
        val open = ConnectionHistory.append("", Event.BIND, 10)
        val gap = ConnectionHistory.sample(open, 10, 0, 20, AccessibilityStatus.WAITING, 25)
        assertEquals("10:BIND|20:GAP|25:WAIT", gap)
        assertEquals(gap, ConnectionHistory.sample(gap, 10, 0, 20, AccessibilityStatus.WAITING, 30))
        assertEquals("10:BIND|20:GAP|25:WAIT", ConnectionHistory.append(gap, Event.WAIT, 40))
    }

    @Test fun orderlyDisconnectAndRecheckPreserveTimes() {
        val closed = "10:BIND|20:UNBIND"
        assertEquals("10:BIND|20:UNBIND|40:OFF", ConnectionHistory.sample("", 10, 20, 30, AccessibilityStatus.OFF, 40))
        val off = ConnectionHistory.append(closed, Event.OFF, 40)
        assertEquals(off, ConnectionHistory.append(off, Event.OFF, 55))
        assertEquals("10:BIND|20:UNBIND|40:OFF", off)
    }

    @Test fun invalidInputAndClockChangesDoNotPolluteHistory() {
        val dirty = "0:BIND|3:private|bad:WAIT|12:UNKNOWN|100:OFF|other"
        assertEquals("12:UNKNOWN|100:OFF|90:BIND", ConnectionHistory.append(dirty, Event.BIND, 90))
    }

    @Test fun retentionBoundAppliesAcrossRepeatedReconnects() {
        val log = (1..20).fold("") { history, i ->
            val event = if (i % 2 == 0) Event.UNBIND else Event.BIND
            ConnectionHistory.append(history, event, i.toLong())
        }
        assertEquals((13L..20L).toList(), ConnectionHistory.decode(log).map { it.time })
    }
}
