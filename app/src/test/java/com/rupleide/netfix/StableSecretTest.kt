package com.rupleide.netfix

import com.rupleide.netfix.core.tgproxy.TgProxyController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StableSecretTest {

    @Test
    fun sameDeviceGetsTheSameSecret() {
        val first = TgProxyController.stableSecretFor("a1b2c3d4e5f60718")
        assertEquals(first, TgProxyController.stableSecretFor("A1B2C3D4E5F60718"))
        assertEquals(32, first!!.length)
        assertNotEquals(first, TgProxyController.stableSecretFor("a1b2c3d4e5f60719"))
    }

    @Test
    fun brokenIdsFallBackToRandom() {
        assertNull(TgProxyController.stableSecretFor(null))
        assertNull(TgProxyController.stableSecretFor(""))
        assertNull(TgProxyController.stableSecretFor("9774d56d682e549c"))
        assertNull(TgProxyController.stableSecretFor("0000000000000000"))
    }
}
