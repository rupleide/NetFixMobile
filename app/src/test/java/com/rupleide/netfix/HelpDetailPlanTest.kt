package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.AppListMode
import com.rupleide.netfix.core.dpibypass.SiteMode
import com.rupleide.netfix.core.help.HelpDetail
import com.rupleide.netfix.core.help.HelpFacts
import com.rupleide.netfix.core.help.HelpFix
import com.rupleide.netfix.core.help.HelpLevel
import com.rupleide.netfix.core.help.HelpPlanner
import com.rupleide.netfix.core.help.HelpProbe
import com.rupleide.netfix.core.help.HelpSymptom
import com.rupleide.netfix.core.help.textFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpDetailPlanTest {
    private val nothingOpens = HelpProbe(0, 6, 0, 0, -1)

    @Test
    fun fullCloseComesFirstWhenNothingOpensAndRebootComesLate() {
        val plan = HelpPlanner.fixes(HelpSymptom.YoutubeDown, HelpFacts(currentProbe = nothingOpens, discordCheckOn = false))
        assertEquals(HelpFix.RestartNetFix, plan.first())
        assertEquals(listOf(HelpFix.AdviceRestartDevice, HelpFix.AdviceVpn), plan.takeLast(2))
    }

    @Test
    fun telegramCallsGetOnlyAnHonestAnswer() {
        assertEquals(listOf(HelpFix.AdviceTelegramCalls), HelpPlanner.fixes(HelpSymptom.TelegramApps, HelpFacts(detail = HelpDetail.TelegramCalls, bypassRunning = false)))
    }

    @Test
    fun discordCallsAreExplainedOnlyWhenAskedAbout() {
        assertTrue(HelpFix.AdviceDiscordCalls in HelpPlanner.fixes(HelpSymptom.Discord, HelpFacts(detail = HelpDetail.DiscordCalls)))
        assertFalse(HelpFix.AdviceDiscordCalls in HelpPlanner.fixes(HelpSymptom.Discord, HelpFacts(detail = HelpDetail.DiscordChats)))
    }

    @Test
    fun smartTubeProxyShowsTheRealPort() {
        val facts = HelpFacts(isTv = true, smartTubeInstalled = true, smartTubeInBypass = true, proxyPort = 1087)
        assertTrue(HelpFix.SmartTubeProxy in HelpPlanner.fixes(HelpSymptom.Tv, facts))
        assertTrue("1087" in HelpPlanner.detailFor(HelpFix.SmartTubeProxy, facts)!!)
        assertFalse(HelpFix.SmartTubeProxy in HelpPlanner.fixes(HelpSymptom.Tv, facts.copy(proxyPort = null)))
    }

    @Test
    fun tvPlanNeverTalksAboutThePhone() {
        val facts = HelpFacts(isTv = true, smartTubeInstalled = true, currentProbe = nothingOpens, networkDnsSpoofed = true, proxyPort = 1080)
        HelpPlanner.fixes(HelpSymptom.Tv, facts).filter { it != HelpFix.InstallNoDpiTube }.forEach { fix ->
            val text = (HelpPlanner.detailFor(fix, facts) ?: fix.textFor(null, isTv = true)).lowercase()
            assertFalse(fix.name, "телефон" in text)
            assertFalse(fix.name, "частный dns" in text)
        }
    }

    @Test
    fun excludedAppIsReturnedInAllExceptMode() {
        val facts = HelpFacts(appListMode = AppListMode.AllExceptSelected, youtubeInBypass = false)
        assertEquals(HelpFix.AddAppToBypass, HelpPlanner.fixes(HelpSymptom.YoutubeDown, facts).first())
        val broken = HelpFacts(appListMode = AppListMode.AllExceptSelected, targetPackage = "com.spotify.music", targetInBypass = true)
        val plan = HelpPlanner.fixes(HelpSymptom.BrokeApp, broken)
        assertEquals(HelpFix.RemoveAppFromBypass, plan.first())
        assertFalse(HelpFix.SelectedAppsMode in plan)
    }

    @Test
    fun siteListWithoutYoutubeIsNamedAndFixedFirst() {
        val facts = HelpFacts(youtubeSites = SiteMode.Only)
        listOf(HelpSymptom.YoutubeDown, HelpSymptom.YoutubeSlow, HelpSymptom.YoutubeBrowser, HelpSymptom.Tv).forEach {
            assertTrue(it.name, HelpFix.AllowYoutubeSites in HelpPlanner.fixes(it, facts).take(2))
        }
        assertTrue(HelpPlanner.findings(HelpSymptom.YoutubeDown, facts).any { it.level == HelpLevel.Bad && "нет в списке сайтов" in it.text })
        assertFalse(HelpFix.AllowYoutubeSites in HelpPlanner.fixes(HelpSymptom.Discord, facts))
    }
}
