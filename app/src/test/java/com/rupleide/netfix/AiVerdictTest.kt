package com.rupleide.netfix

import com.rupleide.netfix.core.help.AiAction
import com.rupleide.netfix.core.help.AiCheck
import com.rupleide.netfix.core.help.AiPlan
import com.rupleide.netfix.core.help.AiState
import com.rupleide.netfix.core.help.HostVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiVerdictTest {
    private val trace = "chatgpt.com/cdn-cgi/trace"
    private val api = "api.openai.com/v1/models"

    @Test
    fun threeOutcomesAreDifferent() {
        assertEquals(AiState.Closed, AiCheck.judge("ChatGPT", mapOf(trace to HostVerdict.Ok, api to HostVerdict.Blocked))?.state)
        assertEquals(AiState.CountryRefused, AiCheck.judge("ChatGPT", mapOf(trace to HostVerdict.RegionBlocked, api to HostVerdict.Blocked))?.state)
        assertEquals(AiState.Passed, AiCheck.judge("ChatGPT", mapOf(trace to HostVerdict.Ok, api to HostVerdict.Ok))?.state)
        assertNull(AiCheck.judge("ChatGPT", emptyMap()))
        assertNull(AiCheck.judge("YouTube", mapOf("www.youtube.com" to HostVerdict.Ok)))
    }

    @Test
    fun chatGptNamesItsEvidence() {
        val byAddress = AiCheck.judge("ChatGPT", mapOf(trace to HostVerdict.RegionBlocked, api to HostVerdict.Ok))!!
        val byServer = AiCheck.judge("ChatGPT", mapOf(trace to HostVerdict.Ok, api to HostVerdict.RegionBlocked))!!
        assertTrue(byAddress.basis.contains("адресу"))
        assertTrue(byServer.basis.contains("OpenAI"))
        val closed = AiCheck.judge("ChatGPT", mapOf(trace to HostVerdict.Blocked))!!
        assertTrue(closed.basis.contains("chatgpt.com"))
        assertTrue(!closed.basis.contains("cdn-cgi"))
    }

    @Test
    fun countryIsNotClaimedWhereItIsUnknown() {
        listOf("Gemini", "Grok").forEach { service ->
            val verdict = AiCheck.judge(service, mapOf("example.com" to HostVerdict.Ok))!!
            assertEquals(AiState.Passed, verdict.state)
            assertTrue(!verdict.basis.contains("подходит"))
        }
    }

    @Test
    fun activePrivateDnsIsMentioned() {
        val plain = AiPlan.outcome(setOf("ChatGPT", "Gemini"), emptyList())
        assertEquals(plain, AiPlan.withPrivateDns(plain, null))
        val warned = AiPlan.withPrivateDns(plain, "dns.example.org")
        assertTrue(warned.text.contains("dns.example.org"))
        assertEquals(AiAction.OpenPrivateDns, warned.action)
    }
}
