package com.rupleide.netfix.core.dpibypass

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec

internal fun u16(value: Int): ByteArray = byteArrayOf((value shr 8).toByte(), value.toByte())

object ClientHello {
    private const val HYBRID_KEY_SIZE = 1184
    private val random = SecureRandom()

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { random.nextBytes(it) }

    fun record(host: String): ByteArray {
        val hello = handshake(host, null)
        return byteArrayOf(0x16, 3, 1) + u16(hello.size) + hello
    }

    fun appSizedRecord(host: String): ByteArray {
        val name = host.toByteArray(Charsets.US_ASCII)
        fun extension(type: Int, body: ByteArray) = u16(type) + u16(body.size) + body
        fun protocol(value: String) = byteArrayOf(value.length.toByte()) + value.toByteArray(Charsets.US_ASCII)
        val hybridShare = u16(0x11ec) + u16(HYBRID_KEY_SIZE + 32) + ByteArray(HYBRID_KEY_SIZE) + randomBytes(32)
        val plainShare = u16(0x1d) + u16(32) + randomBytes(32)
        val shares = hybridShare + plainShare
        val protocols = protocol("h2") + protocol("http/1.1")
        val extensions = extension(0x2b, byteArrayOf(4, 3, 4, 3, 3)) +
            extension(0x0a, u16(6) + u16(0x11ec) + u16(0x1d) + u16(0x17)) +
            extension(0x0d, u16(8) + u16(0x0403) + u16(0x0804) + u16(0x0401) + u16(0x0503)) +
            extension(0x10, u16(protocols.size) + protocols) +
            extension(0x33, u16(shares.size) + shares) +
            extension(0x2d, byteArrayOf(1, 1)) +
            extension(0x00, u16(name.size + 3) + byteArrayOf(0) + u16(name.size) + name)
        val ciphers = listOf(0x1301, 0x1302, 0x1303, 0xc02f, 0xc030).map(::u16).reduce(ByteArray::plus)
        val body = byteArrayOf(3, 3) + randomBytes(32) + byteArrayOf(32) + randomBytes(32) +
            u16(ciphers.size) + ciphers + byteArrayOf(1, 0) + u16(extensions.size) + extensions
        val hello = byteArrayOf(1, 0) + u16(body.size) + body
        return byteArrayOf(0x16, 3, 1) + u16(hello.size) + hello
    }

    fun handshake(host: String, quicSourceId: ByteArray?): ByteArray {
        val name = host.toByteArray(Charsets.US_ASCII)
        val extensions = ByteArrayOutputStream()
        fun add(type: Int, body: ByteArray) {
            extensions.write(u16(type) + u16(body.size) + body)
        }
        add(0x00, u16(name.size + 3) + byteArrayOf(0) + u16(name.size) + name)
        add(0x0a, u16(2) + u16(0x17))
        add(0x0d, u16(12) + listOf(0x0403, 0x0804, 0x0401, 0x0503, 0x0805, 0x0806).map(::u16).reduce(ByteArray::plus))
        val protocol = (if (quicSourceId != null) "h3" else "http/1.1").toByteArray(Charsets.US_ASCII)
        add(0x10, u16(protocol.size + 1) + byteArrayOf(protocol.size.toByte()) + protocol)
        add(0x2b, byteArrayOf(2, 3, 4))
        val share = publicPoint()
        add(0x33, u16(share.size + 4) + u16(0x17) + u16(share.size) + share)
        if (quicSourceId != null) add(0x39, transportParameters(quicSourceId))
        val list = extensions.toByteArray()
        val sessionId = if (quicSourceId != null) ByteArray(0) else randomBytes(32)
        val body = byteArrayOf(3, 3) + randomBytes(32) + byteArrayOf(sessionId.size.toByte()) + sessionId +
            u16(2) + u16(0x1301) + byteArrayOf(1, 0) + u16(list.size) + list
        return byteArrayOf(1, 0) + u16(body.size) + body
    }

    private fun transportParameters(sourceId: ByteArray): ByteArray {
        val large = byteArrayOf(0x80.toByte(), 0x10, 0, 0)
        val streams = byteArrayOf(0x40, 0x64)
        fun parameter(id: Int, value: ByteArray) = byteArrayOf(id.toByte(), value.size.toByte()) + value
        return parameter(0x01, byteArrayOf(0x67, 0x10)) + parameter(0x04, large) + parameter(0x05, large) +
            parameter(0x06, large) + parameter(0x07, large) + parameter(0x08, streams) + parameter(0x09, streams) +
            parameter(0x0f, sourceId)
    }

    private fun publicPoint(): ByteArray {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        val point = (generator.generateKeyPair().public as ECPublicKey).w
        return byteArrayOf(4) + fixed(point.affineX) + fixed(point.affineY)
    }

    private fun fixed(value: BigInteger): ByteArray {
        val raw = value.toByteArray()
        return if (raw.size >= 32) raw.copyOfRange(raw.size - 32, raw.size) else ByteArray(32 - raw.size) + raw
    }
}
