package com.rupleide.netfix.core.dpibypass

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import com.rupleide.netfix.core.help.HelpProbes

object AppTvLauncher {
    const val OFFERED_KEY = "tv_launcher_offered"

    private val notLaunchers = setOf("android", "com.android.settings", "com.android.tv.settings")

    fun isTv(prefs: SharedPreferences): Boolean =
        prefs.getBoolean("device_type_tv", false) || prefs.getBoolean("is_smart_tv", false)

    private fun homeIntent(): Intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)

    fun installed(context: Context): Set<String> =
        runCatching { context.packageManager.queryIntentActivities(homeIntent(), 0) }
            .getOrDefault(emptyList())
            .mapNotNull { it.activityInfo?.packageName }
            .filter { it !in notLaunchers && it != context.packageName }
            .toSet()

    private fun current(context: Context): String? {
        val launchers = installed(context)
        val chosen = runCatching {
            context.packageManager.resolveActivity(homeIntent(), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        }.getOrNull()
        return chosen?.takeIf { it in launchers } ?: launchers.singleOrNull()
    }

    fun toOffer(context: Context): String? {
        val prefs = context.getPreferences()
        if (!isTv(prefs)) return null
        val smartTube = HelpProbes.smartTubePackages.filter { HelpProbes.isInstalled(context, it) }
        return toOffer(prefs, current(context), smartTube)
    }

    fun toOffer(prefs: SharedPreferences, launcher: String?, installedSmartTube: List<String>): String? {
        if (launcher == null || !isTv(prefs) || prefs.getBoolean(OFFERED_KEY, false)) return null
        if (prefs.appListMode() != AppListMode.SelectedAppsOnly) return null
        if (installedSmartTube.none { prefs.goesThroughNetFix(it) }) return null
        return launcher.takeIf { !prefs.goesThroughNetFix(it) }
    }

    fun rememberOffered(prefs: SharedPreferences) {
        prefs.edit().putBoolean(OFFERED_KEY, true).apply()
    }
}
