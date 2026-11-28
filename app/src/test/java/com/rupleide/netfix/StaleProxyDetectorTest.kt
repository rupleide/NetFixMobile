package com.rupleide.netfix

import com.rupleide.netfix.core.tgproxy.StaleProxyDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StaleProxyDetectorTest {

    @Test
    fun readsCountersFromCoreStats() {
        val stats = "total=160 active=2 ws=0 tcp_fb=0 cf=51 bad=106 err=0 pool=0/0"
        assertEquals(106L, StaleProxyDetector.counter(stats, "bad"))
        assertEquals(160L, StaleProxyDetector.counter(stats, "total"))
        assertNull(StaleProxyDetector.counter(stats, "missing"))
        assertNull(StaleProxyDetector.counter(null, "bad"))
    }

    @Test
    fun growingBadHandshakesMeanAStaleProxy() {
        assertTrue(StaleProxyDetector.suspected(listOf(100L, 102L, 106L)))
        assertFalse(StaleProxyDetector.suspected(listOf(106L, 106L, 107L)))
        assertFalse(StaleProxyDetector.suspected(listOf(106L)))
    }
}
