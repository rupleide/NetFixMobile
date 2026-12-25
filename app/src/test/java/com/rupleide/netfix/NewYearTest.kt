package com.rupleide.netfix

import com.rupleide.netfix.ui.newyear.NewYear
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewYearTest {
    private val prefs = InMemoryPreferences()
    private val on get() = prefs.getBoolean(NewYear.KEY, false)

    @Test
    fun turnsOnOncePerSeasonAndRespectsTheUser() {
        NewYear.applySeason(prefs, 2026, 12, 14)
        assertFalse(on)
        NewYear.applySeason(prefs, 2026, 12, 15)
        assertTrue(on)
        prefs.edit().putBoolean(NewYear.KEY, false).apply()
        NewYear.applySeason(prefs, 2027, 1, 3)
        assertFalse(on)
        NewYear.applySeason(prefs, 2027, 12, 20)
        assertTrue(on)
    }

    @Test
    fun turnsOffAfterTheSeasonOnlyOnce() {
        NewYear.applySeason(prefs, 2026, 12, 31)
        NewYear.applySeason(prefs, 2027, 1, 14)
        assertTrue(on)
        NewYear.applySeason(prefs, 2027, 1, 15)
        assertFalse(on)
        prefs.edit().putBoolean(NewYear.KEY, true).apply()
        NewYear.applySeason(prefs, 2027, 2, 1)
        assertTrue(on)
    }

    @Test
    fun turnsOffEvenIfOpenedMonthsLater() {
        NewYear.applySeason(prefs, 2026, 12, 31)
        NewYear.applySeason(prefs, 2028, 3, 1)
        assertFalse(on)
    }
}
