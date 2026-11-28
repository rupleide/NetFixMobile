package com.rupleide.netfix

import com.rupleide.netfix.core.tgproxy.StaleProxyDetector
import com.rupleide.netfix.core.tgproxy.TgProxyStatsSample
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaleProxyKeyTest {
    private fun stale(raw: String): Boolean {
        val bad = StaleProxyDetector.counter(raw, "bad") ?: return false
        val routed = TgProxyStatsSample.parse(raw)?.routedConnections ?: return false
        return StaleProxyDetector.staleKey(bad, routed)
    }

    @Test
    fun oldSecretWithNothingRoutedIsStale() {
        assertTrue(stale("total=12 active=4 ws=0 tcp_fb=0 cf=0 bad=8 err=0 pool=0/0 up=0.0B down=0.0B"))
    }

    @Test
    fun workingProxyWithFewBadIsNotStale() {
        assertFalse(stale("total=27 active=1 ws=0 tcp_fb=0 cf=18 bad=2 err=0 pool=0/0 up=158.1KB down=10.7MB"))
        assertFalse(stale("total=40 active=3 ws=5 tcp_fb=0 cf=10 bad=9 err=0 pool=0/0 up=1KB down=2MB"))
    }

    @Test
    fun blockedNetworkWithoutBadIsNotStale() {
        assertFalse(stale("total=97 active=29 ws=0 tcp_fb=0 cf=0 bad=0 err=4 pool=0/6 up=0.0B down=0.0B"))
    }
}
