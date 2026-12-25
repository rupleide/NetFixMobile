package com.rupleide.netfix.core.dpibypass

import com.rupleide.netfix.core.debug.YoutubeTrace
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL

data class StreamLinks(val chunkUrl: String, val steadyUrl: String?, val steadyBytes: Long) {
    val hosts: List<String>
        get() = listOfNotNull(chunkUrl, StreamChunkProbe.fallbackNodeUrl(chunkUrl)).map { URL(it).host }.distinct()
}

data class StreamProbeResult(
    val loaded: Boolean,
    val firstByteMs: Long,
    val speedKbps: Long,
    val bytes: Int,
    val failure: String?,
    val viaFallback: Boolean = false,
    val fallbackBytes: Int? = null
) {
    companion object {
        fun failed(reason: String) = StreamProbeResult(false, -1L, 0L, 0, reason)
    }
}

object StreamChunkProbe {
    const val PROBE_VIDEO_ID = "jNQXAC9IVRw"
    const val CHUNK_BYTES = 131_072
    const val LONG_VIDEO_ID = "dQw4w9WgXcQ"
    private const val STEADY_MIN_BYTES = 6L * 1024 * 1024
    private const val PLAYER_URL = "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"
    private const val PLAYER_API_URL = "https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false"
    private const val CLIENT_NAME = "IOS"
    private const val CLIENT_ID = "5"
    private const val CLIENT_VERSION = "20.10.4"
    internal const val USER_AGENT = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
    private const val MIN_PING_MS = 20L

    fun playerRequestBody(videoId: String = PROBE_VIDEO_ID): String {
        val client = JSONObject()
            .put("clientName", CLIENT_NAME)
            .put("clientVersion", CLIENT_VERSION)
            .put("deviceMake", "Apple")
            .put("deviceModel", "iPhone16,2")
            .put("osName", "iPhone")
            .put("osVersion", "18.3.2.22D82")
            .put("hl", "en")
            .put("gl", "US")
        return JSONObject()
            .put("videoId", videoId)
            .put("context", JSONObject().put("client", client))
            .toString()
    }

