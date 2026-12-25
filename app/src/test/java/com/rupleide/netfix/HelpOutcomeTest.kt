package com.rupleide.netfix

import com.rupleide.netfix.core.help.HelpAnswer
import com.rupleide.netfix.core.help.HelpFacts
import com.rupleide.netfix.core.help.HelpFix
import com.rupleide.netfix.core.help.HelpFixRole
import com.rupleide.netfix.core.help.HelpOutcome
import com.rupleide.netfix.core.help.HelpOutcomeKind
import com.rupleide.netfix.core.help.HelpSymptom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpOutcomeTest {
    @Test
    fun skippedIsNotTheSameAsDidNotHelp() {
        assertEquals(HelpOutcomeKind.Skipped, HelpOutcome.kindOf(HelpFixRole.Change, HelpAnswer.Skipped, null))
        assertEquals(HelpOutcomeKind.Failed, HelpOutcome.kindOf(HelpFixRole.Change, HelpAnswer.Skipped, "нет сети"))
        assertEquals(HelpOutcomeKind.DidNotHelp, HelpOutcome.kindOf(HelpFixRole.Change, HelpAnswer.Same, null))
        assertTrue(HelpOutcome.onlySkipped(listOf(HelpOutcomeKind.Skipped, HelpOutcomeKind.Read)))
        assertFalse(HelpOutcome.onlySkipped(listOf(HelpOutcomeKind.Skipped, HelpOutcomeKind.DidNotHelp)))
        assertEquals("Не помогло: 1, Пропущено: 2", HelpOutcome.summary(listOf(HelpOutcomeKind.Skipped, HelpOutcomeKind.DidNotHelp, HelpOutcomeKind.Skipped)))
    }

    @Test
    fun onlyChangesThatStayedAreRemembered() {
        assertTrue(HelpOutcome.keepsChange(HelpFix.AddAppToBypass, HelpAnswer.Same, null))
        assertTrue(HelpOutcome.keepsChange(HelpFix.TunnelDnsBest, HelpAnswer.Applied, null))
        assertFalse(HelpOutcome.keepsChange(HelpFix.TunnelDnsBest, HelpAnswer.Same, null))
        assertFalse(HelpOutcome.keepsChange(HelpFix.DisableOtherVpn, HelpAnswer.Manual, null))
    }

    @Test
    fun speedThresholdIsExplainedWithBothSpeeds() {
        assertFalse(HelpOutcome.isFaster(1000, 1200))
        assertTrue(HelpOutcome.isFaster(1000, 1201))
        val text = HelpOutcome.notFasterText(1000, 1100)
        assertTrue("1000" in text && "1100" in text && "20%" in text)
    }

    @Test
    fun stateNamesBypassAndApp() {
        val facts = HelpFacts(bypassRunning = true, targetLabel = "Gemini", targetInBypass = false)
        assertEquals("NetFix включён. Gemini идёт мимо NetFix", HelpOutcome.stateText(HelpSymptom.OtherApp, facts))
    }
}
