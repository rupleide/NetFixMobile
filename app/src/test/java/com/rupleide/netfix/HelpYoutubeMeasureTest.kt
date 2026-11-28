package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.StreamProbeResult
import com.rupleide.netfix.core.help.HelpMeasure
import com.rupleide.netfix.core.help.HelpScore
import com.rupleide.netfix.core.help.youtubeReportMeasures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpYoutubeMeasureTest {
    private val sites = HelpScore(6.0, true, "Через NetFix YouTube открывается", "6/6")

    @Test
    fun reportKeepsDistinctMeasurementsAndOmitsDuplicate() {
        val initial = "Фрагмент видео загрузился"
        val last = "Видеосервер не отдал данные"
        val firstLine = "Первый замер YouTube: $initial\n"

        assertEquals(firstLine + "Последний замер YouTube после шага: $last\n", youtubeReportMeasures(initial, last))
        assertEquals(firstLine, youtubeReportMeasures(initial, initial))
        assertEquals("Последний замер YouTube после шага: $last\n", youtubeReportMeasures(null, last))
    }

    @Test
    fun sitesAloneDoNotProveVideoLoads() {
        val result = HelpMeasure.withYoutubeVideo(sites, StreamProbeResult.failed("поток: таймаут"))

        assertFalse(result.success)
        assertTrue(result.needsPlaybackCheck)
        assertTrue(result.text.contains("Сайты YouTube: 6/6"))
        assertTrue(result.text.contains("Видеосервер не отдал данные"))
    }

    @Test
    fun partialVideoIsReportedSeparately() {
        val result = HelpMeasure.withYoutubeVideo(sites, StreamProbeResult(false, 40, 0, 16_384, "таймаут"))

        assertFalse(result.success)
        assertTrue(result.needsPlaybackCheck)
        assertTrue(result.text.contains("Загрузка видео началась и остановилась"))
    }

    @Test
    fun reportsBytesFromFailedBackupServer() {
        val video = StreamProbeResult.failed("поток: таймаут").copy(fallbackBytes = 16_384)
        val result = HelpMeasure.withYoutubeVideo(sites, video)

        assertFalse(result.success)
        assertTrue(result.text.contains("Видеосервер не отдал данные. Запасной видеосервер: 16384 байт"))
    }

    @Test
    fun missingVideoLinkIsInconclusive() {
        val result = HelpMeasure.withYoutubeVideo(sites, StreamProbeResult.failed("player: нет ссылки на поток"))

        assertFalse(result.success)
        assertTrue(result.needsPlaybackCheck)
        assertTrue(result.text.contains("Видео проверить не удалось"))
    }

    @Test
    fun completeFragmentAndReachableSitesPassAutomaticCheck() {
        val video = StreamProbeResult(true, 40, 1_000, 131_072, null)
        val result = HelpMeasure.withYoutubeVideo(sites, video)

        assertTrue(result.success)
        assertFalse(result.needsPlaybackCheck)
        assertTrue(result.text.contains("Фрагмент видео загрузился"))
    }
}
