package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.dpibypass.SiteArgs
import com.rupleide.netfix.core.dpibypass.SiteList
import com.rupleide.netfix.core.dpibypass.SiteMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteListTest {
    private val start = listOf("ciadpi", "--ip", "127.0.0.1", "--port", "1080")
    private val passthrough = listOf("-K", "t", "-H", ":chatgpt.com", "-An")
    private val video = listOf("-H", ":googlevideo.com", "-An")

    private fun args(command: String) = start + command.split(' ')

    @Test
    fun cleansAddresses() {
        assertEquals("vc.ru", SiteList.domainOf("https://www.VC.ru/news?id=1#top"))
        assertEquals("vc.ru", SiteList.domainOf("*.vc.ru."))
        assertEquals("mega.nz", SiteList.domainOf("mega.nz:443"))
        assertEquals("www.ru", SiteList.domainOf("www.ru"))
        assertEquals("xn--e1afmkfd.xn--p1ai", SiteList.domainOf("Пример.рф"))
    }

    @Test
    fun rejectsEverythingThatIsNotADomain() {
        listOf(
            "localhost", "127.0.0.1", "[::1]", "-H", "--ip", "-An", ":vc.ru", "vc.ru:abc", "a..ru", "-vc.ru", "vc-.ru", "a_b.ru",
            "user@vc.ru", "vc.ru\\x20", "'vc.ru'", "\"vc.ru\"", "{list:a}.ru", "a".repeat(64) + ".ru", ("a".repeat(60) + ".").repeat(5) + "ru", ""
        ).forEach { assertNull(it, SiteList.domainOf(it)) }
    }

    @Test
    fun parsesListsAndLimitsTheirSize() {
        val input = SiteList.parse("vc.ru, https://vc.ru/a\nmega.nz;--port 1")
        assertEquals(listOf("vc.ru", "mega.nz"), input.accepted)
        assertEquals(listOf("--port", "1"), input.rejected)
        val many = SiteList.parse((1..SiteList.MAX_SITES + 5).joinToString(" ") { "site$it.ru" })
        assertEquals(SiteList.MAX_SITES, many.accepted.size)
        assertEquals(5, many.rejected.size)
    }

    @Test
    fun emptyListKeepsTheOldArguments() {
        val strategy = args("-Kt -d1 -An -Ku -a6 -An")
        SiteMode.entries.forEach { mode ->
            val plan = SiteArgs.build(mode, emptyList(), strategy)
            assertEquals(strategy, plan.strategy)
            assertEquals(passthrough + video, plan.leadingArgs(passthrough, video))
        }
    }

    @Test
    fun switchedOffFeatureKeepsTheOldArguments() {
        val prefs = InMemoryPreferences()
        CompatibilityManager.adoptLatestForFreshInstall(prefs)
        SiteList.save(prefs, listOf("vc.ru"), SiteMode.Only)
        val strategy = args("-d1 -An")
        assertFalse(SiteList.plan(prefs, strategy).strategy == strategy)
        CompatibilityManager.setFeature(prefs, CompatFeature.SiteList, false)
        assertEquals(SiteArgs.unchanged(strategy), SiteList.plan(prefs, strategy))
    }

    @Test
    fun storedListIsCheckedAgain() {
        val prefs = InMemoryPreferences()
        prefs.edit().putString(SiteList.KEY, "vc.ru\n--port\n9999").putString(SiteList.MODE_KEY, "strange").apply()
        assertEquals(listOf("vc.ru"), SiteList.sites(prefs))
        assertEquals(SiteMode.Skip, SiteList.mode(prefs))
    }

    @Test
    fun skippedSitesGoFirstAndLeaveTheStrategyAlone() {
        val strategy = args("-d1 -An -Ku -a6 -An")
        val plan = SiteArgs.build(SiteMode.Skip, listOf("vc.ru", "mega.nz"), strategy)
        assertEquals(strategy, plan.strategy)
        assertEquals(
            listOf("-Kt,h", "-H", ":vc.ru mega.nz", "-An", "-Kt,h", "-H", ":vc.ru mega.nz", "-u", "60", "-An") + passthrough + video,
            plan.leadingArgs(passthrough, video)
        )
    }

    @Test
    fun onlyModeLimitsEveryGroupAndLeavesUdpUntouched() {
        val plan = SiteArgs.build(SiteMode.Only, listOf("mega.nz"), args("-Kt -d1 -s1+s -At,r,s -o1 -An -Ku -a6 -An"))
        assertEquals(
            start + listOf(
                "-Kt", "-d1", "-s1+s", "-H", ":mega.nz",
                "-At,r,s", "-o1", "-Kt,h", "-H", ":mega.nz",
                "-An", "-Ku",
                "-An", "-Kt,h", "-H", ":mega.nz",
                "-An", "-u", "60"
            ),
            plan.strategy
        )
        assertEquals(emptyList<String>(), plan.leadingArgs(passthrough, video))
    }

    @Test
    fun onlyModeKeepsVideoHelpWhenYoutubeIsListed() {
        val plan = SiteArgs.build(SiteMode.Only, listOf("youtube.com"), args("-d1"))
        assertEquals(video, plan.leadingArgs(passthrough, video))
        assertTrue(plan.strategy.any { it.startsWith(":youtube.com ") && "googlevideo.com" in it })
    }

    @Test
    fun onlyModeRespectsHostsOfTheStrategy() {
        val plan = SiteArgs.build(SiteMode.Only, listOf("mega.nz", "a.discord.com"), args("-H :discord.com -d1 -An -H :x.com -s1"))
        assertEquals(
            start + listOf("-d1", "-Kt,h", "-H", ":a.discord.com", "-An", "-s1", "-Kt,h", "-H", ":none.invalid", "-An", "-u", "60"),
            plan.strategy
        )
    }

    @Test
    fun addModeExtendsOnlyStrategiesWithTheirOwnHosts() {
        val open = args("-H :discord.com -s1 -An -d1")
        assertEquals(open, SiteArgs.build(SiteMode.Add, listOf("mega.nz"), open).strategy)

        val plan = SiteArgs.build(SiteMode.Add, listOf("mega.nz"), args("-H :discord.com -d1 -An -Ku -a6 -An"))
        assertEquals(args("-H :discord.com -d1") + listOf("-H", ":mega.nz") + "-An -Ku -a6 -An".split(' '), plan.strategy)
        assertEquals(passthrough + video, plan.leadingArgs(passthrough, video))
    }

    @Test
    fun unknownArgumentsAreLeftAlone() {
        val strategy = args("--something 1 -d1")
        val plan = SiteArgs.build(SiteMode.Only, listOf("mega.nz"), strategy)
        assertTrue(plan.unsupported)
        assertEquals(strategy, plan.strategy)
        assertEquals(passthrough + video, plan.leadingArgs(passthrough, video))
    }

    @Test
    fun longOptionsWorkLikeShortOnes() {
        val plan = SiteArgs.build(SiteMode.Only, listOf("mega.nz"), args("--proto=u --udp-fake 6 --auto=none --disorder 1"))
        assertEquals(
            start + listOf("--proto=u", "--auto=none", "--disorder", "1", "-Kt,h", "-H", ":mega.nz", "-An", "-u", "60"),
            plan.strategy
        )
    }
}
