package com.rupleide.netfix.core.dpibypass

import android.content.Context
import android.content.SharedPreferences
import com.rupleide.netfix.core.compat.CompatibilityManager

object VideoNoQuic {
    const val KEY = "byedpi_video_no_quic"
    const val ARG = "--quic-block"

    fun available(prefs: SharedPreferences): Boolean = CompatibilityManager.videoNoQuicEnabled(prefs)

    fun userOn(prefs: SharedPreferences): Boolean = prefs.getBoolean(KEY, false)

    fun active(prefs: SharedPreferences): Boolean = available(prefs) && userOn(prefs)

    fun setUserOn(prefs: SharedPreferences, on: Boolean) {
        prefs.edit().putBoolean(KEY, on).apply()
    }

    fun args(context: Context): List<String> = when {
        PlainStrategy.active(context) -> emptyList()
        active(context.getPreferences()) || QuicChoice.closed(context) -> listOf(ARG)
        else -> emptyList()
    }
}
