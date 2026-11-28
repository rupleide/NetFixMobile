package com.rupleide.netfix

import com.rupleide.netfix.core.help.HelpFacts
import com.rupleide.netfix.core.help.HelpFix
import com.rupleide.netfix.core.help.HelpPlanner
import com.rupleide.netfix.core.help.HelpSymptom
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpFrozenNetworkTest {
    @Test
    fun onlyColorOsPhones() {
        assertTrue(HelpPlanner.freezesWithoutNetwork("OnePlus", isTv = false))
        assertTrue(HelpPlanner.freezesWithoutNetwork("OPPO", isTv = false))
        assertTrue(HelpPlanner.freezesWithoutNetwork("realme", isTv = false))
        assertFalse(HelpPlanner.freezesWithoutNetwork("OnePlus", isTv = true))
        assertFalse(HelpPlanner.freezesWithoutNetwork("Xiaomi", isTv = false))
        assertFalse(HelpPlanner.freezesWithoutNetwork(null, isTv = false))
    }

    @Test
    fun hintIsOfferedOnlyWhenPhoneFreezes() {
        val frozen = HelpFacts(freezesWithoutNetwork = true)
        assertTrue(HelpFix.FrozenAfterNetworkLoss in HelpPlanner.fixes(HelpSymptom.StopsInBackground, frozen))
        assertTrue(HelpFix.FrozenAfterNetworkLoss in HelpPlanner.fixes(HelpSymptom.YoutubeDown, frozen))
        assertFalse(HelpFix.FrozenAfterNetworkLoss in HelpPlanner.fixes(HelpSymptom.StopsInBackground, HelpFacts()))
    }
}
