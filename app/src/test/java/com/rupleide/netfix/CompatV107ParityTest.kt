package com.rupleide.netfix

import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatV107ParityTest {

    @Test
    fun keepingV107LeavesNewerFeaturesOff() {
        val prefs = InMemoryPreferences()
        CompatibilityManager.setBehaviorVersion(prefs, "1.0.7")
        CompatFeature.inVersion("1.0.8").forEach { assertFalse(it.name, CompatibilityManager.featureEnabled(prefs, it)) }
        assertFalse(CompatibilityManager.cleanRestartEnabled(prefs))
        assertFalse(CompatibilityManager.restartAfterNetworkLossEnabled(prefs))
        assertFalse(CompatibilityManager.strictPageCheckEnabled(prefs))
        assertTrue(CompatibilityManager.reconnectButtonEnabled(prefs))
    }

    @Test
    fun everythingNewTurnsV108On() {
        val prefs = InMemoryPreferences()
        CompatibilityManager.enableEverythingNew(prefs)
        assertTrue(CompatibilityManager.cleanRestartEnabled(prefs))
        assertTrue(CompatibilityManager.restartAfterNetworkLossEnabled(prefs))
        assertTrue(CompatibilityManager.strictPageCheckEnabled(prefs))
    }
}
