package com.rupleide.netfix

import com.rupleide.netfix.core.debug.CoreVideoTrace
import com.rupleide.netfix.core.debug.YoutubeTrace
import com.rupleide.netfix.core.dpibypass.StreamChunkProbe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeTraceTest {
    private val said = mutableListOf<String>()
    private val trace = CoreVideoTrace({ "адрес №1" }, { said += it })
    private val video = "rr2---sn-test.googlevideo.com"

    private fun feed(vararg lines: Pair<Int, String>) = lines.forEach { (ms, text) ->
        assertTrue(trace.accept("%11d.%03d  6167  6586 D proxy   : %s".format(1_797_923_395L + ms / 1_000, ms % 1_000, text)))
    }

    private fun open(client: Int, remote: Int, host: String, at: Int, group: Int = 1) = feed(
        at to "new conn: fd=$remote, pair=$client, addr=203.0.113.5:443",
        at + 20 to "desync TCP: group=$group, round=1, fd=$remote",
        at + 20 to "host: $host (125)"
    )

    @Test
    fun goodConnectionIsOneLine() {
        open(186, 185, video, 0)
        feed(
            60 to "new event: fd: 185, type: 1",
            2_100 to "new event: fd: 185, type: 1",
            2_200 to "close: fd=186 (pair=185), recv: 1919, rounds: 3",
            2_200 to "close: fd=185 (pair=-1), recv: 530437, rounds: 2"
        )
        assertEquals(listOf("$video: 518 КБ за 2.2 с, первый ответ 40 мс, самая долгая пауза 2.0 с, приём 1, адрес №1"), said)
    }

    @Test
    fun otherSitesAreNeverWritten() {
        open(10, 11, "bank.example.com", 0)
        feed(50 to "recv: Connection reset by peer", 50 to "save: ip=203.0.113.5, id=2", 50 to "new conn: fd=12, pair=10, addr=203.0.113.5:443", 51 to "close: fd=11 (pair=-1), recv: 0, rounds: 0", 60 to "close: fd=12 (pair=10), recv: 0, rounds: 0")
        assertTrue(said.isEmpty())
        assertTrue(trace.summary().isEmpty())
    }

    @Test
    fun switchToNextGroupAndFinalFailureAreExplained() {
        open(10, 11, video, 0)
        feed(
            300 to "recv: Connection reset by peer",
            300 to "save: ip=203.0.113.5, id=2",
            300 to "new conn: fd=12, pair=10, addr=203.0.113.5:443",
            301 to "close: fd=11 (pair=-1), recv: 0, rounds: 0",
            320 to "desync TCP: group=2, round=1, fd=12",
            1_800 to "no reply in time (fd=12)",
            1_800 to "unreach ip: 203.0.113.5",
            1_801 to "close: fd=12 (pair=10), recv: 0, rounds: 0"
        )
        assertEquals("$video: приём 1 не прошёл (recv: Connection reset by peer), пробую приём 2", said[0])
        assertEquals("$video: ⚠ сервер ничего не прислал за 1.8 с, приём 2, попыток 2, все приёмы не прошли, нет ответа вовремя, адрес №1", said[1])
        assertEquals(2, said.size)
        assertEquals("$video: соединений 1, без ответа 1, смен приёма 1, получено 0 Б", trace.summary())
    }

    @Test
    fun reusedNumberDoesNotMixConnections() {
        open(10, 11, video, 0)
        feed(100 to "close: fd=10 (pair=11), recv: 500, rounds: 1", 100 to "close: fd=11 (pair=-1), recv: 2048, rounds: 1")
        open(10, 11, "example.org", 200)
        feed(300 to "close: fd=11 (pair=10), recv: 99, rounds: 1")
        assertEquals(1, said.size)
    }

    @Test
    fun silentServerIsKnownByAddress() {
        open(10, 11, video, 0)
        feed(100 to "close: fd=11 (pair=10), recv: 2048, rounds: 1")
        feed(200 to "new conn: fd=21, pair=20, addr=203.0.113.5:443", 9_200 to "close: fd=21 (pair=20), recv: 0, rounds: 0")
        assertTrue(said.last().contains("ничего не прислал за 9.0 с"))
        assertTrue(said.last().endsWith("сервер определён по адресу"))
    }

    @Test
    fun quickCancelIsNotAFailure() {
        open(10, 11, video, 0)
        feed(100 to "close: fd=11 (pair=10), recv: 0, rounds: 0")
        assertEquals("$video: закрыто через 0.1 с, ответа ещё не было, приём 1, адрес №1", said.single())
        assertTrue(trace.summary().contains("без ответа 0"))
    }

    @Test
    fun foreignLinesAreSkipped() {
        assertFalse(trace.accept("--------- beginning of main"))
        assertFalse(trace.accept(""))
    }

    @Test
    fun hostsAndReasons() {
        assertTrue(YoutubeTrace.isYoutube("I.YTIMG.com."))
        assertTrue(YoutubeTrace.isYoutube(video))
        assertFalse(YoutubeTrace.isYoutube("notyoutube.com"))
        assertFalse(YoutubeTrace.isYoutube("maps.googleapis.com"))
        val reason = YoutubeTrace.reason(java.io.FileNotFoundException("https://$video/videoplayback?ip=203.0.113.5&sig=abc"))
        assertEquals("FileNotFoundException: (ссылка)", reason)
    }

    @Test
    fun playerAnswerIsDescribedWithoutLinks() {
        val text = StreamChunkProbe.describePlayer("""{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in"},"streamingData":{"adaptiveFormats":[{"url":"https://a/b"},{}]}}""")
        assertEquals("статус LOGIN_REQUIRED (Sign in), дорожек 2, со ссылкой 1", text)
    }
}
