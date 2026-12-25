package com.rupleide.netfix

import com.rupleide.netfix.core.UpdateCleanup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCleanupTest {

    @Test
    fun userChoicesSurviveTheCleanup() {
        val kept = setOf(
            "byedpi_cmd_args", "byedpi_cmd_args_wifi", "byedpi_enable_cmd_settings", "compat_behavior_version",
            "compat_tunnel_dns_mode", "compat_tg_proxy_cf_first", "secret_key", "tgproxy_port", "tgproxy_cf_priority",
            "tgproxy_cf_pinned_domain", "selected_apps", "applist_type", "youtube_client_package", "is_smart_tv",
            "onboarding_completed", "last_run_version_code", "wizard_is_setup_complete", "manual_status_-o1",
            "universal_strategy", "ui_show_telegram", UpdateCleanup.KEY_CLEANED_FOR
        )
        assertEquals(emptySet<String>(), UpdateCleanup.keysToDrop(kept))
    }

    @Test
    fun cachesAndUnknownKeysAreDropped() {
        val stale = setOf(
            "cf_unfreeze_records", "tgproxy_dc_ips_remote", "tgproxy_dc_ips_checked_at", "yt_check_pending",
            "selected_apps_installed_count", "some_key_from_an_old_version"
        )
        assertEquals(stale, UpdateCleanup.keysToDrop(stale + "secret_key"))
    }

    private val choicesSince106 = setOf(
        "compat_behavior_version", "compat_prompted_up_to", "compat_tunnel_dns_mode", "last_run_version_code",
        "onboarding_completed", "is_setup_complete", "secret_key", "tg_proxy_configured", "tgproxy_port",
        "tgproxy_pool_size", "tgproxy_cf_priority", "tgproxy_cf_pinned_domain", "selected_apps", "applist_type",
        "apps_defaults_version", "ai_apps_user_removed", "youtube_client_package", "youtube_mode",
        "wants_youtube_bypass", "telegram_proxy_enabled_by_user", "ui_show_youtube", "ui_show_telegram",
        "byedpi_cmd_args", "byedpi_cmd_args_wifi", "byedpi_enable_cmd_settings", "universal_strategy",
        "verified_at", "last_scan_network_kind", "manual_status_-o1 -d1", "scan_check_discord",
        "strategy_sort_mode", "tunnel_dns_sort_keys", "private_dns_sort_keys", "custom_dns_preset",
        "network_assistant_hint_dismissed", "is_smart_tv", "device_type_tv", "autostart", "update_channel",
        "yt_check_done"
    )

    private val choicesSince107 = choicesSince106 + setOf(
        "tv_rail_pinned", "apk_download_name_update.apk", UpdateCleanup.KEY_CLEANED_FOR
    )

    private val cachesSince106 = setOf(
        "selected_apps_installed_count", "yt_check_pending", "yt_check_open_now",
        "tgproxy_dc_ips_remote", "tgproxy_dc_ips_checked_at"
    )

    private val cachesSince107 = cachesSince106 + setOf("boot_autostart_last_boot", "tv_client_verdict_pending")

    @Test
    fun updateFrom106KeepsChoicesAndDropsCaches() {
        val stored = choicesSince106 + cachesSince106
        assertTrue(UpdateCleanup.shouldClean(stored, lastRunVersionCode = 9, cleanedFor = 0, currentVersionCode = 12))
        assertEquals(cachesSince106, UpdateCleanup.keysToDrop(stored))
    }

    @Test
    fun updateFrom107KeepsChoicesAndDropsCaches() {
        val stored = choicesSince107 + cachesSince107
        assertTrue(UpdateCleanup.shouldClean(stored, lastRunVersionCode = 10, cleanedFor = 10, currentVersionCode = 12))
        assertEquals(cachesSince107, UpdateCleanup.keysToDrop(stored))
    }

    @Test
    fun choicesAddedIn108SurviveTheNextUpdate() {
        val added = setOf(
            "dns_backup_saved", "excluded_apps", "site_list", "site_list_mode", "tv_launcher_offered",
            "scan_strategy_limit", "scan_all_strategies", "quality_watch_auto_switch",
            "video_group_wifi:1a2b", "quic_route_wifi:1a2b", "byedpi_video_cascade_off_wifi:1a2b"
        )
        assertEquals(emptySet<String>(), UpdateCleanup.keysToDrop(added))
    }

    @Test
    fun cleansOnlyAfterARealUpdate() {
        val stored = setOf("secret_key")
        assertTrue(UpdateCleanup.shouldClean(stored, lastRunVersionCode = 9, cleanedFor = 0, currentVersionCode = 10))
        assertFalse(UpdateCleanup.shouldClean(emptySet(), lastRunVersionCode = 0, cleanedFor = 0, currentVersionCode = 10))
        assertFalse(UpdateCleanup.shouldClean(stored, lastRunVersionCode = 0, cleanedFor = 0, currentVersionCode = 10))
        assertFalse(UpdateCleanup.shouldClean(stored, lastRunVersionCode = 9, cleanedFor = 10, currentVersionCode = 10))
        assertFalse(UpdateCleanup.shouldClean(stored, lastRunVersionCode = 10, cleanedFor = 0, currentVersionCode = 10))
    }
}
