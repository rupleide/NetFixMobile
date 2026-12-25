package com.rupleide.netfix.ui.newyear

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Calendar

object NewYear {
    const val KEY = "new_year_theme"
    const val KEY_STARTED = "new_year_season_started"
    const val KEY_ENDED = "new_year_season_ended"

    const val FRAME_SLACK_MS = 4L

    var on by mutableStateOf(false)
        private set

    fun load(prefs: SharedPreferences) {
        val today = Calendar.getInstance()
        applySeason(prefs, today.get(Calendar.YEAR), today.get(Calendar.MONTH) + 1, today.get(Calendar.DAY_OF_MONTH))
        on = prefs.getBoolean(KEY, false)
    }

    fun set(prefs: SharedPreferences, enabled: Boolean) {
        prefs.edit().putBoolean(KEY, enabled).apply()
        on = enabled
    }

    fun tooEarly(last: Long, now: Long, gapMs: Long): Boolean =
        on && last >= 0L && now - last < (gapMs - FRAME_SLACK_MS) * 1_000_000L

    fun inSeason(month: Int, day: Int): Boolean = (month == 12 && day >= 15) || (month == 1 && day <= 14)

    fun applySeason(prefs: SharedPreferences, year: Int, month: Int, day: Int) {
        val season = if (month == 12) year else year - 1
        val now = inSeason(month, day)
        val started = prefs.getInt(KEY_STARTED, 0)
        if (now && started != season) {
            prefs.edit().putInt(KEY_STARTED, season).putBoolean(KEY, true).apply()
        } else if (!now && started != 0 && prefs.getInt(KEY_ENDED, 0) != started) {
            prefs.edit().putInt(KEY_ENDED, started).putBoolean(KEY, false).apply()
        }
    }
}
