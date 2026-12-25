package com.rupleide.netfix.service

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.rupleide.netfix.core.debug.AppDebugManager as Log
import com.rupleide.netfix.core.dpibypass.ServiceManager
import com.rupleide.netfix.core.tgproxy.TgProxyController
import com.rupleide.netfix.data.Mode

object BootAutostart {
    private const val TAG = "BootAutostart"
    private const val KEY_LAST_BOOT = "boot_autostart_last_boot"
    const val ACCESSIBILITY_WINDOW_MS = 10 * 60 * 1000L

    fun run(context: Context, source: String) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(app.packageName + "_preferences", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("autostart", false)) return
        val boot = bootId(app)
        synchronized(this) {
            if (boot != null && prefs.getString(KEY_LAST_BOOT, null) == boot) return
            Log.i(TAG, "Запуск после загрузки: $source")
            val started = try {
                startAll(app, prefs)
            } catch (e: Exception) {
                Log.w(TAG, "Android не дал запустить NetFix ($source): ${e.javaClass.simpleName}")
                false
            }
            if (started && boot != null) prefs.edit().putString(KEY_LAST_BOOT, boot).commit()
        }
    }

    private fun startAll(app: Context, prefs: android.content.SharedPreferences): Boolean {
        val wantsYoutube = prefs.getBoolean("wants_youtube_bypass", true)
        val wantsTelegram = prefs.getBoolean("telegram_proxy_enabled_by_user", true)
        val vpnAllowed = ServiceManager.prepare(app) == null
        if (wantsYoutube && vpnAllowed && !ServiceManager.start(app, Mode.VPN)) {
            Log.w(TAG, "Android не дал запустить обход, попробую при следующем сигнале")
            return false
        }
        if (wantsTelegram) {
            if (wantsYoutube) {
                TgProxyController.startAsync(app, {}, {})
            } else {
                com.rupleide.netfix.core.tgproxy.TgProxyService.startInForeground(app, openTelegram = false)
            }
        }
        WatchdogWorker.schedulePeriodicWork(app)
        return true
    }

    fun justBooted(): Boolean = SystemClock.elapsedRealtime() < ACCESSIBILITY_WINDOW_MS

    private fun bootId(context: Context): String? {
        val count = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrNull()
        if (count != null) return "count:$count"
        val bootedAt = System.currentTimeMillis() - SystemClock.elapsedRealtime()
        return "at:${bootedAt / 60_000}"
    }
}
