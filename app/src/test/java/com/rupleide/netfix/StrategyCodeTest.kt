package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.FreshStrategies
import com.rupleide.netfix.core.dpibypass.StrategyCode
import com.rupleide.netfix.core.dpibypass.StrategyTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrategyCodeTest {
    private val strategies = FreshStrategies.EVERY.distinct()

    @Test
    fun everyBuiltInStrategyHasItsOwnCode() {
        val codes = strategies.map { StrategyCode.codeOf(it) }
        assertFalse(codes.contains(null))
        assertEquals(strategies.size, codes.toSet().size)
    }

    @Test
    fun codeLeadsBackToTheSameStrategy() {
        strategies.forEach { assertEquals(it, StrategyCode.strategyFor(StrategyCode.codeOf(it)!!)) }
    }

    @Test
    fun runnableCommandGivesTheSameCode() {
        strategies.forEach { assertEquals(StrategyCode.codeOf(it), StrategyCode.codeOf(StrategyTester.buildRunnableCommand(it))) }
    }

    @Test
    fun codeSurvivesCarelessTyping() {
        val strategy = strategies.first()
        val code = StrategyCode.codeOf(strategy)!!
        assertEquals(strategy, StrategyCode.strategyFor(" ${code.lowercase()} "))
        assertEquals(strategy, StrategyCode.strategyFor(code.replace("-", " ")))
        assertEquals(strategy, StrategyCode.strategyFor(code.replace("-", "")))
        assertEquals(strategy, StrategyCode.strategyFor(code.replace("-", "\u2014")))
    }

    @Test
    fun ownStrategyHasNoCode() {
        assertNull(StrategyCode.codeOf("-o7 -d9 -a1"))
    }

    @Test
    fun unknownCodeIsRecognisedButHasNoStrategy() {
        assertTrue(StrategyCode.looksLikeCode("NF-000000"))
        assertNull(StrategyCode.strategyFor("NF-000000"))
        assertFalse(StrategyCode.looksLikeCode("-o1 -d1"))
        assertFalse(StrategyCode.looksLikeCode("NF-12"))
    }
}
