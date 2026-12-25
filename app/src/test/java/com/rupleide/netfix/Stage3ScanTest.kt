package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.dpibypass.QuickCutoff
import com.rupleide.netfix.core.dpibypass.BlockKind
import com.rupleide.netfix.core.dpibypass.NetworkKind
import com.rupleide.netfix.core.dpibypass.QualityWatch
import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import com.rupleide.netfix.core.dpibypass.StrategyTestManager.RankedConfig
import com.rupleide.netfix.core.dpibypass.StrategyTester
import com.rupleide.netfix.core.dpibypass.StreamChunkProbe
import com.rupleide.netfix.core.dpibypass.StreamProbeResult
import com.rupleide.netfix.core.dpibypass.VideoProbe
import com.rupleide.netfix.core.dpibypass.VideoReport
import com.rupleide.netfix.core.dpibypass.VideoState
import com.rupleide.netfix.core.dpibypass.checkedAgo
import com.rupleide.netfix.core.dpibypass.replaceVideoHosts
import com.rupleide.netfix.core.dpibypass.strategyForNetwork
import com.rupleide.netfix.core.dpibypass.rememberStrategyForNetwork
import com.rupleide.netfix.core.dpibypass.switchOperatorStrategy
import com.rupleide.netfix.core.help.HelpActions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketException
import java.net.SocketTimeoutException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException

class Stage3ScanTest {
    private val good = StreamProbeResult(true, 100, 800, 131_072, null)
    private val dead = StreamProbeResult(false, -1, 0, 0, "таймаут")
    private val refused = StreamProbeResult.failed("HTTP 403")
    private val loaded = VideoReport(VideoState.Loaded, 800, 100, true)
    private val failed = VideoReport(VideoState.Failed)
    private val unknown = VideoReport(VideoState.Unknown)

    private fun config(name: String, video: VideoReport?, youtube: Int = 6, ms: Long = 100) = RankedConfig(name, youtube, 6, 7, 7, ms, video)

    @Test
    fun videoStateSeparatesBlockedFromRefused() {
        assertEquals(VideoState.Loaded, VideoReport.of(good, null, true).state)
        assertEquals(VideoState.Partial, VideoReport.of(dead, good, true).state)
        assertEquals(VideoState.Failed, VideoReport.of(dead, dead, true).state)
        assertEquals(VideoState.Unknown, VideoReport.of(refused, null, true).state)
        assertNull(unknown.asStream())
        assertEquals(false, failed.asStream()?.loaded)
    }

    @Test
    fun allSitesWithoutVideoIsNotWorking() {
        assertFalse(config("-a", failed).isWorking)
        assertFalse(config("-a", loaded.copy(stoppedAtSecond = 30)).isWorking)
        assertTrue(config("-a", loaded).isWorking)
        assertTrue(config("-a", unknown).isWorking)
        assertTrue(config("-a", null).isWorking)
        assertFalse(config("-a", loaded, youtube = 0).copy(discordOk = 1).isWorking)
    }

    @Test
    fun rankingPutsVideoFirstAndKeepsOldOrderWithoutIt() {
        val list = listOf(config("-failed", failed), config("-stopped", loaded.copy(stoppedAtSecond = 20)), config("-unknown", unknown), config("-loaded", loaded, youtube = 5))
        assertEquals(listOf("-loaded", "-unknown", "-stopped", "-failed"), StrategyTestManager.sortVerified(list, emptySet()).map { it.strategy })
        val old = listOf(config("-slow", null, ms = 300), config("-fast", null, ms = 50), config("-video", null, youtube = 4), config("-less", null, youtube = 5))
        assertEquals(listOf("-video", "-fast", "-slow", "-less"), StrategyTestManager.sortVerified(old, setOf("-video")).map { it.strategy })
        val discordOnly = config("-discord", null, youtube = 0)
        val weak = config("-weak", null, youtube = 1).copy(discordOk = 0)
        assertEquals(listOf("-discord", "-weak"), StrategyTestManager.sortVerified(listOf(weak, discordOnly), emptySet()).map { it.strategy })
    }

    @Test
    fun repeatedMeasureKeepsTheWorseResult() {
        val worse = StrategyTestManager.worseOf(config("-a", loaded), config("-a", loaded.copy(speedKbps = 400), youtube = 4, ms = 250))
        assertEquals(4, worse.youtubeOk)
        assertEquals(250L, worse.averageMs)
        assertEquals(400L, worse.video?.speedKbps)
        assertEquals(VideoState.Failed, loaded.worseOf(failed).state)
        assertEquals(VideoState.Loaded, loaded.worseOf(unknown).state)
        assertEquals(VideoState.Failed, unknown.worseOf(failed).state)
    }

    @Test
    fun helperPrefersStrategyWithVideo() {
        val best = HelpActions.pickBest(listOf(config("-a", failed), config("-b", loaded, youtube = 5)), null, forDiscord = false)
        assertEquals("-b", best?.strategy)
    }

