package com.rupleide.netfix.core.dpibypass

import android.content.SharedPreferences
import com.rupleide.netfix.BuildConfig
import com.rupleide.netfix.core.compat.CompatibilityManager

const val EXCLUDED_APPS_KEY: String = "excluded_apps"

val suggestedExcludedApps: Set<String> = setOf(
    "ru.sberbankmobile",
    "com.idamob.tinkoff.android",
    "ru.vtb24.mobilebanking.android",
    "ru.alfabank.mobile.android",
    "ru.gazprombank.android.mobilebank.app",
    "ru.raiffeisennews",
    "ru.rshb.dbo",
    "ru.sovcomcard.halva.v1",
    "ru.ozon.fintech.finance",
    "ru.nspk.mirpay",
    "ru.rostel",
    "com.avito.android",
    "ru.ozon.app.android",
    "com.wildberries.ru",
    "ru.beru.android",
    "ru.megamarket.marketplace",
    "ru.aliexpress.buyer",
    "com.lamoda.lite"
)

fun SharedPreferences.excludedApps(): Set<String> =
    getStringSet(EXCLUDED_APPS_KEY, emptySet()).orEmpty().toSet()

fun SharedPreferences.setExcludedApps(packages: Set<String>) {
    edit().putStringSet(EXCLUDED_APPS_KEY, packages.toMutableSet()).apply()
}

fun SharedPreferences.appsOutsideVpn(): Set<String> {
    val always = CompatibilityManager.vpnExcludedApps(this) + BuildConfig.APPLICATION_ID
    return if (appListMode() == AppListMode.AllExceptSelected) always + excludedApps() else always
}

fun SharedPreferences.goesThroughNetFix(packageName: String): Boolean = when (appListMode()) {
    AppListMode.SelectedAppsOnly -> packageName in CompatibilityManager.vpnAppsFor(this, selectedAppsWithDefaults())
    AppListMode.AllTraffic, AppListMode.AllExceptSelected -> packageName !in appsOutsideVpn()
}
