package com.rupleide.netfix.core

import android.content.Context
import com.rupleide.netfix.BuildConfig
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.AppDebugManager
import java.io.File

object UpdateCleanup {
    const val KEY_CLEANED_FOR = "clean_start_version_code"

    private val keepPrefixes = listOf(
        "byedpi_", "compat_", "tgproxy_", "manual_status_", "wizard_", "ui_show_", "apk_download_", "video_group_", "quic_route_"
    )

    private val dropDespitePrefix = setOf(
        "tgproxy_dc_ips_remote", "tgproxy_dc_ips_checked_at"
    )

    private val keepExact = setOf(
        KEY_CLEANED_FOR,
        CompatibilityManager.KEY_LAST_RUN_VERSION_CODE,
        "onboarding_completed", "is_setup_complete", "current_test_index",
        "secret_key", "tg_proxy_configured", "tg_proxy_wakelock_enabled", "telegram_proxy_enabled_by_user",
        "open_tg_on_connect", "selected_apps", "applist_type", "apps_defaults_version", "ai_apps_user_removed",
        "youtube_client_package", "youtube_mode", "wants_youtube_bypass", "custom_dns_preset", "scan_check_discord", "scan_strategy_limit", "scan_all_strategies", "quality_watch_auto_switch",
        "universal_strategy", "last_scan_network_kind", "verified_at", "strategy_manual_mode", "was_manual_selection",
        "is_smart_tv", "device_type_tv", "autostart", "auto_connect_on_start", "auto_update_enabled", "update_channel",
        "debug_log_enabled", "qr_codes_enabled", "ipv6_enable", "proxy_port", "work_mode", "performance_mode",
        "econom_mode", "service_enabled", com.rupleide.netfix.core.dpibypass.WarpBackup.KEY_ON, "lite_animations", "strategy_sort_mode", "strategy_sort_by_latency",
        "tunnel_dns_sort_keys", "private_dns_sort_keys", "network_assistant_hint_dismissed",
        "stable_proxy_hint_dismissed", "tv_rail_pinned", "dns_backup_saved", "excluded_apps", "site_list", "site_list_mode", "tv_launcher_offered", "long_press_hint_count", "new_year_theme", "new_year_season_started", "new_year_season_ended", "yt_check_done", "yt_check_failed",
        "honor", "huawei", "meizu", "oneplus", "oppo", "poco", "realme", "redmi", "samsung", "vivo", "xiaomi"
    )

    fun keepKey(key: String): Boolean =
        key in keepExact || (key !in dropDespitePrefix && keepPrefixes.any { key.startsWith(it) })

    fun keysToDrop(keys: Set<String>): Set<String> = keys.filterNot { keepKey(it) }.toSet()

    fun shouldClean(storedKeys: Set<String>, lastRunVersionCode: Int, cleanedFor: Int, currentVersionCode: Int): Boolean =
        storedKeys.isNotEmpty() && cleanedFor < currentVersionCode && lastRunVersionCode in 1 until currentVersionCode

    fun runIfNeeded(context: Context) {
        try {
            val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
            val current = BuildConfig.VERSION_CODE
            val cleanedFor = prefs.getInt(KEY_CLEANED_FOR, 0)
            if (cleanedFor >= current) return
            val stored = prefs.all.keys.toSet()
            val lastRun = prefs.getInt(CompatibilityManager.KEY_LAST_RUN_VERSION_CODE, 0)
            if (!shouldClean(stored, lastRun, cleanedFor, current)) {
                prefs.edit().putInt(KEY_CLEANED_FOR, current).commit()
                return
            }
            val dropped = keysToDrop(stored)
            val editor = prefs.edit()
            dropped.forEach { editor.remove(it) }
            editor.putInt(KEY_CLEANED_FOR, current).commit()
            val cacheFiles = clearDirectory(context.cacheDir)
            AppDebugManager.log("Обновление до ${BuildConfig.VERSION_NAME}: убрал устаревшие настройки (${dropped.size}: ${dropped.sorted().joinToString(", ")}) и кэш ($cacheFiles файлов)")
        } catch (e: Exception) {
            AppDebugManager.log("Обновление: не удалось почистить настройки: ${e.message}")
        }
    }

    private fun clearDirectory(directory: File?): Int {
        if (directory == null || !directory.isDirectory) return 0
        var removed = 0
        directory.listFiles()?.forEach { child ->
            if (child.isDirectory) removed += clearDirectory(child)
            if (child.delete()) removed++
        }
        return removed
    }
}
