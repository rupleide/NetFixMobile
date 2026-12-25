package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.ReachRound
import com.rupleide.netfix.core.dpibypass.ReachVerdict
import com.rupleide.netfix.core.dpibypass.VideoReach
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoReachTest {
    private fun round(vararg servers: Boolean, control: Boolean = true) = ReachRound(control, servers.toList())

    private fun check(expected: ReachVerdict, vararg rounds: ReachRound) = assertEquals(expected, VideoReach.verdict(rounds.toList()))

    @Test
    fun answeringMainServerLeavesHopeForMethods() {
        check(ReachVerdict.Open, round(true, true))
        check(ReachVerdict.Open, round(true, false))
        check(ReachVerdict.Open, round(false, false), round(true, false))
    }

    @Test
    fun backupAloneIsNotEnough() {
        check(ReachVerdict.OnlyBackup, round(false, true))
        check(ReachVerdict.OnlyBackup, round(false, false), round(false, true))
    }

    @Test
    fun oneUnluckyLinkDoesNotCondemnTheNetwork() {
        check(ReachVerdict.SilentOnce, round(false, false))
        check(ReachVerdict.Silent, round(false, false), round(false, false))
    }

    @Test
    fun noVerdictWithoutLinkOrInternet() {
        check(ReachVerdict.Unknown)
        check(ReachVerdict.Unknown, round())
        check(ReachVerdict.Unknown, round(false, false, control = false))
        check(ReachVerdict.Unknown, round(false, false), round(false, false, control = false))
    }
}
