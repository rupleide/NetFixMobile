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
