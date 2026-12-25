package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.compat.TunnelDnsMode
import com.rupleide.netfix.core.dnscheck.DnsBackup
import com.rupleide.netfix.core.dnscheck.DnsFailover
import com.rupleide.netfix.core.dnscheck.SavedDns
import com.rupleide.netfix.core.dpibypass.SecureDnsRelay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsBackupTest {
    private fun prefs(enabled: Boolean = true) = InMemoryPreferences().apply {
        values[CompatibilityManager.KEY_BEHAVIOR_VERSION] = CompatibilityManager.latestVersion
        values[CompatFeature.DnsBackupList.storageKey] = enabled
    }

    private fun InMemoryPreferences.use(servers: String, name: String? = null) {
        values[CompatibilityManager.KEY_TUNNEL_DNS_MODE] = TunnelDnsMode.Custom.storageValue
        values[CompatibilityManager.KEY_TUNNEL_DNS_CUSTOM] = servers
        values[CompatibilityManager.KEY_TUNNEL_DNS_NAME] = name
    }

    @Test
    fun savedListSurvivesFormatting() {
        val saved = listOf(SavedDns("dns.a.ru", listOf("1.2.3.4", "1.2.3.5")), SavedDns("5.6.7.8", listOf("5.6.7.8")))
        assertEquals(saved, DnsBackup.parse(DnsBackup.format(saved)))
        assertTrue(DnsBackup.parse(null).isEmpty())
        assertTrue(DnsBackup.parse("broken\nname|not an address").isEmpty())
    }

    @Test
    fun listIsLimitedAndHasNoDuplicates() {
        var saved = emptyList<SavedDns>()
        (1..8).forEach { saved = DnsBackup.with(saved, SavedDns("10.0.0.$it", listOf("10.0.0.$it"))) }
        assertEquals(DnsBackup.MAX_SAVED, saved.size)
        assertEquals("10.0.0.8", saved.last().name)
        assertEquals(saved.size, DnsBackup.with(saved, saved.first().copy(servers = listOf("9.9.9.9"))).size)
    }

    @Test
    fun previousOwnDnsBecomesBackup() {
        val prefs = prefs()
        prefs.use("1.2.3.4")
        DnsBackup.rememberCurrent(prefs)
        prefs.use("5.6.7.8")
        DnsBackup.rememberCurrent(prefs)
        assertEquals(listOf("1.2.3.4"), DnsBackup.backupServers(prefs))
        assertEquals("5.6.7.8", CompatibilityManager.customTunnelDns(prefs))
        DnsBackup.remove(prefs, "1.2.3.4")
        assertTrue(DnsBackup.backupServers(prefs).isEmpty())
    }

    @Test
    fun presetsAreNotSavedAndSwitchedOffListDoesNothing() {
        val withPreset = prefs()
        withPreset.use("9.9.9.9", "Quad9 9.9.9.9")
        DnsBackup.rememberCurrent(withPreset)
        assertTrue(DnsBackup.saved(withPreset).isEmpty())
        val off = prefs(enabled = false)
        off.use("1.2.3.4")
        DnsBackup.rememberCurrent(off)
        assertFalse(off.contains(DnsBackup.KEY_SAVED))
        off.values[DnsBackup.KEY_SAVED] = "5.6.7.8|5.6.7.8"
        assertTrue(DnsBackup.backupServers(off).isEmpty())
    }

    @Test
    fun silentServerGoesLastAndReturns() {
        val failover = DnsFailover(failuresToSkip = 3, skipForMs = 1_000)
        val servers = listOf("a", "b")
        assertFalse(failover.failed("a", 0))
        assertFalse(failover.failed("a", 0))
        assertEquals(servers, failover.order(servers, 0))
        assertTrue(failover.failed("a", 0))
        assertEquals(listOf("b", "a"), failover.order(servers, 999))
        assertEquals(servers, failover.order(servers, 1_000))
        assertFalse(failover.failed("a", 1_000))
        assertEquals(listOf("b", "a"), failover.order(servers, 1_500))
        assertTrue(failover.answered("a"))
        assertEquals(servers, failover.order(servers, 1_500))
    }

    @Test
    fun allSilentKeepsOriginalOrder() {
        val failover = DnsFailover(failuresToSkip = 1, skipForMs = 1_000)
        failover.failed("a", 0)
        failover.failed("b", 0)
        assertEquals(listOf("a", "b"), failover.order(listOf("a", "b"), 10))
    }

    @Test
    fun grokAndClaudeNeedTheirSwitch() {
        listOf("grok.com", "accounts.x.ai", "claude.ai", "api.anthropic.com").forEach { host ->
            assertTrue(SecureDnsRelay.smartDnsFor(host, moreSites = false).isEmpty())
            assertEquals(5, SecureDnsRelay.smartDnsFor(host, moreSites = true).size)
        }
        assertTrue(SecureDnsRelay.smartDnsFor("max.ai", moreSites = true).isEmpty())
        assertEquals(SecureDnsRelay.smartDnsFor("chatgpt.com", moreSites = false), SecureDnsRelay.smartDnsFor("chatgpt.com", moreSites = true))
    }
}
