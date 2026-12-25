package com.rupleide.netfix

import com.rupleide.netfix.core.debug.ReportCompactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportCompactorTest {
    private val command = "-d1 -s1+s -s3+s -s6+s -a1"

    @Test
    fun longCommandIsListedOnce() {
        val compactor = ReportCompactor()
        val lines = compactor.compact(
            listOf(
                "[10:00:00.000] ByeDpiProxy: Ядро «обход» запускается: ciadpi --ip 127.0.0.1 --port 1082 $command",
                "[10:01:00.000] StrategyTestManager: Проверка способа: сайты 8 из 13, 578 мс, Видео не идёт: $command"
            )
        )
        assertEquals(listOf("С1: $command"), compactor.commandList())
        assertTrue(lines.all { it.endsWith("[С1]") })
    }

    @Test
    fun scanStepsBecomeOneLine() {
        val lines = ReportCompactor().compact(
            listOf(
                "[10:00:00.000] StrategyTester: Быстрая проверка стратегии №1: \"$command\"",
                "[10:00:00.010] ByeDpiProxy: Ядро «проверка способов» запускается: ciadpi --ip 127.0.0.1 --port 1082 $command",
                "[10:00:03.000] StrategyTester: [SCANNER] [ERROR] Host: discord.com | Error: CONNECTION_TIMEOUT | Detail: нет ответа за 3020 мс | Strategy: $command",
                "[10:00:03.010] StrategyTester: [SCANNER] [ERROR] Host: youtube.com | Error: TLS_HANDSHAKE_FAILED | Detail: сбой | Strategy: $command",
                "[10:00:03.020] ByeDpiProxy: Ядро «проверка способов» завершилось: код 0, работало 3 с",
                "[10:00:03.030] StrategyTester: Быстрый результат стратегии №1: 8/12"
            )
        )
        assertEquals(
            listOf("[10:00:03] Способ №1 [С1]: 8/12, не открылись: CONNECTION_TIMEOUT: discord.com; TLS_HANDSHAKE_FAILED: youtube.com"),
            lines
        )
    }

    @Test
    fun repeatsAreCountedAndKeepTheirRange() {
        val lines = ReportCompactor().compact(
            (1..10).map { "[10:00:0${it - 1}.000] YouTube: rr$it---sn-4axm-n8vs.googlevideo.com: 6 КБ за 0.6 с, первый ответ ${it * 10} мс, приём 0" }
        )
        assertEquals(2, lines.size)
        assertTrue(lines.last().startsWith("[10:00:09] ↳ ещё 9 таких: YouTube: сервер видео"))
        assertTrue(lines.last().endsWith("первый ответ 20–100 мс"))
    }

    @Test
    fun differentProblemsAndSettingsAreNeverHidden() {
        val settings = (1..6).map { "[10:00:0$it.000] Настройка port: $it" }
        val problems = listOf(
            "[10:01:00.000] YouTube: адрес i.ytimg.com не нашёлся",
            "[10:01:01.000] YouTube: телефон не отдаёт записи ядра",
            "[10:01:02.000] ByeDpiProxy: Ядро «проверка способов» завершилось: код -1, работало 3 с"
        )
        assertEquals(9, ReportCompactor().compact(settings + problems).size)
    }

    @Test
    fun nextWindowAndNextRunShowRepeatsAgain() {
        val line = "YouTube: обложка i.ytimg.com: загружена"
        val lines = ReportCompactor().compact(
            listOf("=== Запуск 1 ===") + List(4) { "[22.12 10:00:0$it.000] $line" } + "[22.12 10:06:00.000] $line" +
                "=== Запуск 2 ===" + "[22.12 10:06:30.000] $line"
        )
        assertEquals("[22.12 10:00:03] ↳ ещё 2 таких: $line", lines[3])
        assertEquals("[22.12 10:06:00] $line", lines[4])
        assertEquals("=== Запуск 2 ===", lines[5])
        assertEquals("[22.12 10:06:30] $line", lines[6])
    }

    @Test
    fun routineTelegramStepsAreSkippedButProblemsStay() {
        val lines = ReportCompactor().compact(
            listOf(
                "[10:00:00.000] Ядро TG: CF ok kws2.example.com via x.x.x.x",
                "[10:00:00.100] Ядро TG: ⚠ CF ok не помог, соединения нет"
            )
        )
        assertEquals(1, lines.size)
        assertTrue(lines.single().contains("⚠"))
    }

    @Test
    fun frequentErrorsGoFirstAndStackTraceIsKept() {
        val compactor = ReportCompactor()
        val errors = compactor.frequent(
            List(3) { "[10:00:0$it.000] YouTube: ошибка: SocketTimeoutException" } + "[10:00:05.000] Другое: Exception",
            { it.contains("Exception") },
            1
        )
        assertEquals("3 раз, последний в 10:00:02: YouTube: ошибка: SocketTimeoutException", errors.first())
        assertEquals("И ещё разных ошибок: 1", errors.last())
        val stack = compactor.compact(listOf("[10:00:00.000] Сбой: Exception\n    at a.b(C.kt:1)"))
        assertEquals("    at a.b(C.kt:1)", stack.last())
        assertFalse(stack.first().contains("\n"))
    }

    @Test
    fun randomPortDoesNotMakeNewCommand() {
        val compactor = ReportCompactor()
        listOf(32837, 37403).forEach { compactor.shorten("ciadpi -H :a.com b.com c.com d.com e.com f.com -An --dns-to 127.0.0.1:$it -T 1") }
        assertEquals(listOf("С1: -H :a.com…(сайтов: 6) -An --dns-to 127.0.0.1:… -T 1"), compactor.commandList())
    }

    @Test
    fun scanErrorWithLineBreakIsMerged() {
        val lines = ReportCompactor().compact(
            listOf("[10:00:00.000] StrategyTester: [SCANNER] [ERROR] Host: youtube.com | Error: TLS_HANDSHAKE_FAILED | Detail: Read error\nerror:1e000065 | Strategy: $command")
        )
        assertEquals(listOf("[10:00:00] [С1] не открылись: TLS_HANDSHAKE_FAILED: youtube.com"), lines)
    }

    @Test
    fun onlyShownCommandsAreListedAndPhrasesAreNotCommands() {
        val compactor = ReportCompactor()
        val shown = compactor.shorten("ciadpi $command")
        compactor.shorten("ciadpi -o1 -s1+s -s3+s -a1")
        val phrase = "приём «-r5+s -s25+s»: ответов 8 из 8"
        assertEquals(phrase, compactor.shorten(phrase))
        assertEquals(listOf("С1: $command"), compactor.commandList(shown))
    }
}
