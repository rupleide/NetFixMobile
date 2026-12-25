package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.dpibypass.SiteMode
import com.rupleide.netfix.core.help.HelpAppHosts
import com.rupleide.netfix.core.help.HelpScore
import com.rupleide.netfix.core.help.HelpSites
import com.rupleide.netfix.core.help.HelpSymptom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpAppHostsTest {
    private val twitch = HelpAppHosts.apps.getValue(HelpAppHosts.TWITCH)

    @Test
    fun googleAppLeadsToGeminiOnlyWhenItDoesNotWork() {
        assertEquals(CompatibilityManager.GEMINI_PACKAGE, HelpAppHosts.targetFor(HelpSymptom.OtherApp, CompatibilityManager.GOOGLE_APP_PACKAGE))
        assertEquals(CompatibilityManager.GOOGLE_APP_PACKAGE, HelpAppHosts.targetFor(HelpSymptom.BrokeApp, CompatibilityManager.GOOGLE_APP_PACKAGE))
    }

    @Test
    fun closedTwitchDiffersFromTwitchWithoutVideo() {
        val noVideo = twitch.all.associateWith { it in twitch.main }
        assertEquals("Twitch открывается, но видеосерверы не отвечают", HelpAppHosts.describe("Twitch", twitch, noVideo))
        assertEquals("Twitch закрыт, не открылся ни один адрес", HelpAppHosts.describe("Twitch", twitch, twitch.all.associateWith { false }))
        assertNull(HelpAppHosts.describe("Twitch", twitch, twitch.all.associateWith { true }))
    }

    @Test
    fun discordNeverClaimsThatCallsWork() {
        assertEquals("Чаты Discord работают, звонки не проверялись", HelpAppHosts.describeDiscord(mapOf("discord.com" to true)))
        assertNull(HelpAppHosts.describeDiscord(mapOf("discord.com" to false)))
    }

    @Test
    fun smartTubeAddressesAreCountedSeparately() {
        assertEquals("YouTube 1 из 2, SmartTube 1 из 1", HelpAppHosts.describeTv(listOf("a", "b"), listOf("c"), mapOf("a" to true, "b" to false, "c" to true)))
    }

    @Test
    fun aiVerdictIsUsedOnlyWhenEverythingAnswered() {
        assertTrue(HelpAppHosts.describeAi(CompatibilityManager.GEMINI_PACKAGE, mapOf("gemini.google.com" to true))!!.startsWith("Gemini отвечает"))
        assertNull(HelpAppHosts.describeAi(CompatibilityManager.GEMINI_PACKAGE, mapOf("gemini.google.com" to false)))
        assertNull(HelpAppHosts.describeAi("com.viber.voip", mapOf("www.viber.com" to true)))
    }

    @Test
    fun youtubeIsAddedToOnlyListAndRemovedFromSkipList() {
        assertEquals(listOf("example.com", "youtube.com"), HelpSites.withYoutube(SiteMode.Only, listOf("example.com")))
        assertEquals(listOf("example.com"), HelpSites.withYoutube(SiteMode.Skip, listOf("youtube.com", "example.com", "googlevideo.com")))
        assertNull(HelpSites.withYoutube(SiteMode.Only, List(100) { "site$it.com" }))
    }

    @Test
    fun siteListExplainsFailedYoutubeInsteadOfTheMethod() {
        val failed = HelpScore(0.0, false, "Через NetFix YouTube не открывается", problem = "Соединение сбросили")
        val explained = HelpSites.explain(failed, SiteMode.Only)
        assertEquals("YouTube нет в списке сайтов, поэтому обход его не трогает", explained.text)
        assertNull(explained.problem)
        assertEquals(failed, HelpSites.explain(failed, null))
    }
}