    @Test
    fun steadyWatchReportsWhereItStopped() = runBlocking {
        var calls = 0
        val offsets = mutableListOf<Long>()
        val stopped = VideoProbe.watch("main", "backup", 100L * VideoProbe.STEADY_CHUNK_BYTES, loaded, 60, 1) { _, offset ->
            offsets += offset
            calls += 1
            if (calls <= 2) good else dead
        }
        assertNotNull(stopped.stoppedAtSecond)
        assertEquals(5, calls)
        assertEquals(listOf(0L, 1L, 2L, 2L, 2L).map { it * VideoProbe.STEADY_CHUNK_BYTES }, offsets)
    }

    @Test
    fun steadyWatchSurvivesBackupServerAndRefusal() = runBlocking {
        val viaBackup = VideoProbe.watch("main", "backup", 0, loaded, 1, 200) { node, _ -> if (node == "backup") good else dead }
        assertNull(viaBackup.stoppedAtSecond)
        assertEquals(1, viaBackup.steadySeconds)
        val denied = VideoProbe.watch("main", null, 0, loaded, 1, 200) { _, _ -> refused }
        assertNull(denied.stoppedAtSecond)
    }

    @Test
    fun steadyOffsetsStayInsideTheVideo() {
        val length = 3L * VideoProbe.STEADY_CHUNK_BYTES + 10
        assertEquals(listOf(0L, 1L, 2L, 0L), (0..3).map { VideoProbe.steadyOffset(it, length) / VideoProbe.STEADY_CHUNK_BYTES })
    }

    @Test
    fun linksKeepSmallChunkAndLongEnoughVideo() {
        fun format(bitrate: Int, length: Long, name: String) =
            """{"mimeType":"video/mp4","bitrate":$bitrate,"contentLength":"$length","url":"https://$name.googlevideo.com/v?mn=sn-a,sn-b&fvip=3"}"""
        val body = """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[${format(100, 1_500_000, "small")},${format(900, 90_000_000, "huge")},${format(500, 14_000_000, "middle")}]}}"""
        val links = StreamChunkProbe.pickLinks(body)!!
        assertTrue(links.chunkUrl.contains("small"))
        assertTrue(links.steadyUrl!!.contains("middle"))
        assertEquals(listOf("small.googlevideo.com", "rr3---sn-b.googlevideo.com"), links.hosts)
        assertNull(StreamChunkProbe.pickLinks("""{"playabilityStatus":{"status":"LOGIN_REQUIRED"}}"""))
    }

    private val usual = (1..9).associate { "site$it" to 400L } + ("youtube.com" to 1_200L)

    private fun trained(times: Int) = QuickCutoff(3_000).apply { repeat(times) { record(usual, 11) } }

    @Test
    fun everySiteHasItsOwnLimit() {
        assertEquals(3_000L, trained(3).limitFor("-o1 -a1", "site1", emptyMap()))
        val cutoff = trained(4)
        assertEquals(1_000L, cutoff.limitFor("-o1 -a1", "site1", emptyMap()))
        assertEquals(2_400L, cutoff.limitFor("-o1 -a1", "youtube.com", mapOf("site1" to 400L)))
        assertEquals(1_600L, cutoff.limitFor("-o1 -a1", "site1", mapOf("site2" to 800L)))
        assertEquals(3_000L, cutoff.limitFor("-o1 -a1", "youtube.com", mapOf("site2" to 800L)))
        assertEquals(3_000L, cutoff.limitFor("-o1 -a1", "dead", emptyMap()))
        assertEquals(1_000L, trained(8).limitFor("-o1 -a1", "dead", emptyMap()))
    }

    @Test
    fun hopelessStrategyIsDroppedEarlierOnlyWhenBetterOnesExist() {
        assertEquals(2_400L, trained(6).limitFor("-o1 -a1", "youtube.com", mapOf("site1" to 400L)))
        assertEquals(1_000L, trained(7).limitFor("-o1 -a1", "youtube.com", mapOf("site1" to 400L)))
        assertEquals(1_600L, trained(7).limitFor("-o1 -a1", "youtube.com", mapOf("site1" to 800L)))
        assertEquals(2_400L, trained(7).limitFor("-o1 -a1", "youtube.com", usual.filterKeys { it in listOf("site1", "site2", "site3", "site4", "site5") }))
        val weakNetwork = QuickCutoff(3_000).apply { repeat(20) { record(mapOf("site1" to 900L), 11) } }
        assertEquals(3_000L, weakNetwork.limitFor("-o1 -a1", "site1", emptyMap()))
    }

    @Test
    fun quickScanStopsOnlyAfterEnoughGoodStrategies() {
        assertFalse(trained(29).enoughGood(11))
        assertTrue(trained(30).enoughGood(11))
        val twoSitesClosed = QuickCutoff(3_000)
        repeat(30) { index -> twoSitesClosed.record(if (index == 5) usual else usual - "site1", 11) }
        assertTrue(twoSitesClosed.enoughGood(11))
        val weak = QuickCutoff(3_000)
        repeat(84) { index -> weak.record(if (index < 6) usual else usual - "site1" - "site2", 11) }
        assertFalse(weak.enoughGood(11))
        val badNetwork = QuickCutoff(3_000)
        repeat(84) { badNetwork.record(usual.filterKeys { it in listOf("site1", "site2", "site3", "site4", "site5", "site6") }, 11) }
        assertFalse(badNetwork.enoughGood(11))
    }

