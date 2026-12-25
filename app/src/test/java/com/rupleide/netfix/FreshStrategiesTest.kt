package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.FreshStrategies
import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import com.rupleide.netfix.core.dpibypass.StrategyTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreshStrategiesTest {
    private val everything = StrategyTester.YOUTUBE_VIDEO_STRATEGIES + StrategyTester.MORE_USER_STRATEGIES +
        StrategyTester.COMMUNITY_STRATEGIES + StrategyTester.defaultStrategies

    @Test
    fun oldNumbersStayAndNewOnesContinue() {
        assertEquals(74, StrategyTester.defaultStrategies.size)
        assertEquals("Способ 1", StrategyTestManager.getStrategyName(StrategyTester.defaultStrategies.first()))
        assertEquals("Способ 74", StrategyTestManager.getStrategyName(StrategyTester.defaultStrategies.last()))
        assertEquals("Способ 75", StrategyTestManager.getStrategyName(FreshStrategies.LIST.first()))
        assertEquals("Способ 105", StrategyTestManager.getStrategyName(FreshStrategies.LIST.last()))
        assertEquals("Для видео 1", StrategyTestManager.getStrategyName(StrategyTester.YOUTUBE_VIDEO_STRATEGIES.first()))
        assertEquals("От пользователей 1", StrategyTestManager.getStrategyName(StrategyTester.COMMUNITY_STRATEGIES.first()))
    }

    @Test
    fun listIsArrangedWithoutLossesAndRepeats() {
        val list = FreshStrategies.arrange(everything)
        assertEquals(96, list.size)
        assertEquals(list.size, list.toSet().size)
        assertEquals(23, FreshStrategies.REPLACED.size)
        assertEquals(40, FreshStrategies.FIRST.toSet().size)
        assertEquals(FreshStrategies.FIRST, list.take(40))
        assertEquals((everything + FreshStrategies.LIST).toSet() - FreshStrategies.REPLACED, list.toSet())
    }

    @Test
    fun switchedOffGroupsDoNotReturn() {
        val list = FreshStrategies.arrange(StrategyTester.defaultStrategies)
        assertTrue(list.none { it in StrategyTester.YOUTUBE_VIDEO_STRATEGIES || it in StrategyTester.COMMUNITY_STRATEGIES || it in StrategyTester.MORE_USER_STRATEGIES })
    }
}
