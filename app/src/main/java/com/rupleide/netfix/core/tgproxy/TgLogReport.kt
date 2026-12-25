package com.rupleide.netfix.core.tgproxy

import android.content.Context
import com.rupleide.netfix.BuildConfig
import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.debug.DiagnosticMasker
import com.rupleide.netfix.core.debug.Journal
import com.rupleide.netfix.core.help.HelpReport
import java.io.File

object TgLogReport {
    const val FILE_NAME = "NetFix_Telegram_Log.txt"
    private const val MAX_PREVIOUS_LINES = 60_000
    private const val MAX_SAVED_PREVIOUS_LINES = 10_000
    private const val RUN_HEADER_PREFIX = "=== Запуск"

    private val proxyMarks = listOf(
        AppDebugManager.CORE_LOG_PREFIX,
        "Статистика ядра TG",
        "TgProxy",
        "TgDcAddresses",
        "CfCheck",
        "Прокси Telegram",
        "Изменен порт TG",
        "Настройка tg",
        "Настройка compat_tg",
        "Настройка secret_key"
    )

    private val surroundingMarks = listOf(
        "Клиенты Telegram",
        "Сеть по умолчанию",
        "Подключение: ",
        "Питание",
        "Запуск всех служб",
        "NetFix открыт на экране",
        "NetFix свёрнут"
    )

    private fun message(line: String): String = line.substringAfter("] ", "")

    private fun startsWithAny(line: String, marks: List<String>): Boolean {
        val text = message(line)
        return marks.any { text.startsWith(it) }
    }

    fun hasProxyLines(lines: List<String>): Boolean = lines.any { startsWithAny(it, proxyMarks) }

    fun telegramLines(lines: List<String>): List<String> {
        val result = ArrayList<String>()
        var pendingHeader: String? = null
        var takeContinuation = false
        lines.forEach { line ->
            when {
                line.startsWith(RUN_HEADER_PREFIX) -> {
                    pendingHeader = line
                    takeContinuation = false
                }
                line.startsWith("[") -> {
                    takeContinuation = startsWithAny(line, proxyMarks) || startsWithAny(line, surroundingMarks)
                    if (takeContinuation) {
                        pendingHeader?.let { result.add(it) }
                        pendingHeader = null
                        result.add(line)
                    }
                }
                takeContinuation -> result.add(line)
            }
        }
        return result
    }

    private fun build(context: Context, previous: List<String>, current: List<String>): String {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        val sb = StringBuilder()
        sb.append("=== NetFix Mobile: журнал прокси Telegram ===\n")
        sb.append("Версия: ${BuildConfig.VERSION_NAME} (код ${BuildConfig.VERSION_CODE})\n\n")
        sb.append(AppDebugManager.generateSystemInfoDump(context, includeSelectedApps = false))
        sb.append("Прокси: ")
        if (TgProxyController.isRunning) {
            sb.append(runCatching { NativeProxy.getStats() }.getOrNull() ?: "статистика недоступна")
        } else {
            sb.append("не запущен")
        }
        sb.append('\n')
        CompatFeature.entries.filter { it.name.startsWith("Tg") }.forEach {
            sb.append("${it.name}: ${if (CompatibilityManager.featureEnabled(prefs, it)) "вкл" else "выкл"}\n")
        }
        if (previous.isNotEmpty()) {
            sb.append("\n--- Прошлые запуски ---\n")
            previous.forEach { sb.append(it).append('\n') }
        }
        sb.append("\n--- Этот запуск ---\n")
        if (current.isEmpty()) sb.append("Записей нет\n") else current.forEach { sb.append(it).append('\n') }
        return DiagnosticMasker.mask(sb.toString())
    }

    fun save(context: Context): String {
        if (!AppDebugManager.isLoggingEnabled()) return "Запись логов выключена"
        return try {
            val previous = telegramLines(Journal.previousRuns(context, MAX_PREVIOUS_LINES)).takeLast(MAX_SAVED_PREVIOUS_LINES)
            val current = telegramLines(AppDebugManager.getLogs().reversed().flatMap { it.lines() })
            if (!hasProxyLines(previous) && !hasProxyLines(current)) return "В логах пока нет записей о прокси"
            val file = File(context.cacheDir, FILE_NAME)
            file.writeText(build(context, previous, current))
            val saved = HelpReport.saveToDownloads(context, file)
            if (saved != null) "Файл сохранён: $saved" else "Не получилось сохранить файл"
        } catch (_: Exception) {
            "Не получилось сохранить файл"
        }
    }
}
