package com.rupleide.netfix

import com.rupleide.netfix.core.help.HelpFix
import com.rupleide.netfix.core.help.textFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HelpDeviceWordTest {
    @Test
    fun deviceWordFollowsTvFlag() {
        assertEquals("Приставка выключает NetFix в фоне. Нажмите «Разрешить».", HelpFix.BatteryUnrestricted.textFor(null, isTv = true))
        assertEquals("Телефон выключает NetFix в фоне. Нажмите «Разрешить».", HelpFix.BatteryUnrestricted.textFor(null))
        assertEquals("Без разрешения NetFix не работает. Нажмите «ОК» в окне приставки.", HelpFix.RequestVpnPermission.textFor(null, isTv = true))
    }

    @Test
    fun noPlaceholderIsLeftInAnyFix() {
        HelpFix.entries.forEach { fix ->
            listOf(false, true).forEach { tv -> assertFalse(fix.name, fix.textFor("X", tv).contains('{')) }
        }
    }
}
