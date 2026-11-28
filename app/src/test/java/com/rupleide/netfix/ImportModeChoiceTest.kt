package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportModeChoiceTest {
    @Test
    fun importedModeAlsoSetsVisibleButtons() {
        val prefs = InMemoryPreferences()
        prefs.edit().putBoolean("ui_show_youtube", true).putBoolean("ui_show_telegram", true).apply()
        StrategyTestManager.normalizeModeChoice(prefs, JSONObject().put("wants_youtube_bypass", false).put("telegram_proxy_enabled_by_user", true))
        assertFalse(prefs.getBoolean("ui_show_youtube", true))
        assertTrue(prefs.getBoolean("ui_show_telegram", false))
        assertFalse(prefs.getBoolean("wants_youtube_bypass", true))
    }

    @Test
    fun nothingEnabledAfterImportTurnsBothOn() {
        val prefs = InMemoryPreferences()
        StrategyTestManager.normalizeModeChoice(prefs, JSONObject().put("wants_youtube_bypass", false).put("telegram_proxy_enabled_by_user", false))
        assertTrue(prefs.getBoolean("wants_youtube_bypass", false))
        assertTrue(prefs.getBoolean("telegram_proxy_enabled_by_user", false))
        assertTrue(prefs.getBoolean("ui_show_youtube", false))
        assertTrue(prefs.getBoolean("ui_show_telegram", false))
    }
}
