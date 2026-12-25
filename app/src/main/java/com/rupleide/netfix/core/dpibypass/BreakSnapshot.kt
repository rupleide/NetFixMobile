package com.rupleide.netfix.core.dpibypass

import android.content.Context
import android.content.SharedPreferences
import com.rupleide.netfix.core.help.HelpSnapshot
import java.io.File

object BreakSnapshot {
    private const val STORE = "netfix_break_through"
    private const val SLOT = "before"
    private const val KEY_TAKEN = "taken"
    private const val FOLDER = "break_backup"
    private const val CUSTOMIZATIONS = "strategy_customizations.json"
    private val prefixes = listOf("byedpi_", "compat_", "video_group", "quic_route", "scan_strategy", "scan_all", "scan_check")
    private val extraKeys = setOf("service_enabled", "wants_youtube_bypass")
    private val exactKeys = HelpSnapshot.NETWORK_KEYS.toSet() + extraKeys

    private val files: List<String> get() = StrategyTestManager.savedResultFiles + CUSTOMIZATIONS

    private fun store(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(STORE, Context.MODE_PRIVATE)

    fun owns(key: String): Boolean =
        !key.startsWith("tgproxy_") && !key.startsWith("tg_proxy") && (key in exactKeys || prefixes.any { key.startsWith(it) })

    fun capture(prefs: SharedPreferences): Map<String, Any?> =
        HelpSnapshot.capture(prefs, (prefs.all.keys + exactKeys).filter(::owns).toSet())

    fun restore(prefs: SharedPreferences, captured: Map<String, Any?>) {
        val added = prefs.all.keys.filter { owns(it) && it !in captured }
        HelpSnapshot.restore(prefs, captured + added.associateWith { null })
    }

    fun take(context: Context) {
        val app = context.applicationContext
        val folder = File(app.filesDir, FOLDER).apply { deleteRecursively(); mkdirs() }
        files.map { File(app.filesDir, it) }.filter { it.exists() }.forEach { it.copyTo(File(folder, it.name), overwrite = true) }
        HelpSnapshot.save(store(app), SLOT, capture(app.getPreferences()))
        store(app).edit().putBoolean(KEY_TAKEN, true).commit()
    }

    fun exists(context: Context): Boolean = store(context).getBoolean(KEY_TAKEN, false)

    fun bringBack(context: Context) {
        val app = context.applicationContext
        if (!exists(app)) return
        HelpSnapshot.load(store(app), SLOT)?.let { restore(app.getPreferences(), it) }
        val folder = File(app.filesDir, FOLDER)
        files.forEach { name ->
            val saved = File(folder, name)
            val current = File(app.filesDir, name)
            if (saved.exists()) saved.copyTo(current, overwrite = true) else current.delete()
        }
        forget(app)
    }

    fun forget(context: Context) {
        val app = context.applicationContext
        store(app).edit().clear().commit()
        File(app.filesDir, FOLDER).deleteRecursively()
    }
}