    @Test
    fun onlySilenceTimerNeedsTheFullWait() {
        assertFalse(QuickCutoff.waitsForSilence("-o1 -a1 -At,r,s -d1 -a1"))
        assertFalse(QuickCutoff.waitsForSilence("-d1 -t12 -a1"))
        assertTrue(QuickCutoff.waitsForSilence("-o1 -a1 -T3 -At,r,s -d1"))
        assertEquals(3_000L, trained(9).limitFor("-T 1.5 -At -d1", "site1", usual))
    }

    @Test
    fun liveHostsReplaceOnlyVideoServers() {
        val sites = listOf("youtube.com", "manifest.googlevideo.com", "rr1---sn-old.googlevideo.com")
        assertEquals(sites, replaceVideoHosts(sites, emptyList()))
        assertEquals(listOf("youtube.com", "manifest.googlevideo.com", "rr4---sn-new.googlevideo.com"), replaceVideoHosts(sites, listOf("rr4---sn-new.googlevideo.com")))
    }

    @Test
    fun allModeKeepsEveryWorkingStrategy() {
        val strategies = (1..20).map { "-o$it" }
        val passed = IntArray(20) { if (it % 2 == 0) it + 1 else 0 }
        assertEquals(5, StrategyTester.pickFinalists(strategies, passed, false).size)
        assertEquals(10, StrategyTester.pickFinalists(strategies, passed, false, all = true).size)
    }

    @Test
    fun blockKindsAreRecognised() {
        assertEquals(BlockKind.Cut16Kb, BlockKind.of(SocketTimeoutException(), 16_384))
        assertEquals(BlockKind.Timeout, BlockKind.of(SocketTimeoutException(), 0))
        assertEquals(BlockKind.Reset, BlockKind.of(SocketException("Connection reset"), 0))
        assertEquals(BlockKind.FakePage, BlockKind.of(SSLHandshakeException("x").apply { initCause(CertificateException()) }, 0))
        assertEquals(BlockKind.Other, BlockKind.of(null, 100))
    }

    @Test
    fun operatorGetsItsOwnStrategyBack() {
        val prefs = InMemoryPreferences()
        prefs.rememberStrategyForNetwork(NetworkKind.Mobile, "-first")
        assertFalse(switchOperatorStrategy(prefs, "25001"))
        assertFalse(switchOperatorStrategy(prefs, "25002"))
        assertEquals("-first", prefs.strategyForNetwork(NetworkKind.Mobile))
        prefs.rememberStrategyForNetwork(NetworkKind.Mobile, "-second")
        assertTrue(switchOperatorStrategy(prefs, "25001"))
        assertEquals("-first", prefs.strategyForNetwork(NetworkKind.Mobile))
        assertTrue(switchOperatorStrategy(prefs, "25002"))
        assertEquals("-second", prefs.strategyForNetwork(NetworkKind.Mobile))
        assertFalse(switchOperatorStrategy(prefs, null))
    }

    @Test
    fun watchSuggestsNextWorkingStrategy() {
        assertTrue(QualityWatch.isBad(1, 3, VideoState.Unknown))
        assertTrue(QualityWatch.isBad(3, 3, VideoState.Failed))
        assertFalse(QualityWatch.isBad(2, 3, VideoState.Unknown))
        val results = listOf(config("-a", loaded), config("-b", failed), config("-c", loaded), config("-d", loaded))
        assertEquals("-d", QualityWatch.nextStrategy(results, "-a", setOf("-c")))
        assertNull(QualityWatch.nextStrategy(results, "-a", setOf("-c", "-d")))
    }

    @Test
    fun ageIsShortAndReadable() {
        assertEquals("только что", checkedAgo(0, 30_000))
        assertEquals("5 мин назад", checkedAgo(0, 5 * 60_000L))
        assertEquals("3 ч назад", checkedAgo(0, 3 * 3_600_000L))
        assertEquals("2 дн назад", checkedAgo(0, 49 * 3_600_000L))
    }

    @Test
    fun oldBehaviourKeepsStageThreeOff() {
        val prefs = InMemoryPreferences()
        CompatibilityManager.setBehaviorVersion(prefs, "1.0.7")
        listOf(CompatFeature.VideoInCheck, CompatFeature.LiveVideoHosts, CompatFeature.FastScan, CompatFeature.StrategyPerOperator, CompatFeature.QualityWatch)
            .forEach { assertFalse(it.name, CompatibilityManager.featureEnabled(prefs, it)) }
        assertFalse(StrategyTester.checksAll(prefs))
    }
}
