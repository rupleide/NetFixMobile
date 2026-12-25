package com.rupleide.netfix.core.dpibypass

import android.content.Context
import android.content.SharedPreferences
import com.rupleide.netfix.core.compat.CompatibilityManager

object PlainStrategy {
    const val KEY = "byedpi_plain_strategy"

    fun available(prefs: SharedPreferences): Boolean = CompatibilityManager.plainStrategyEnabled(prefs)

    fun userOn(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY, false)

    fun active(prefs: SharedPreferences): Boolean = available(prefs) && userOn(prefs)

    fun active(context: Context): Boolean = active(context.getPreferences())

    fun setUserOn(prefs: SharedPreferences, on: Boolean) {
        prefs.edit().putBoolean(KEY, on).apply()
    }
}
