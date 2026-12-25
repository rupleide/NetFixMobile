package com.rupleide.netfix

import com.rupleide.netfix.core.dnscheck.DnsCheckResult
import com.rupleide.netfix.core.dnscheck.TunnelDnsCheck
import com.rupleide.netfix.core.dnscheck.TunnelDnsPreset
import com.rupleide.netfix.core.help.AiAction
import com.rupleide.netfix.core.help.AiPlan
import com.rupleide.netfix.core.help.HostVerdict
import com.rupleide.netfix.core.help.PhoneDns
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiUnlockTest {
    private fun result(vararg open: String, ms: Long = 50) = DnsCheckResult(
        server = "1.1.1.1",
        answerMs = ms,
        verdicts = TunnelDnsCheck.targets.flatMap { target ->
            target.hosts.map { it to if (target.label in open) HostVerdict.Ok else HostVerdict.RegionBlocked }
        }.toMap()
    )

    @Test
    fun countsOnlyNeuralNetworks() {
        assertEquals(setOf("Gemini"), AiPlan.opened(result("Gemini", "YouTube")))
        assertTrue(AiPlan.opened(null).isEmpty())
    }

    @Test
    fun prefersDnsThatOpensBoth() {
        val checked = mapOf(
            "a" to result("ChatGPT", "YouTube", "Discord"),
            "b" to result("ChatGPT", "Gemini"),
            "c" to result("Gemini")
        )
        assertEquals("b", AiPlan.pickBetter(emptySet(), checked))
    }

    @Test
    fun neverTradesWorkingServiceForAnother() {
        assertNull(AiPlan.pickBetter(setOf("ChatGPT"), mapOf("c" to result("Gemini"))))
        assertEquals("b", AiPlan.pickBetter(setOf("ChatGPT"), mapOf("b" to result("ChatGPT", "Gemini"))))
    }

    @Test
    fun fasterDnsWinsWhenEqual() {
        val checked = mapOf("slow" to result("ChatGPT", "Gemini", ms = 300), "fast" to result("ChatGPT", "Gemini", ms = 20))
        assertEquals("fast", AiPlan.pickBetter(emptySet(), checked))
    }

    @Test
    fun outcomeDoesNotOverpromise() {
        val nothing = AiPlan.outcome(emptySet(), emptyList())
        assertFalse(nothing.good)
        assertEquals(AiAction.OpenHelper, nothing.action)
        assertEquals("Открывается ChatGPT", AiPlan.outcome(setOf("ChatGPT"), emptyList()).title)
        assertEquals("Сайты открываются", AiPlan.outcome(setOf("ChatGPT", "Gemini"), emptyList()).title)
    }

    @Test
    fun phoneDnsNeedsHostnameAndPrefersCurrent() {
        val presets = listOf(
            TunnelDnsPreset("A", "dns.a.ru", ai = true),
            TunnelDnsPreset("Quad9", "9.9.9.9"),
            TunnelDnsPreset("IP", "1.2.3.4", ai = true),
            TunnelDnsPreset("B", "dns.b.ru", ai = true)
        )
        assertEquals(listOf("B", "A"), AiPlan.phoneCandidates(presets, "B").map { it.name })
        assertEquals(listOf("A", "B"), AiPlan.phoneCandidates(presets, "Системный").map { it.name })
    }

    @Test
    fun phoneResultMatchesWhatIsReallySet() {
        val wanted = PhoneDns("A", "dns.a.ru")
        assertEquals(wanted, AiPlan.phoneOutcome(wanted, null, emptySet()).phoneDns)
        assertEquals("Включён другой DNS", AiPlan.phoneOutcome(wanted, "dns.b.ru", emptySet()).title)
        assertEquals(AiAction.OpenPrivateDns, AiPlan.phoneOutcome(wanted, "DNS.a.ru", emptySet()).action)
        val works = AiPlan.phoneOutcome(wanted, "dns.a.ru", setOf("Gemini"))
        assertTrue(works.good)
        assertNull(works.phoneDns)
    }
}
