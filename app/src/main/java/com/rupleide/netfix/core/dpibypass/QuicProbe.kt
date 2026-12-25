package com.rupleide.netfix.core.dpibypass

import com.rupleide.netfix.core.debug.YoutubeTrace
import java.io.DataInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

object QuicProbe {
    const val DEFAULT_HOST = "redirector.googlevideo.com"
    private const val ATTEMPTS = 3
    private const val ATTEMPT_MS = 800
    private const val CONTROL_TIMEOUT_MS = 2_000
    private const val INITIAL_SIZE = 1200
    private const val ID_SIZE = 8
    private const val TAG_SIZE = 16
    private const val PACKET_NUMBER_SIZE = 4

    private val salt = hex("38762cf7f55934b34d179ae6a4c80cadccbb7f0a")

    fun hex(text: String): ByteArray = ByteArray(text.length / 2) { text.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    class Keys(val key: ByteArray, val iv: ByteArray, val header: ByteArray)

    fun clientKeys(destinationId: ByteArray): Keys {
        val client = expand(hmac(salt, destinationId), "client in", 32)
        return Keys(expand(client, "quic key", 16), expand(client, "quic iv", 12), expand(client, "quic hp", 16))
    }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run {
            init(SecretKeySpec(key, "HmacSHA256"))
            doFinal(data)
        }

    private fun expand(secret: ByteArray, label: String, size: Int): ByteArray {
        val full = "tls13 $label".toByteArray(Charsets.US_ASCII)
        return hmac(secret, u16(size) + byteArrayOf(full.size.toByte()) + full + byteArrayOf(0, 1)).copyOf(size)
    }

    private fun longLength(value: Int): ByteArray = u16(value or 0x4000)

    fun initialPacket(host: String, destinationId: ByteArray, sourceId: ByteArray, number: Int, hello: ByteArray): ByteArray {
        val keys = clientKeys(destinationId)
        val header = byteArrayOf((0xC0 or (PACKET_NUMBER_SIZE - 1)).toByte(), 0, 0, 0, 1) +
            byteArrayOf(destinationId.size.toByte()) + destinationId +
            byteArrayOf(sourceId.size.toByte()) + sourceId + byteArrayOf(0)
        val numberOffset = header.size + 2
        val payloadSize = INITIAL_SIZE - numberOffset - PACKET_NUMBER_SIZE - TAG_SIZE
        val frame = byteArrayOf(6, 0) + longLength(hello.size) + hello
        require(frame.size <= payloadSize) { "ClientHello для $host не помещается в пакет" }
        val packetNumber = byteArrayOf(0, 0, 0, number.toByte())
        val open = header + longLength(PACKET_NUMBER_SIZE + payloadSize + TAG_SIZE) + packetNumber
        val nonce = keys.iv.copyOf()
        nonce[nonce.size - 1] = (nonce.last().toInt() xor number).toByte()
        val sealed = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keys.key, "AES"), GCMParameterSpec(TAG_SIZE * 8, nonce))
            updateAAD(open)
            doFinal(frame.copyOf(payloadSize))
        }
        val packet = open + sealed
        val mask = Cipher.getInstance("AES/ECB/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(keys.header, "AES"))
            doFinal(packet, numberOffset + 4, 16)
        }
        packet[0] = (packet[0].toInt() xor (mask[0].toInt() and 0x0F)).toByte()
        for (index in 0 until PACKET_NUMBER_SIZE) {
            packet[numberOffset + index] = (packet[numberOffset + index].toInt() xor mask[index + 1].toInt()).toByte()
        }
        return packet
    }

    fun isServerReply(packet: ByteArray, sourceId: ByteArray): Boolean {
        if (packet.size < 6 + sourceId.size || packet[0].toInt() and 0x80 == 0) return false
        val versionOne = packet[1].toInt() == 0 && packet[2].toInt() == 0 && packet[3].toInt() == 0 && packet[4].toInt() == 1
        return versionOne && packet[5].toInt() == sourceId.size && packet.copyOfRange(6, 6 + sourceId.size).contentEquals(sourceId)
    }

    fun answers(socksPort: Int, host: String): Boolean? = askServer(socksPort, host).also { answered ->
        YoutubeTrace.log("проба QUIC $host: ${when (answered) { true -> "отвечает"; false -> "не отвечает"; null -> "проверить не вышло" }}")
    }

    private fun askServer(socksPort: Int, host: String): Boolean? {
        val target = try {
            InetAddress.getAllByName(host).filterIsInstance<Inet4Address>().firstOrNull()
        } catch (_: Exception) {
            null
        } ?: return null
        return try {
            Socket().use { control ->
                control.soTimeout = CONTROL_TIMEOUT_MS
                control.connect(InetSocketAddress("127.0.0.1", socksPort), CONTROL_TIMEOUT_MS)
                val relay = InetSocketAddress("127.0.0.1", openRelay(control))
                val prefix = byteArrayOf(0, 0, 0, 1) + target.address + u16(443)
                exchange(relay, prefix, host)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun openRelay(control: Socket): Int {
        val output = control.getOutputStream()
        val input = DataInputStream(control.getInputStream())
        output.write(byteArrayOf(5, 1, 0))
        val greeting = ByteArray(2).also { input.readFully(it) }
        check(greeting[1].toInt() == 0) { "SOCKS не принял подключение" }
        output.write(byteArrayOf(5, 3, 0, 1, 0, 0, 0, 0, 0, 0))
        val head = ByteArray(4).also { input.readFully(it) }
        check(head[1].toInt() == 0) { "SOCKS не открыл UDP" }
        input.readFully(ByteArray(if (head[3].toInt() == 4) 16 else 4))
        return input.readUnsignedShort()
    }

    fun exchange(server: InetSocketAddress, prefix: ByteArray, host: String): Boolean {
        val destinationId = ClientHello.randomBytes(ID_SIZE)
        val sourceId = ClientHello.randomBytes(ID_SIZE)
        val hello = ClientHello.handshake(host, sourceId)
        DatagramSocket().use { socket ->
            val buffer = ByteArray(2048)
            for (attempt in 0 until ATTEMPTS) {
                val packet = prefix + initialPacket(host, destinationId, sourceId, attempt, hello)
                socket.send(DatagramPacket(packet, packet.size, server))
                val deadline = System.nanoTime() + ATTEMPT_MS * 1_000_000L
                while (true) {
                    val left = ((deadline - System.nanoTime()) / 1_000_000).toInt()
                    if (left <= 0) break
                    socket.soTimeout = left
                    val reply = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(reply)
                    } catch (_: SocketTimeoutException) {
                        break
                    }
                    if (reply.length > prefix.size && isServerReply(buffer.copyOfRange(prefix.size, reply.length), sourceId)) return true
                }
            }
        }
        return false
    }
}
