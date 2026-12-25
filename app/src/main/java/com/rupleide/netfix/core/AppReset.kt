package com.rupleide.netfix.core

import android.content.Context
import android.content.Intent
import com.rupleide.netfix.core.beta.BetaExpiry
import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.dpibypass.ServiceManager
import com.rupleide.netfix.core.tgproxy.TgProxyController
import com.rupleide.netfix.core.tgproxy.TgProxyService
import com.rupleide.netfix.data.STOP_ACTION
import com.rupleide.netfix.service.WatchdogWorker

object AppReset {
    private const val HINTS_PREFS = "netfix_hints"
    private val keptFiles = listOf("profile", "root-dpi")
    private val TELEGRAM_LINK_KEYS = listOf("secret_key", "tgproxy_port", "tg_proxy_configured")

    fun resetSettingsKeepingResults(context: Context, reason: String) {
        val app = context.applicationContext
        stopEverything(app)
        AppDebugManager.log("Сброс настроек с сохранением результатов тестов: $reason")
        val prefs = app.getSharedPreferences(app.packageName + "_preferences", Context.MODE_PRIVATE)
        val isSetupComplete = prefs.getBoolean("wizard_is_setup_complete", false)
        val isSetupCompleteOld = prefs.getBoolean("is_setup_complete", false)
        val currentTestIndex = prefs.getInt("wizard_current_test_index", 0)
        val currentTestIndexOld = prefs.getInt("current_test_index", 0)
        val savedSelectedApps = prefs.getStringSet("selected_apps", null)?.toSet()
        val savedExcludedApps = prefs.getStringSet(com.rupleide.netfix.core.dpibypass.EXCLUDED_APPS_KEY, null)?.toSet()
        val telegramLink = TELEGRAM_LINK_KEYS.associateWith { prefs.all[it] }
        prefs.edit().clear().commit()
        app.getSharedPreferences(HINTS_PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        com.rupleide.netfix.core.help.HelpRepairStore.clear(app)
        prefs.edit().apply {
            putBoolean("wizard_is_setup_complete", isSetupComplete)
            putBoolean("is_setup_complete", isSetupCompleteOld)
            putInt("wizard_current_test_index", currentTestIndex)
            putInt("current_test_index", currentTestIndexOld)
            if (savedSelectedApps != null) putStringSet("selected_apps", savedSelectedApps)
            if (savedExcludedApps != null) putStringSet(com.rupleide.netfix.core.dpibypass.EXCLUDED_APPS_KEY, savedExcludedApps)
            telegramLink.forEach { (key, value) ->
                when (value) {
                    is String -> putString(key, value)
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                }
            }
        }.commit()
        restart(app)
    }

    fun resetEverything(context: Context) {
        val app = context.applicationContext
        stopEverything(app)
        AppDebugManager.log("Выполнен полный сброс настроек приложения (Сбросить всё) с перезапуском")
        clearSavedSettings(app)
        app.filesDir.listFiles().orEmpty()
            .filter { file -> keptFiles.none { file.name.startsWith(it) } }
            .forEach { it.deleteRecursively() }
        restart(app)
    }

    private fun clearSavedSettings(app: Context) {
        val stored = java.io.File(app.applicationInfo.dataDir, "shared_prefs").listFiles().orEmpty()
            .filter { it.name.endsWith(".xml") }
            .map { it.name.removeSuffix(".xml") }
        val own = listOf(app.packageName + "_preferences", HINTS_PREFS)
        (stored + own).distinct()
            .filter { name -> name != BetaExpiry.PREFS_NAME && !name.startsWith("androidx.") }
            .forEach { app.getSharedPreferences(it, Context.MODE_PRIVATE).edit().clear().commit() }
    }

    private fun stopEverything(app: Context) {
        ServiceManager.stop(app)
        com.rupleide.netfix.core.dpibypass.WarpBackup.forget(app)
        try {
            app.startService(Intent(app, TgProxyService::class.java).setAction(STOP_ACTION))
        } catch (_: Exception) {
        }
        TgProxyController.stop()
        WatchdogWorker.cancelPeriodicWork(app)
    }

    private fun restart(app: Context) {
        val intent = app.packageManager.getLaunchIntentForPackage(app.packageName)
        intent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (intent != null) app.startActivity(intent)
        com.rupleide.netfix.core.debug.Journal.flush()
        System.exit(0)
    }
}
