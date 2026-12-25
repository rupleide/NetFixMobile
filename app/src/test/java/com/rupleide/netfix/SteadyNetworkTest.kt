package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.NetworkChangeTracker
import com.rupleide.netfix.core.dpibypass.SteadyNetwork
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SteadyNetworkTest {
    private val available = MutableStateFlow<Int?>(319)

    @Test
    fun steadyConnectionMeasuresOnce() = runBlocking {
        var runs = 0
        val network = SteadyNetwork(available, 319) { error("не нужно") }
        assertEquals("ok", network.measure { runs += 1; "ok" })
        assertEquals(1, runs)
    }

    @Test
    fun interruptedStepRunsAgainOnTheNewNetwork() = runBlocking {
        val seen = mutableListOf<Int?>()
        val network = SteadyNetwork(available, 319) { available.value = 320; 320 }
        val result = network.measure {
            seen += available.value
            if (seen.size == 1) available.value = null
            seen.size
        }
        assertEquals(2, result)
        assertEquals(listOf<Int?>(319, 320), seen)
        assertFalse(network.gone)
    }

    @Test
    fun networkThatDidNotReturnEndsTheCheck() = runBlocking {
        var waits = 0
        val network = SteadyNetwork(available, 319) { waits += 1; null }
        assertNull(network.measure { available.value = null })
        assertTrue(network.gone)
        assertNull(network.measure { "ещё" })
        assertEquals(1, waits)
    }

    @Test
    fun mobileFlickerDoesNotRestartBypassOnWifi() {
        val tracker = NetworkChangeTracker<String>()
        assertFalse(tracker.mainChangedOnAvailable("wifi", 1))
        assertFalse(tracker.mainChangedOnAvailable("mobile", 0))
        assertFalse(tracker.mainChangedOnLost("mobile"))
    }

    @Test
    fun realChangeOfMainNetworkRestartsBypass() {
        val tracker = NetworkChangeTracker<String>()
        assertFalse(tracker.mainChangedOnAvailable("mobile", 0))
        assertTrue(tracker.mainChangedOnAvailable("wifi", 1))
        assertFalse(tracker.mainChangedOnLost("mobile"))
        assertFalse(tracker.mainChangedOnLost("wifi"))
        assertTrue(tracker.mainChangedOnAvailable("wifi2", 1))
        assertFalse(tracker.mainChangedOnAvailable("mobile2", 0))
        assertTrue(tracker.mainChangedOnLost("wifi2"))
    }

    @Test
    fun endlessBreaksAreLimited() = runBlocking {
        var runs = 0
        val network = SteadyNetwork(available, 319) { available.value = 320 + runs; 320 + runs }
        assertNull(network.measure { runs += 1; available.value = null })
        assertEquals(SteadyNetwork.ATTEMPTS, runs)
        assertTrue(network.gone)
    }
}