    fun pickChunkUrl(playerResponse: String): String? {
        val root = JSONObject(playerResponse)
        val status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status != "OK") return null
        val formats = root.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats") ?: return null
        var bestUrl: String? = null
        var bestBitrate = Long.MAX_VALUE
        for (i in 0 until formats.length()) {
            val format = formats.optJSONObject(i) ?: continue
            val url = format.optString("url")
            val length = format.optString("contentLength").toLongOrNull() ?: 0L
            val bitrate = format.optLong("bitrate", Long.MAX_VALUE)
            val isVideo = format.optString("mimeType").startsWith("video/")
            if (isVideo && url.isNotEmpty() && length >= CHUNK_BYTES && bitrate < bestBitrate) {
                bestUrl = url
                bestBitrate = bitrate
            }
        }
        return bestUrl
    }

    fun pickLinks(playerResponse: String): StreamLinks? {
        val chunkUrl = pickChunkUrl(playerResponse) ?: return null
        val formats = JSONObject(playerResponse).optJSONObject("streamingData")?.optJSONArray("adaptiveFormats")
        val steady = (0 until (formats?.length() ?: 0))
            .mapNotNull { formats?.optJSONObject(it) }
            .filter { it.optString("mimeType").startsWith("video/") && it.optString("url").isNotEmpty() }
            .map { it.optString("url") to (it.optString("contentLength").toLongOrNull() ?: 0L) }
            .filter { it.second >= STEADY_MIN_BYTES }
            .minByOrNull { it.second }
        return StreamLinks(chunkUrl, steady?.first, steady?.second ?: 0L)
    }

    fun streamLinks(
        proxy: Proxy,
        timeoutMs: Int,
        register: (HttpURLConnection) -> Unit,
        unregister: (HttpURLConnection) -> Unit,
        playerApiFallback: Boolean,
        secureResolveFallback: Boolean,
        onFailure: (String) -> Unit
    ): StreamLinks? {
        fun request(resolved: Boolean) =
            requestFromPlayer(proxy, timeoutMs, register, unregister, resolved, playerApiFallback, onFailure, LONG_VIDEO_ID, ::pickLinks)
        return try {
            request(resolved = false)
        } catch (error: Exception) {
            if (!secureResolveFallback || !ScanResolve.isHostUnreachable(error)) throw error
            request(resolved = true)
        }
    }

    fun score(reachableHosts: Int, stream: StreamProbeResult?): Double {
        val hostsPart = reachableHosts * 100.0
        if (stream == null || !stream.loaded) return hostsPart
        if (stream.viaFallback) {
            return hostsPart + 1000.0 / (maxOf(stream.firstByteMs, MIN_PING_MS) + APP_FALLBACK_WAIT_MS) + stream.speedKbps * 0.5 * FALLBACK_SPEED_WEIGHT
        }
        return hostsPart + 1000.0 / maxOf(stream.firstByteMs, MIN_PING_MS) + stream.speedKbps * 0.5
    }

    private const val APP_FALLBACK_WAIT_MS = 4_000L
    private const val FALLBACK_SPEED_WEIGHT = 0.2

    fun probe(
        proxy: Proxy,
        timeoutMs: Int,
        register: (HttpURLConnection) -> Unit,
        unregister: (HttpURLConnection) -> Unit,
        secureResolveFallback: Boolean = false,
        playerApiFallback: Boolean = false
    ): StreamProbeResult {
        val first = probeOnce(proxy, timeoutMs, register, unregister, resolved = false, playerApiFallback)
        if (first.loaded || !secureResolveFallback || !ScanResolve.isHostUnreachable(first.failure)) return first
        val again = probeOnce(proxy, timeoutMs, register, unregister, resolved = true, playerApiFallback)
        return if (again.loaded) again else first
    }

    private fun probeOnce(proxy: Proxy, timeoutMs: Int, register: (HttpURLConnection) -> Unit, unregister: (HttpURLConnection) -> Unit, resolved: Boolean, playerApiFallback: Boolean): StreamProbeResult {
        val chunkUrl = try {
            requestChunkUrl(proxy, timeoutMs, register, unregister, resolved, playerApiFallback)
        } catch (e: Exception) {
            return StreamProbeResult.failed("player: $e")
        } ?: return StreamProbeResult.failed("player: нет ссылки на поток")
        val primary = downloadChunk(chunkUrl, proxy, timeoutMs, register, unregister, resolved)
        if (primary.loaded) return primary
        val fallback = fallbackNodeUrl(chunkUrl) ?: return primary
        val retried = downloadChunk(fallback, proxy, timeoutMs, register, unregister, resolved)
        return if (retried.loaded) retried.copy(viaFallback = true) else primary.copy(fallbackBytes = retried.bytes)
    }

    fun fallbackNodeUrl(chunkUrl: String): String? {
        val query = chunkUrl.substringAfter('?', "")
        val params = query.split('&').mapNotNull { pair ->
            val key = pair.substringBefore('=', "")
            if (key.isEmpty()) null else key to java.net.URLDecoder.decode(pair.substringAfter('=', ""), "UTF-8")
        }.toMap()
        val nodes = params["mn"]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: return null
        val backupNode = nodes.getOrNull(1) ?: return null
        val serverIndex = params["fvip"]?.toIntOrNull() ?: return null
        val path = chunkUrl.substringAfter("://").substringAfter('/', "")
        return "https://rr$serverIndex---$backupNode.googlevideo.com/$path"
    }

    fun streamUrl(proxy: Proxy, timeoutMs: Int, onFailure: (String) -> Unit): String? =
        try {
            requestChunkUrl(proxy, timeoutMs, {}, {}, resolved = false, playerApiFallback = true, onFailure = onFailure)
        } catch (error: Exception) {
            onFailure(error.javaClass.simpleName)
            null
        }

    private fun requestChunkUrl(proxy: Proxy, timeoutMs: Int, register: (HttpURLConnection) -> Unit, unregister: (HttpURLConnection) -> Unit, resolved: Boolean, playerApiFallback: Boolean, onFailure: ((String) -> Unit)? = null): String? =
        requestFromPlayer(proxy, timeoutMs, register, unregister, resolved, playerApiFallback, onFailure, PROBE_VIDEO_ID, ::pickChunkUrl)

    private fun <T : Any> requestFromPlayer(proxy: Proxy, timeoutMs: Int, register: (HttpURLConnection) -> Unit, unregister: (HttpURLConnection) -> Unit, resolved: Boolean, playerApiFallback: Boolean, onFailure: ((String) -> Unit)?, videoId: String, pick: (String) -> T?): T? {
        val playerUrls = if (playerApiFallback) listOf(PLAYER_URL, PLAYER_API_URL) else listOf(PLAYER_URL)
        var firstError: Exception? = null
        playerUrls.forEach { playerUrl ->
            val host = playerUrl.substringAfter("://").substringBefore('/')
            val report = onFailure?.let { report -> { reason: String -> report(if (playerUrls.size > 1) "$host: $reason" else reason) } }
            try {
                requestChunkUrlFrom(playerUrl, proxy, timeoutMs, register, unregister, resolved, report, videoId, pick)?.let { return it }
            } catch (e: Exception) {
                YoutubeTrace.log("плеер $host ${YoutubeTrace.way(proxy)}: ${YoutubeTrace.reason(e)}")
                if (firstError == null) firstError = e
                if (playerUrls.size > 1) report?.invoke(e.javaClass.simpleName)
            }
        }
        firstError?.let { throw it }
        return null
    }

    fun download(
        chunkUrl: String,
        proxy: Proxy,
        timeoutMs: Int,
        bytes: Int,
        offset: Long = 0L,
        register: (HttpURLConnection) -> Unit = {},
        unregister: (HttpURLConnection) -> Unit = {},
        resolved: Boolean = false
    ): StreamProbeResult =
        downloadChunk(chunkUrl, proxy, timeoutMs, register, unregister, resolved, bytes, offset)

    private fun <T : Any> requestChunkUrlFrom(playerUrl: String, proxy: Proxy, timeoutMs: Int, register: (HttpURLConnection) -> Unit, unregister: (HttpURLConnection) -> Unit, resolved: Boolean, onFailure: ((String) -> Unit)?, videoId: String, pick: (String) -> T?): T? {
        val host = playerUrl.substringAfter("://").substringBefore('/')
        val started = System.nanoTime()
        val connection = ScanResolve.open(playerUrl, proxy, resolved)
        register(connection)
        try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("X-YouTube-Client-Name", CLIENT_ID)
            connection.setRequestProperty("X-YouTube-Client-Version", CLIENT_VERSION)
            connection.setRequestProperty("Connection", "close")
            connection.outputStream.use { it.write(playerRequestBody(videoId).toByteArray()) }
            val code = connection.responseCode
            if (code !in 200..299) {
                YoutubeTrace.log("плеер $host ${YoutubeTrace.way(proxy)}: HTTP $code")
                onFailure?.invoke("HTTP $code")
                return null
            }
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            if (YoutubeTrace.enabled) YoutubeTrace.log("плеер $host ${YoutubeTrace.way(proxy)}: ${describePlayer(response)}, ${(System.nanoTime() - started) / 1_000_000} мс")
            val url = pick(response)
            if (url == null && onFailure != null) {
                val status = JSONObject(response).optJSONObject("playabilityStatus")?.optString("status").orEmpty()
                onFailure(when {
                    status == "OK" -> "в ответе нет подходящей видеодорожки"
                    status.matches(Regex("[A-Z_]{1,40}")) -> "статус плеера $status"
                    else -> "в ответе нет распознанного статуса плеера"
                })
            }
            return url
        } finally {
            unregister(connection)
            connection.disconnect()
        }
    }

    internal fun describePlayer(response: String): String = try {
        val root = JSONObject(response)
        val status = root.optJSONObject("playabilityStatus")
        val formats = root.optJSONObject("streamingData")?.optJSONArray("adaptiveFormats")
        val withLinks = (0 until (formats?.length() ?: 0)).count { !formats?.optJSONObject(it)?.optString("url").isNullOrEmpty() }
        val why = status?.optString("reason").orEmpty().take(100)
        "статус ${status?.optString("status").orEmpty().ifEmpty { "не указан" }}${if (why.isEmpty()) "" else " ($why)"}, дорожек ${formats?.length() ?: 0}, со ссылкой $withLinks"
    } catch (_: Exception) {
        "ответ не разобран, ${response.length} символов"
    }

    private fun downloadChunk(chunkUrl: String, proxy: Proxy, timeoutMs: Int, register: (HttpURLConnection) -> Unit, unregister: (HttpURLConnection) -> Unit, resolved: Boolean, chunkBytes: Int = CHUNK_BYTES, offset: Long = 0L): StreamProbeResult {
        val started = System.nanoTime()
        val result = loadChunk(chunkUrl, proxy, timeoutMs, register, unregister, resolved, chunkBytes, offset)
        if (YoutubeTrace.enabled) {
            val host = chunkUrl.substringAfter("://").substringBefore('/')
            val outcome = if (result.loaded) "загружено, ${result.speedKbps} КБ/с" else "⚠ не загружено: ${result.failure}"
            YoutubeTrace.log(
                "проба видео $host ${YoutubeTrace.way(proxy)}${if (resolved) ", адрес из DoH" else ""}: $outcome, " +
                    "${result.bytes / 1024} из ${chunkBytes / 1024} КБ с ${offset / 1024} КБ, первый байт ${result.firstByteMs} мс, всего ${(System.nanoTime() - started) / 1_000_000} мс"
            )
        }
        return result
    }

    private fun loadChunk(chunkUrl: String, proxy: Proxy, timeoutMs: Int, register: (HttpURLConnection) -> Unit, unregister: (HttpURLConnection) -> Unit, resolved: Boolean, chunkBytes: Int, offset: Long): StreamProbeResult {
        val connection = try {
            ScanResolve.open(chunkUrl, proxy, resolved)
        } catch (e: Exception) {
            return StreamProbeResult.failed("подготовка запроса: ${e.javaClass.simpleName}")
        }
        register(connection)
        var received = 0
        var firstByteMs = -1L
        var responseCode: Int? = null
        try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.setRequestProperty("Range", "bytes=$offset-${offset + chunkBytes - 1}")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Connection", "close")
            val started = System.nanoTime()
            val code = connection.responseCode
            responseCode = code
            if (code !in 200..299) return StreamProbeResult.failed("HTTP $code")
            val body = connection.inputStream
            val buffer = ByteArray(16_384)
            while (received < chunkBytes) {
                val read = body.read(buffer, 0, minOf(buffer.size, chunkBytes - received))
                if (read == -1) break
                if (firstByteMs < 0) firstByteMs = (System.nanoTime() - started) / 1_000_000
                received += read
            }
            val totalMs = maxOf((System.nanoTime() - started) / 1_000_000, 1L)
            if (received < chunkBytes) {
                return StreamProbeResult(false, firstByteMs, 0L, received, "тело HTTP $code закончилось на $received из $chunkBytes байт")
            }
            val speedKbps = received.toLong() * 1000 / 1024 / totalMs
            return StreamProbeResult(true, firstByteMs, speedKbps, received, null)
        } catch (e: Exception) {
            YoutubeTrace.log("ошибка при загрузке видео: ${YoutubeTrace.reason(e)}")
            val stage = responseCode?.let { "чтение тела HTTP $it" } ?: "до ответа HTTP"
            return StreamProbeResult(false, firstByteMs, 0L, received, "$stage: ${e.javaClass.simpleName}")
        } finally {
            unregister(connection)
            connection.disconnect()
        }
    }
}
