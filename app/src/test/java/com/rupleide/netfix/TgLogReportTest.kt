package com.rupleide.netfix

import com.rupleide.netfix.core.tgproxy.TgLogReport
import com.rupleide.netfix.core.tgproxy.TgProxyAddresses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TgLogReportTest {

    @Test
    fun keepsOnlyTelegramAndNetworkLines() {
        val lines = listOf(
            "[10:00:00.000] Ядро TG: Сеанс #1 +5мс: путь найден",
            "[10:00:01.000] YouTube: сервер видео ответил",
            "[10:00:02.000] Статистика ядра TG: total=3 active=1",
            "[21.12 10:00:03.000] Сеть по умолчанию: Wi-Fi, интернет=true, проверена=true",
            "[21.12 10:00:04.000] ByeDpiVpnService: старт"
        )
        assertEquals(listOf(lines[0], lines[2], lines[3]), TgLogReport.telegramLines(lines))
    }

    @Test
    fun keepsStackTraceOnlyAfterTelegramLine() {
        val lines = listOf(
            "[10:00:00.000] TgProxyController: Error in startProxy",
            "java.lang.UnsatisfiedLinkError: test",
            "[10:00:01.000] MainTab: ошибка",
            "java.lang.IllegalStateException: other"
        )
        assertEquals(lines.take(2), TgLogReport.telegramLines(lines))
    }

    @Test
    fun runHeaderStaysOnlyWhenItHasTelegramLines() {
        val lines = listOf(
            "=== Запуск первый ===",
            "[21.12 10:00:00.000] YouTube: ответ",
            "=== Запуск второй ===",
            "[21.12 11:00:00.000] TgProxyService: запуск"
        )
        assertEquals(lines.drop(2), TgLogReport.telegramLines(lines))
    }

    @Test
    fun networkLinesAloneAreNotATelegramLog() {
        assertFalse(TgLogReport.hasProxyLines(listOf("[10:00:00.000] Сеть по умолчанию: Wi-Fi")))
        assertTrue(TgLogReport.hasProxyLines(listOf("[10:00:00.000] Ядро TG: ⚠ обрыв")))
    }

    @Test
    fun noteShowsRealAddresses() {
        val note = TgProxyAddresses.note("127.0.0.1:1444", "127.0.0.1:1090")
        assertTrue(note.contains("127.0.0.1:1444 только для Telegram"))
        assertTrue(note.contains("SOCKS5: 127.0.0.1:1090"))
        assertFalse(TgProxyAddresses.note("127.0.0.1:1444", null).contains("SOCKS5"))
    }
}
