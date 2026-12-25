package com.rupleide.netfix

import com.rupleide.netfix.core.dnscheck.DnsCheckResult
import com.rupleide.netfix.core.dpibypass.StrategyTester
import com.rupleide.netfix.core.help.HelpFacts
import com.rupleide.netfix.core.help.HelpFix
import com.rupleide.netfix.core.help.HelpPlanner
import com.rupleide.netfix.core.help.HelpSymptom
import com.rupleide.netfix.core.help.HostVerdict
import com.rupleide.netfix.ui.components.BypassGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage2FixesTest {

    @Test
    fun brokenDownloadWithoutLengthFailsOnlyInStrictMode() {
        assertFalse(StrategyTester.isBodyComplete(-1, 9_000, readFailed = true, strict = true))
        assertTrue(StrategyTester.isBodyComplete(-1, 9_000, readFailed = true, strict = false))
        assertTrue(StrategyTester.isBodyComplete(-1, 9_000, readFailed = false, strict = true))
        assertTrue(StrategyTester.isBodyComplete(0, 0, readFailed = false, strict = true))
    }

    @Test
    fun knownLengthIsCheckedTheSameWayInBothModes() {
        listOf(true, false).forEach { strict ->
            assertTrue(StrategyTester.isBodyComplete(100, 100, readFailed = false, strict = strict))
            assertFalse(StrategyTester.isBodyComplete(100, 40, readFailed = true, strict = strict))
        }
    }

    @Test
    fun dnsMessagesSeparateUncheckedSilentAndClosed() {
        val unchecked = DnsCheckResult(null, -1, emptyMap(), "Сейчас идёт подбор способа, проверьте позже")
        val silent = DnsCheckResult("1.1.1.1", -1, mapOf("www.youtube.com" to HostVerdict.Blocked), "DNS не отвечает")
        val closed = DnsCheckResult("1.1.1.1", 20, mapOf("www.youtube.com" to HostVerdict.Blocked))
        assertFalse(HelpPlanner.dnsWasChecked(emptyList()))
        assertFalse(HelpPlanner.dnsWasChecked(listOf(unchecked)))
        assertTrue(HelpPlanner.dnsWasChecked(listOf(unchecked, silent)))
        assertTrue(HelpPlanner.noWorkingDnsMessage(listOf(unchecked)).startsWith("Проверить DNS не получилось. Сейчас идёт"))
        assertEquals("Ни один DNS не ответил через NetFix", HelpPlanner.noWorkingDnsMessage(listOf(silent)))
        assertTrue(HelpPlanner.noWorkingDnsMessage(listOf(silent, closed)).startsWith("DNS отвечают"))
    }

    @Test
    fun ownPortIsNotBlamedOnAnotherApp() {
        val foreign = HelpFacts(freePortOn = true, dpiPortBusy = true)
        val own = foreign.copy(dpiPortHeldByNetFix = true)
        assertTrue(HelpFix.FreePortOn in HelpPlanner.fixes(HelpSymptom.WontStart, foreign))
        assertFalse(HelpFix.FreePortOn in HelpPlanner.fixes(HelpSymptom.WontStart, own))
    }

    @Test
    fun guardNamesWhatIsRunning() {
        assertTrue(BypassGuard.messageFor(bypassRunning = false, telegramRunning = true).startsWith("Обход выключен, но работает прокси Telegram"))
        assertFalse(BypassGuard.messageFor(bypassRunning = true, telegramRunning = false).contains("Telegram"))
        assertTrue(BypassGuard.messageFor(bypassRunning = true, telegramRunning = true).contains("обход и прокси Telegram"))
    }
}
