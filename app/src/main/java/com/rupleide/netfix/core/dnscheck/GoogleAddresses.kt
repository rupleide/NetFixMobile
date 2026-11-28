package com.rupleide.netfix.core.dnscheck

import java.net.InetAddress

object GoogleAddresses {
    private val frontEnds = listOf(
        "64.233.160.0/19", "66.102.0.0/20", "66.249.64.0/19", "72.14.192.0/18", "74.125.0.0/16",
        "108.177.0.0/17", "142.250.0.0/15", "172.217.0.0/16", "172.253.0.0/16", "173.194.0.0/16",
        "192.178.0.0/15", "209.85.128.0/17", "216.58.192.0/19", "216.239.32.0/19",
        "2001:4860::/32", "2404:6800::/32", "2607:f8b0::/32", "2800:3f0::/32", "2a00:1450::/32", "2c0f:fb50::/32"
    ).map { cidr ->
        val (base, bits) = cidr.split('/')
        InetAddress.getByName(base).address to bits.toInt()
    }

    fun isGoogleFrontEnd(address: String): Boolean {
        val bytes = runCatching { InetAddress.getByName(address).address }.getOrNull() ?: return false
        return frontEnds.any { (base, bits) -> base.size == bytes.size && matches(bytes, base, bits) }
    }

    private fun matches(address: ByteArray, base: ByteArray, bits: Int): Boolean {
        val whole = bits / 8
        for (i in 0 until whole) if (address[i] != base[i]) return false
        val rest = bits % 8
        if (rest == 0) return true
        val mask = (0xFF shl (8 - rest)) and 0xFF
        return (address[whole].toInt() and mask) == (base[whole].toInt() and mask)
    }
}
