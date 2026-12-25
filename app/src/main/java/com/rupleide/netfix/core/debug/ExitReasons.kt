package com.rupleide.netfix.core.debug

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ExitReasons {
    private const val MAX_HANG_LINES = 40

    @RequiresApi(Build.VERSION_CODES.R)
    private fun load(context: Context, count: Int): List<ApplicationExitInfo> = try {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        manager.getHistoricalProcessExitReasons(context.packageName, 0, count)
    } catch (_: Exception) {
        emptyList()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun describe(exit: ApplicationExitInfo): String {
        val reason = when (exit.reason) {
            ApplicationExitInfo.REASON_LOW_MEMORY -> "не хватило памяти"
            ApplicationExitInfo.REASON_CRASH -> "сбой приложения"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "сбой ядра"
            ApplicationExitInfo.REASON_ANR -> "приложение зависло"
            ApplicationExitInfo.REASON_USER_REQUESTED -> "закрыто пользователем или обновлением"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "лишний расход батареи по мнению Android"
            ApplicationExitInfo.REASON_SIGNALED -> "система завершила процесс, сигнал ${exit.status}"
            ApplicationExitInfo.REASON_EXIT_SELF -> "NetFix закрылся сам"
            ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "изменились разрешения"
            ApplicationExitInfo.REASON_USER_STOPPED -> "остановлен вместе с профилем пользователя"
            ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "закрылась связанная программа"
            ApplicationExitInfo.REASON_OTHER -> "закрыт системой"
            ApplicationExitInfo.REASON_FREEZER -> "система заморозила приложение"
            ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE, ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "приложение обновлено"
            else -> "код причины ${exit.reason}"
        }
        return "${SimpleDateFormat("dd.MM HH:mm:ss", Locale.US).format(Date(exit.timestamp))}, $reason"
    }

    fun last(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return load(context, 1).firstOrNull()?.let(::describe)
    }

    fun recent(context: Context, count: Int): List<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return load(context, count).map { exit ->
            val note = exit.description?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "${describe(exit)}$note${if (exit.rss > 0) ", память ${exit.rss / 1024} МБ" else ""}"
        }
    }

    fun lastHang(context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val hang = load(context, 10).firstOrNull { it.reason == ApplicationExitInfo.REASON_ANR } ?: return null
        return try {
            hang.traceInputStream?.bufferedReader()?.useLines { mainThread(it) }
        } catch (_: Exception) {
            null
        }
    }

    fun mainThread(lines: Sequence<String>): String? =
        lines.dropWhile { !it.startsWith("\"main\"") }
            .takeWhile { it.isNotBlank() }
            .take(MAX_HANG_LINES)
            .joinToString("\n")
            .ifBlank { null }
}
