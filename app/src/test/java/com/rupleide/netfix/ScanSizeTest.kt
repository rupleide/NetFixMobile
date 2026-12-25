package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.dpibypass.ScanSize
import com.rupleide.netfix.core.dpibypass.StrategyTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanSizeTest {
    @Test
    fun choicesEndWithEverything() {
        assertEquals(listOf(10, 15, 24, 40, 60, 88), ScanSize.choices(88))
        assertEquals(listOf(10, 12), ScanSize.choices(12))
    }

    @Test
    fun smallerScanDoesLessWork() {
        val sizes = ScanSize.choices(88).map { ScanSize(it, 88) }
        assertEquals(listOf(3, 3, 5, 5, 5, 5), sizes.map { it.finalists })
        assertEquals(listOf(4, 4, 6, 6, 10, 10), sizes.map { it.candidates })
        assertEquals(listOf(20, 20, 30, 30, 60, 60), sizes.map { it.steadySeconds })
        assertTrue(sizes.zipWithNext().all { (a, b) -> a.minutes(2_600) <= b.minutes(2_600) })
        assertTrue(ScanSize(88, 88).all)
    }

    @Test
    fun knownGoodStrategiesGoFirstButLeaveRoomForNew() {
        val strategies = (1..30).map { "-o$it -a1" }
        val picked = ScanSize.pick(strategies, listOf("-o20 -a1", "-x1", "-o20 -a1", "-o25 -a1"), 10)
        assertEquals(10, picked.size)
        assertEquals(listOf("-o20 -a1", "-o25 -a1", "-o1 -a1"), picked.take(3))
        val crowded = ScanSize.pick(strategies, strategies.reversed(), 10)
        assertEquals(strategies.take(5), crowded.drop(5))
        assertEquals(strategies.toSet(), ScanSize.pick(strategies, listOf("-o20 -a1"), 30).toSet())
    }

    @Test
    fun deadSitesDoNotHoldTheCheck() {
        assertEquals(6_000L, ScanSize.giveUpAfter(listOf(300L), 13, 6_000))
        assertEquals(2_000L, ScanSize.giveUpAfter(List(9) { 300L }, 13, 6_000))
        assertEquals(4_800L, ScanSize.giveUpAfter(List(9) { 1_200L }, 13, 6_000))
        assertEquals(2_850L, ScanSize.giveUpAfter(List(8) { 400L } + 1_900L, 13, 6_000))
        assertEquals(6_000L, ScanSize.giveUpAfter(List(9) { 4_000L }, 13, 6_000))
    }

    @Test
    fun everyRealStrategyFitsTheFullScan() {
        assertEquals("1.0.8", CompatFeature.ScanSize.sinceVersion)
        assertTrue(ScanSize.choices(StrategyTester.defaultStrategies.size).last() == StrategyTester.defaultStrategies.size)
    }
}
