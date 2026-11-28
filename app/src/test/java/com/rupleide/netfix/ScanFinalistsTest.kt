package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.StrategyTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanFinalistsTest {
    private val strategies = listOf(
        "-d1 -a1",
        "-s1 -a1",
        "-o1 -a1",
        "-q1 -a1",
        "-r1 -a1",
        "-H :googlevideo.com -d5+s -d25+s -An -q5+s -s25+s -a1",
        "-f-1 -a1",
        "-H :redirector.googlevideo.com -r5+s -s50+s -a1 -An -r5+s -a1",
        "-H :googlevideo.com -d5+s -An -d1 -a1"
    )
    private val passed = intArrayOf(26, 26, 25, 24, 22, 18, 17, 16, 0)

    @Test
    fun withoutVideoServersKeepsTopFiveBySites() {
        assertEquals(listOf(0, 1, 2, 3, 4), StrategyTester.pickFinalists(strategies, passed, withVideoServers = false))
    }

    @Test
    fun addsTwoVideoServerStrategiesThatOpenedSomething() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 7), StrategyTester.pickFinalists(strategies, passed, withVideoServers = true))
    }

    @Test
    fun recognisesVideoServerStrategies() {
        assertTrue(StrategyTester.isVideoServerStrategy(strategies[5]))
        assertTrue(StrategyTester.isVideoServerStrategy(strategies[7]))
        assertFalse(StrategyTester.isVideoServerStrategy("-d1 --keep-timeout-suffix googlevideo.com"))
    }
}
