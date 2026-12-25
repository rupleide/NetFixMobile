package com.rupleide.netfix.ui.components

import android.content.SharedPreferences

fun SharedPreferences.uiShowYoutube(): Boolean =
    getBoolean("ui_show_youtube", getBoolean("wants_youtube_bypass", true))

fun SharedPreferences.uiShowTelegram(): Boolean =
    getBoolean("ui_show_telegram", getBoolean("telegram_proxy_enabled_by_user", true))

fun SharedPreferences.ensureSomethingToStart() {
    if (uiShowYoutube() || uiShowTelegram()) return
    edit()
        .putBoolean("wants_youtube_bypass", true)
        .putBoolean("telegram_proxy_enabled_by_user", true)
        .putBoolean("ui_show_youtube", true)
        .putBoolean("ui_show_telegram", true)
        .commit()
}
