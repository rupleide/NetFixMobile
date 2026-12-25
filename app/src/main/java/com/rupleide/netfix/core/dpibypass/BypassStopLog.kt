package com.rupleide.netfix.core.dpibypass

import android.content.Context
import android.content.SharedPreferences
import com.rupleide.netfix.core.debug.ExitReasons
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BypassStopLog {
    private const val PREFS = "bypass_stop_log"
    private const val KEY_RUNNING_SINCE = "running_since"
    private const val KEY_ENTRIES = "entries"
    private const val MAX_ENTRIES = 5

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun started(context: Context) = started(prefs(context), System.currentTimeMillis())

    fun stopped(context: Context, reason: String) = stopped(prefs(context), reason, System.currentTimeMillis())

    fun checkAfterLaunch(context: Context) {
        val store = prefs(context)
        if (store.getLong(KEY_RUNNING_SINCE, 0L) == 0L) return
        stopped(store, "приложение закрылось при включённом обходе${lastExitReason(context)}", System.currentTimeMillis())
    }

    fun started(store: SharedPreferences, now: Long) {
        store.edit().putLong(KEY_RUNNING_SINCE, now).apply()
    }

    fun stopped(store: SharedPreferences, reason: String, now: Long) {
        val since = store.getLong(KEY_RUNNING_SINCE, 0L)
        val worked = if (since > 0L) ", включён был в ${formatTime(since)}" else ""
        val entry = "${formatTime(now)}: ${reason.replace('\n', ' ')}$worked"
        val entries = (entries(store) + entry).takeLast(MAX_ENTRIES)
        store.edit().remove(KEY_RUNNING_SINCE).putString(KEY_ENTRIES, entries.joinToString("\n")).apply()
    }

    fun entries(context: Context): List<String> = entries(prefs(context))

    fun entries(store: SharedPreferences): List<String> =
        store.getString(KEY_ENTRIES, "").orEmpty().split('\n').filter { it.isNotBlank() }

    private fun formatTime(time: Long): String =
        SimpleDateFormat("dd.MM HH:mm:ss", Locale.US).format(Date(time))

    private fun lastExitReason(context: Context): String {
        val reason = ExitReasons.last(context) ?: return ""
        return " ($reason)"
    }
}
