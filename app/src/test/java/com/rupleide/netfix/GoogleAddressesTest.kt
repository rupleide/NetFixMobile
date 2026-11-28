package com.rupleide.netfix

import com.rupleide.netfix.core.dnscheck.GoogleAddresses
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAddressesTest {
    @Test
    fun realGoogleAddressesAreRecognised() {
        assertTrue(GoogleAddresses.isGoogleFrontEnd("142.251.157.4"))
        assertTrue(GoogleAddresses.isGoogleFrontEnd("216.58.211.14"))
        assertTrue(GoogleAddresses.isGoogleFrontEnd("2a00:1450:4010:c05::66"))
    }

    @Test
    fun smartDnsProxiesAreNotGoogle() {
        assertFalse(GoogleAddresses.isGoogleFrontEnd("48.102.213.179"))
        assertFalse(GoogleAddresses.isGoogleFrontEnd("141.133.184.24"))
        assertFalse(GoogleAddresses.isGoogleFrontEnd("104.18.32.47"))
        assertFalse(GoogleAddresses.isGoogleFrontEnd("not an address"))
    }
}
