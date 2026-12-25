package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.BypassStopLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BypassStopLogTest {

    @Test
    fun keepsOnlyLastFiveStops() {
        val prefs = InMemoryPreferences()
        repeat(7) { BypassStopLog.stopped(prefs, "причина $it", 1_000L * it) }
        val entries = BypassStopLog.entries(prefs)
        assertEquals(5, entries.size)
        assertTrue(entries.first().contains("причина 2"))
        assertTrue(entries.last().contains("причина 6"))
    }

    @Test
    fun multilineReasonStaysOneEntryAndStartIsMentionedOnce() {
        val prefs = InMemoryPreferences()
        BypassStopLog.started(prefs, 1_000L)
        BypassStopLog.stopped(prefs, "ошибка\nподробности", 2_000L)
        BypassStopLog.stopped(prefs, "снова", 3_000L)
        val entries = BypassStopLog.entries(prefs)
        assertEquals(2, entries.size)
        assertTrue(entries[0].contains("включён был"))
        assertFalse(entries[1].contains("включён был"))
    }
}
