package com.rupleide.netfix.core.dpibypass

import com.rupleide.netfix.core.debug.YoutubeTrace
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.Proxy

object VideoSpeed {
    const val MAX_BYTES = 4 * 1024 * 1024
    const val MAX_MS = 4_000L
    private const val WARM_BYTES = 256 * 1024
    private const val STEADY_BYTES = 512 * 1024
    private const val READ_TIMEOUT_MS = 4_000

    class Sample(val bytes: Int, val firstByteMs: Long, val kbps: Long)

    fun measure(proxy: Proxy, timeoutMs: Int, secureResolveFallback: Boolean, playerApiFallback: Boolean): StreamProbeResult {
        val url = try {
            StreamChunkProbe.streamLinks(proxy, timeoutMs, {}, {}, playerApiFallback, secureResolveFallback) {}?.steadyUrl
        } catch (_: Exception) {
            null
        }
        val sample = url?.let { sampleFrom(it, proxy, timeoutMs, secureResolveFallback) }
            ?: url?.let(StreamChunkProbe::fallbackNodeUrl)?.let { sampleFrom(it, proxy, timeoutMs, secureResolveFallback) }
        if (sample == null) {
            return StreamChunkProbe.probe(proxy, timeoutMs, {}, {}, secureResolveFallback, playerApiFallback).copy(speedKbps = 0L)
        }
        YoutubeTrace.log("скорость видео: ${sample.kbps} КБ/с, получено ${sample.bytes / 1024} КБ, первый байт ${sample.firstByteMs} мс")
        return StreamProbeResult(true, sample.firstByteMs, sample.kbps, sample.bytes, null)
    }

    private fun sampleFrom(url: String, proxy: Proxy, timeoutMs: Int, secureResolveFallback: Boolean): Sample? {
        val first = try {
            return sample(url, proxy, timeoutMs, resolved = false)
        } catch (error: Exception) {
            error
        }
        YoutubeTrace.log("скорость видео не замерена: ${YoutubeTrace.reason(first)}")
        if (!secureResolveFallback || !ScanResolve.isHostUnreachable(first)) return null
        return runCatching { sample(url, proxy, timeoutMs, resolved = true) }.getOrNull()
    }

    internal fun sample(url: String, proxy: Proxy, timeoutMs: Int, resolved: Boolean): Sample? {
        val started = System.nanoTime()
        val connection: HttpURLConnection = ScanResolve.open(url, proxy, resolved)
        return try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = READ_TIMEOUT_MS
            connection.setRequestProperty("Range", "bytes=0-${MAX_BYTES - 1}")
            connection.setRequestProperty("User-Agent", StreamChunkProbe.USER_AGENT)
            connection.setRequestProperty("Connection", "close")
            if (connection.responseCode !in 200..299) null else read(connection.inputStream) { (System.nanoTime() - started) / 1_000_000 }
        } finally {
            connection.disconnect()
        }
    }

    internal fun read(input: InputStream, now: () -> Long): Sample? {
        val buffer = ByteArray(16_384)
        var received = 0
        var firstAt = -1L
        var firstBytes = 0
        var warmAt = -1L
        var warmBytes = 0
        while (received < MAX_BYTES && (firstAt < 0 || now() - firstAt < MAX_MS)) {
            val count = try {
                input.read(buffer, 0, minOf(buffer.size, MAX_BYTES - received))
            } catch (error: IOException) {
                if (received == 0) throw error
                break
            }
            if (count < 0) break
            received += count
            if (firstAt < 0) {
                firstAt = now()
                firstBytes = received
            }
            if (warmAt < 0 && received >= WARM_BYTES) {
                warmAt = now()
                warmBytes = received
            }
        }
        if (received == 0) return null
        val end = now()
        val steady = warmAt >= 0 && received - warmBytes >= STEADY_BYTES
        val bytes = if (steady) received - warmBytes else received - firstBytes
        val spent = maxOf(end - (if (steady) warmAt else firstAt), 1L)
        return Sample(received, firstAt, bytes.toLong() * 1000 / 1024 / spent).takeIf { it.kbps > 0 }
    }
}
