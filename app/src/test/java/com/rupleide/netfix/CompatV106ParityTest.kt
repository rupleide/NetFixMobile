package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatV106ParityTest {

    @Test
    fun keepingV106LeavesNewerFeaturesOff() {
        val prefs = InMemoryPreferences()
        CompatibilityManager.setBehaviorVersion(prefs, "1.0.6")
        CompatFeature.inVersion("1.0.7").forEach { assertFalse(it.name, CompatibilityManager.featureEnabled(prefs, it)) }
        assertFalse(CompatibilityManager.tgProxyCfFirstEnabled(prefs))
        assertFalse(CompatibilityManager.tgProxyCfFailoverEnabled(prefs))
        assertFalse(CompatibilityManager.tunnelDnsForAiEnabled(prefs))
        assertFalse(CompatibilityManager.videoCascadeEnabled(prefs))
        assertFalse(CompatibilityManager.videoDeadNodeFastFailEnabled(prefs))
        assertFalse(CompatibilityManager.videoIpv6Enabled(prefs))
        assertTrue(CompatibilityManager.tgProxyDefaultDcEnabled(prefs))
        assertTrue(CompatibilityManager.tgProxyCfFrontEnabled(prefs))
    }

    @Test
    fun everythingNewTurnsV107On() {
        val prefs = InMemoryPreferences()
        CompatibilityManager.enableEverythingNew(prefs)
        assertTrue(CompatibilityManager.tgProxyCfFirstEnabled(prefs))
        assertTrue(CompatibilityManager.tgProxyCfFailoverEnabled(prefs))
        assertTrue(CompatibilityManager.tunnelDnsForAiEnabled(prefs))
        assertTrue(CompatibilityManager.videoCascadeEnabled(prefs))
        assertTrue(CompatibilityManager.videoDeadNodeFastFailEnabled(prefs))
        assertTrue(CompatibilityManager.videoIpv6Enabled(prefs))
    }
}
