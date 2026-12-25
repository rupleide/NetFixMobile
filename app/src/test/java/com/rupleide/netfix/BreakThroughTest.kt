package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.BreakCandidate
import com.rupleide.netfix.core.dpibypass.BreakPlan
import com.rupleide.netfix.core.dpibypass.BreakSnapshot
import com.rupleide.netfix.core.dpibypass.VideoReport
import com.rupleide.netfix.core.dpibypass.VideoState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreakThroughTest {
    private val loaded = VideoReport(VideoState.Loaded, steadySeconds = 60)
    private val failed = VideoReport(VideoState.Failed)

    private fun candidate(video: VideoReport?, ok: Int = 5) = BreakCandidate("-o1", ok, 5, 100, video)

    @Test
    fun onlySteadyVideoCountsAsSuccess() {
        assertTrue(candidate(loaded).steady)
        assertFalse(candidate(loaded.copy(steadySeconds = 5)).steady)
        assertFalse(candidate(loaded.copy(steadySeconds = 40, stoppedAtSecond = 40)).steady)
        assertFalse(candidate(loaded, ok = 2).steady)
        assertFalse(candidate(VideoReport(VideoState.Unknown, steadySeconds = 60)).steady)
        assertFalse(candidate(failed).steady)
        assertFalse(candidate(null).steady)
    }

    @Test
    fun keepsOnlyWhatIsBetterThanBefore() {
        assertTrue(BreakPlan.worthKeeping(candidate(loaded), candidate(failed)))
        assertTrue(BreakPlan.worthKeeping(candidate(failed, ok = 4), null))
        assertFalse(BreakPlan.worthKeeping(candidate(failed), candidate(failed)))
        assertFalse(BreakPlan.worthKeeping(candidate(failed, ok = 0), null))
        assertFalse(BreakPlan.worthKeeping(null, null))
        assertEquals(candidate(loaded), BreakPlan.better(candidate(failed), candidate(loaded)))
        assertEquals(candidate(loaded), BreakPlan.better(candidate(loaded), candidate(failed)))
    }

    @Test
    fun steadyMethodWinsEvenWhenOnlyBackupServerWorks() {
        val backup = VideoReport(VideoState.Partial, speedKbps = 182, steadySeconds = 60)
        val steady = BreakCandidate("-d5+s", 5, 6, 517, backup)
        val quicker = BreakCandidate("-d1", 5, 6, 400, backup.copy(speedKbps = 193, steadySeconds = 0))
        assertEquals(steady, BreakPlan.leader(listOf(quicker, steady, candidate(failed))))
        assertTrue(BreakPlan.worthKeeping(steady, candidate(failed)))
        assertTrue(BreakPlan.slowStart(steady).isNotEmpty())
        assertEquals("", BreakPlan.slowStart(candidate(loaded)))
        assertEquals(null, BreakPlan.leader(emptyList()))
    }

    @Test
    fun backupPathNeedsSteadyVideoAndTime() {
        assertTrue(BreakPlan.steadyVideo(loaded))
        assertFalse(BreakPlan.steadyVideo(loaded.copy(steadySeconds = 5)))
        assertFalse(BreakPlan.steadyVideo(failed))
        assertFalse(BreakPlan.steadyVideo(null))
        assertTrue(BreakPlan.backupFits(12 * 60_000L))
        assertFalse(BreakPlan.backupFits(14 * 60_000L))
    }

    @Test
    fun stagesFitIntoFifteenMinutes() {
        val minute = 60_000L
        assertEquals(3 * minute, BreakPlan.scanTime(0, minute))
        assertEquals(0L, BreakPlan.scanTime(1, 8 * minute + 30_000))
        assertEquals(0L, BreakPlan.tuneTime(12 * minute))
        assertTrue(10 * minute + BreakPlan.tuneTime(10 * minute) < BreakPlan.TOTAL_MS)
    }

    @Test
    fun bringsSettingsBackAndLeavesTelegramAlone() {
        val prefs = InMemoryPreferences()
        prefs.edit().putString("byedpi_cmd_args", "-o1").putString("tgproxy_port", "1").putInt("scan_strategy_limit", 15).apply()
        val captured = BreakSnapshot.capture(prefs)
        prefs.edit().putString("byedpi_cmd_args", "-d1").putString("tgproxy_port", "2").putInt("scan_strategy_limit", 60)
            .putString("video_group_wifi", "-s1").putBoolean("service_enabled", true).apply()
        BreakSnapshot.restore(prefs, captured)
        assertEquals("-o1", prefs.getString("byedpi_cmd_args", null))
        assertEquals("2", prefs.getString("tgproxy_port", null))
        assertEquals(15, prefs.getInt("scan_strategy_limit", 0))
        assertFalse(prefs.contains("video_group_wifi"))
        assertFalse(prefs.contains("service_enabled"))
    }
}
