package com.rupleide.netfix

import com.rupleide.netfix.core.help.HelpFacts
import com.rupleide.netfix.core.help.HelpFix
import com.rupleide.netfix.core.help.HelpPlanner
import com.rupleide.netfix.core.help.HelpSymptom
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpYoutubeDnsTest {
    @Test
    fun slowYoutubeGetsDnsStepsWhenNetworkDnsHasNoYoutube() {
        val plan = HelpPlanner.fixes(HelpSymptom.YoutubeSlow, HelpFacts(systemDnsWorks = false, secureDnsOn = false))
        assertTrue(HelpFix.EnableSecureDns in plan)
        assertTrue(HelpFix.TunnelDnsBest in plan)
        assertTrue(plan.indexOf(HelpFix.TunnelDnsBest) < plan.indexOf(HelpFix.UseFasterVideoStrategy))
    }

    @Test
    fun slowYoutubeKeepsOldPlanWhenDnsWorks() {
        val plan = HelpPlanner.fixes(HelpSymptom.YoutubeSlow, HelpFacts())
        assertFalse(HelpFix.TunnelDnsBest in plan)
    }
}
