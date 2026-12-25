package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.dpibypass.AppListMode
import com.rupleide.netfix.core.dpibypass.AppTvLauncher
import com.rupleide.netfix.core.dpibypass.aiAppsToAdd
import com.rupleide.netfix.core.dpibypass.appListMode
import com.rupleide.netfix.core.dpibypass.defaultYoutubeApps
import com.rupleide.netfix.core.dpibypass.excludedApps
import com.rupleide.netfix.core.dpibypass.extraBypassApps
import com.rupleide.netfix.core.dpibypass.goesThroughNetFix
import com.rupleide.netfix.core.dpibypass.moreBypassApps
import com.rupleide.netfix.core.dpibypass.optionalBypassApps
import com.rupleide.netfix.core.dpibypass.rememberAiAppChoice
import com.rupleide.netfix.core.dpibypass.selectedAppsWithDefaults
import com.rupleide.netfix.core.dpibypass.setAppListMode
import com.rupleide.netfix.core.dpibypass.setExcludedApps
import com.rupleide.netfix.core.dpibypass.suggestedExcludedApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppListModeTest {
    private val youtube = "com.google.android.youtube"
    private val smartTube = "org.smarttube.stable"
    private val launcher = "com.google.android.apps.tv.launcherx"
    private val bank = "ru.sberbankmobile"

    private fun fresh() = InMemoryPreferences().also { CompatibilityManager.adoptLatestForFreshInstall(it) }

    @Test
    fun switchingModesKeepsBothLists() {
        val prefs = fresh()
        prefs.edit().putStringSet("selected_apps", mutableSetOf(youtube)).putInt("apps_defaults_version", 3).apply()
        val selected = prefs.selectedAppsWithDefaults()
        prefs.setExcludedApps(setOf(bank))
        AppListMode.entries.forEach { mode ->
            prefs.setAppListMode(mode)
            assertEquals(mode, prefs.appListMode())
            assertEquals(selected, prefs.selectedAppsWithDefaults())
            assertEquals(setOf(bank), prefs.excludedApps())
        }
    }

    @Test
    fun withoutTheFeatureTheNewModeMeansAllApps() {
        val prefs = fresh()
        prefs.setExcludedApps(setOf(bank))
        prefs.setAppListMode(AppListMode.AllExceptSelected)
        assertFalse(prefs.goesThroughNetFix(bank))
        CompatibilityManager.setFeature(prefs, CompatFeature.AllExceptApps, false)
        assertEquals(AppListMode.AllTraffic, prefs.appListMode())
        assertTrue(prefs.goesThroughNetFix(bank))
        assertEquals(setOf(bank), prefs.excludedApps())
    }

    @Test
    fun knowsWhichAppsGoThroughNetFix() {
        val prefs = fresh()
        assertTrue(prefs.goesThroughNetFix(youtube))
        assertFalse(prefs.goesThroughNetFix(bank))

        prefs.setAppListMode(AppListMode.AllTraffic)
        assertTrue(prefs.goesThroughNetFix(bank))

        prefs.setExcludedApps(setOf(bank))
        assertTrue(prefs.goesThroughNetFix(bank))
        prefs.setAppListMode(AppListMode.AllExceptSelected)
        assertFalse(prefs.goesThroughNetFix(bank))
        assertTrue(prefs.goesThroughNetFix(youtube))

        AppListMode.entries.forEach { mode ->
            prefs.setAppListMode(mode)
            assertFalse(prefs.goesThroughNetFix(BuildConfig.APPLICATION_ID))
            CompatibilityManager.vpnExcludedApps(prefs).forEach { assertFalse(prefs.goesThroughNetFix(it)) }
        }
    }

    @Test
    fun suggestionsDoNotTouchAppsFromTheBypassList() {
        assertTrue(suggestedExcludedApps.intersect(defaultYoutubeApps + extraBypassApps + moreBypassApps + optionalBypassApps).isEmpty())
    }

    @Test
    fun newAppsFollowTheFeatureAndTheUser() {
        val prefs = fresh()
        val tizenTube = moreBypassApps.single()
        assertTrue(tizenTube in prefs.selectedAppsWithDefaults())
        assertTrue(prefs.selectedAppsWithDefaults().intersect(optionalBypassApps).isEmpty())
        prefs.rememberAiAppChoice(tizenTube, false)
        assertFalse(tizenTube in prefs.aiAppsToAdd())

        val old = fresh()
        CompatibilityManager.setFeature(old, CompatFeature.MoreBypassApps, false)
        assertFalse(tizenTube in old.selectedAppsWithDefaults())
    }

    @Test
    fun tvLauncherIsOfferedOnce() {
        val prefs = fresh()
        assertNull(AppTvLauncher.toOffer(prefs, launcher, listOf(smartTube)))
        prefs.edit().putBoolean("is_smart_tv", true).apply()
        assertEquals(launcher, AppTvLauncher.toOffer(prefs, launcher, listOf(smartTube)))
        assertNull(AppTvLauncher.toOffer(prefs, launcher, emptyList()))
        assertNull(AppTvLauncher.toOffer(prefs, null, listOf(smartTube)))
        assertFalse(launcher in prefs.selectedAppsWithDefaults())
        AppTvLauncher.rememberOffered(prefs)
        assertNull(AppTvLauncher.toOffer(prefs, launcher, listOf(smartTube)))
    }

    @Test
    fun tvLauncherIsNotOfferedWhenAllAppsGoThrough() {
        val prefs = fresh()
        prefs.edit().putBoolean("is_smart_tv", true).apply()
        prefs.setAppListMode(AppListMode.AllTraffic)
        assertNull(AppTvLauncher.toOffer(prefs, launcher, listOf(smartTube)))
    }
}
