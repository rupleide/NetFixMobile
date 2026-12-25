package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.NetworkChangeTracker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkChangeTrackerTest {

    @Test
    fun firstNetworkDoesNotRestart() {
        assertFalse(NetworkChangeTracker<String>().onAvailable("wifi", true))
    }

    @Test
    fun switchingNetworkRestartsInBothModes() {
        listOf(true, false).forEach { afterLoss ->
            val tracker = NetworkChangeTracker<String>()
            tracker.onAvailable("wifi", afterLoss)
            assertTrue(tracker.onAvailable("mobile", afterLoss))
        }
    }

    @Test
    fun networkReturnRestartsOnlyInNewMode() {
        listOf(true, false).forEach { afterLoss ->
            val tracker = NetworkChangeTracker<String>()
            tracker.onAvailable("wifi", afterLoss)
            assertFalse(tracker.onLost("wifi", afterLoss))
            assertTrue(tracker.onAvailable("mobile", afterLoss) == afterLoss)
        }
    }

    @Test
    fun losingCurrentNetworkFallsBackToRemainingOne() {
        listOf(true, false).forEach { afterLoss ->
            val tracker = NetworkChangeTracker<String>()
            tracker.onAvailable("mobile", afterLoss)
            tracker.onAvailable("wifi", afterLoss)
            assertTrue(tracker.onLost("wifi", afterLoss) == afterLoss)
        }
    }

    @Test
    fun losingUnusedOrUnknownNetworkIsIgnored() {
        val tracker = NetworkChangeTracker<String>()
        tracker.onAvailable("mobile", true)
        tracker.onAvailable("wifi", true)
        assertFalse(tracker.onLost("mobile", true))
        assertFalse(tracker.onLost("vpn", true))
    }
}
