package com.rupleide.netfix.core.dpibypass

import android.content.Context
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.YoutubeTrace
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

object VideoTargets {
    private const val LINK_TTL_MS = 30L * 60 * 1000
    private const val REFUSAL_PAUSE_MS = 10L * 60 * 1000
    private const val RENEW_PAUSE_MS = 40L * 1000
    private const val HOSTS_KEY = "scan_live_video_hosts"

    private class Target(val links: StreamLinks, val networkId: String, val at: Long)

    @Volatile
    private var target: Target? = null

    @Volatile
    private var refusal: Pair<String, Long>? = null

    @Volatile
    private var renewal: Pair<String, Long>? = null

    fun forget() {
        target = null
    }

    fun networkId(context: Context, kind: NetworkKind?): String =
        "${kind?.preferenceSuffix}|${kind?.let { context.networkIdentity(it) }.orEmpty()}"

    fun cached(networkId: String, now: Long = System.currentTimeMillis()): StreamLinks? =
        target?.takeIf { it.networkId == networkId && now - it.at < LINK_TTL_MS }?.links

    fun refusalReason(networkId: String): String? =
        refusal?.takeIf { it.first == networkId && System.currentTimeMillis() - it.second < REFUSAL_PAUSE_MS }
            ?.let { "YouTube не дал ссылку на ролик" }

    @Synchronized
    fun links(
        context: Context,
        networkId: String,
        proxy: Proxy,
        timeoutMs: Int,
        register: (HttpURLConnection) -> Unit = {},
        unregister: (HttpURLConnection) -> Unit = {}
    ): StreamLinks? {
        cached(networkId)?.let { return it }
        if (refusalReason(networkId) != null) return null
        val prefs = context.getPreferences()
        var refused = false
        val found = try {
            StreamChunkProbe.streamLinks(
                proxy, timeoutMs, register, unregister,
                playerApiFallback = CompatibilityManager.playerApiFallbackEnabled(prefs),
                secureResolveFallback = CompatibilityManager.scanSecureResolveEnabled(prefs)
            ) { reason -> if ("статус плеера" in reason) refused = true }
        } catch (_: Exception) {
            null
        }
        YoutubeTrace.log(if (found == null) "ссылка на ролик не получена" else "ссылка на ролик получена, серверы ${found.hosts.joinToString()}, длинная дорожка ${found.steadyBytes / 1024} КБ")
        if (found == null) {
            if (refused) refusal = networkId to System.currentTimeMillis()
            return null
        }
        refusal = null
        target = Target(found, networkId, System.currentTimeMillis())
        prefs.edit().putString("${HOSTS_KEY}_$networkId", found.hosts.joinToString(",")).apply()
        return found
    }

    fun mayRenew(networkId: String, now: Long = System.currentTimeMillis()): Boolean =
        renewal?.let { it.first != networkId || now - it.second >= RENEW_PAUSE_MS } ?: true

    @Synchronized
    fun renew(
        context: Context,
        networkId: String,
        proxy: Proxy,
        timeoutMs: Int,
        register: (HttpURLConnection) -> Unit = {},
        unregister: (HttpURLConnection) -> Unit = {}
    ): StreamLinks? {
        if (!mayRenew(networkId) || refusalReason(networkId) != null) return null
        renewal = networkId to System.currentTimeMillis()
        val earlier = target
        target = null
        val fresh = links(context, networkId, proxy, timeoutMs, register, unregister)
        if (fresh == null) {
            target = earlier
            refusal = null
        }
        return fresh
    }

    fun liveHosts(context: Context, networkId: String): List<String> =
        cached(networkId)?.hosts
            ?: context.getPreferences().getString("${HOSTS_KEY}_$networkId", null)?.split(',')?.filter { it.isNotBlank() }.orEmpty()
}

class VideoProbe(
    private val context: Context,
    private val networkId: String,
    private val register: (HttpURLConnection) -> Unit = {},
    private val unregister: (HttpURLConnection) -> Unit = {}
) {
    private val resolveFallback: Boolean
        get() = CompatibilityManager.scanSecureResolveEnabled(context.getPreferences())

    private fun socks(port: Int) = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port))

    private fun download(url: String, proxy: Proxy, bytes: Int, offset: Long = 0): StreamProbeResult {
        val first = StreamChunkProbe.download(url, proxy, CHUNK_TIMEOUT_MS, bytes, offset, register, unregister)
        if (first.loaded || !resolveFallback || !ScanResolve.isHostUnreachable(first.failure)) return first
        return StreamChunkProbe.download(url, proxy, CHUNK_TIMEOUT_MS, bytes, offset, register, unregister, resolved = true)
    }

    fun check(port: Int): VideoReport = checkVideo(port).also { report ->
        YoutubeTrace.log("итог пробы: ${report.detailText}${report.reason?.let { ", причина: $it" } ?: ""}")
    }

    private fun checkVideo(port: Int): VideoReport {
        val proxy = socks(port)
        val cover = coverLoads(proxy)
        val links = VideoTargets.links(context, networkId, proxy, LINK_TIMEOUT_MS, register, unregister)
            ?: return VideoReport(VideoState.Unknown, coverOk = cover, reason = VideoTargets.refusalReason(networkId) ?: "ссылку на ролик получить не вышло")
        val first = checkLinks(links, proxy, cover)
        if (first.state == VideoState.Loaded) return first
        if (first.state == VideoState.Unknown) {
            VideoTargets.forget()
            val fresh = VideoTargets.links(context, networkId, proxy, LINK_TIMEOUT_MS, register, unregister) ?: return first
            return checkLinks(fresh, proxy, cover)
        }
        val renewed = if (first.state == VideoState.Failed) {
            VideoTargets.renew(context, networkId, proxy, LINK_TIMEOUT_MS, register, unregister)
        } else null
        renewed?.let { YoutubeTrace.log("серверы видео молчат, проверяю по новой ссылке: ${it.hosts.joinToString()}") }
        val second = checkLinks(renewed ?: links, proxy, cover)
        return if (second.rank > first.rank) second else first
    }

    private fun checkLinks(links: StreamLinks, proxy: Proxy, cover: Boolean): VideoReport {
        val primary = download(links.chunkUrl, proxy, StreamChunkProbe.CHUNK_BYTES)
        val backup = if (primary.loaded) null else StreamChunkProbe.fallbackNodeUrl(links.chunkUrl)
            ?.let { download(it, proxy, StreamChunkProbe.CHUNK_BYTES) }
        return VideoReport.of(primary, backup, cover)
    }

    private fun coverLoads(proxy: Proxy): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(COVER_URL).openConnection(proxy) as HttpURLConnection
            register(connection)
            connection.connectTimeout = COVER_TIMEOUT_MS
            connection.readTimeout = COVER_TIMEOUT_MS
            connection.setRequestProperty("Connection", "close")
            val length = connection.contentLengthLong
            val received = connection.inputStream.use { it.readBytes().size.toLong() }
            val whole = received > 0 && (length <= 0 || received >= length)
            YoutubeTrace.log("обложка i.ytimg.com: ${if (whole) "загружена" else "⚠ загружена не вся"}, $received из $length байт")
            whole
        } catch (e: Exception) {
            YoutubeTrace.log("обложка i.ytimg.com: ⚠ ${YoutubeTrace.reason(e)}")
            false
        } finally {
            connection?.let(unregister)
            connection?.disconnect()
        }
    }

    suspend fun watchSteadily(port: Int, report: VideoReport, seconds: Int = STEADY_SECONDS, onSecond: (Int) -> Unit = {}): VideoReport {
        val links = VideoTargets.cached(networkId) ?: return report
        val url = links.steadyUrl ?: return report
        val proxy = socks(port)
        return watch(url, StreamChunkProbe.fallbackNodeUrl(url), links.steadyBytes, report, seconds, STEADY_STEP_MS, onSecond) { node, offset ->
            downloadPlain(node, proxy, offset)
        }
    }

    private fun downloadPlain(url: String, proxy: Proxy, offset: Long): StreamProbeResult =
        StreamChunkProbe.download(url, proxy, CHUNK_TIMEOUT_MS, STEADY_CHUNK_BYTES, offset, register, unregister)

    companion object {
        const val STEADY_SECONDS = 60
        const val STEADY_CHUNK_BYTES = 512 * 1024
        const val STEADY_STEP_MS = 5_000L
        private const val CHUNK_TIMEOUT_MS = 6_000
        private const val LINK_TIMEOUT_MS = 5_000
        private const val COVER_TIMEOUT_MS = 5_000
        private const val COVER_URL = "https://i.ytimg.com/vi/${StreamChunkProbe.LONG_VIDEO_ID}/hqdefault.jpg"

        internal suspend fun watch(
            url: String,
            backup: String?,
            length: Long,
            report: VideoReport,
            seconds: Int,
            stepMs: Long,
            onSecond: (Int) -> Unit = {},
            download: (String, Long) -> StreamProbeResult
        ): VideoReport {
            val started = System.nanoTime()
            fun elapsedMs() = (System.nanoTime() - started) / 1_000_000
            var step = 0
            while (elapsedMs() < seconds * 1000L) {
                currentCoroutineContext().ensureActive()
                val stepStarted = elapsedMs()
                onSecond((stepStarted / 1000).toInt())
                val offset = steadyOffset(step, length)
                var chunk = download(url, offset)
                if (!chunk.loaded && backup != null && !VideoReport.refusedByServer(chunk)) {
                    currentCoroutineContext().ensureActive()
                    chunk = download(backup, offset).takeIf { it.loaded } ?: chunk
                }
                if (!chunk.loaded && !VideoReport.refusedByServer(chunk)) {
                    currentCoroutineContext().ensureActive()
                    chunk = download(url, offset)
                }
                currentCoroutineContext().ensureActive()
                if (!chunk.loaded) {
                    val second = (stepStarted / 1000).toInt()
                    return if (VideoReport.refusedByServer(chunk)) {
                        report.copy(steadySeconds = second)
                    } else {
                        report.copy(steadySeconds = second, stoppedAtSecond = second, reason = chunk.failure)
                    }
                }
                step += 1
                val left = stepMs - (elapsedMs() - stepStarted)
                if (left > 0) delay(left)
            }
            return report.copy(steadySeconds = seconds, stoppedAtSecond = null)
        }

        fun steadyOffset(step: Int, length: Long): Long {
            val chunks = (length / STEADY_CHUNK_BYTES).coerceAtLeast(1)
            return (step % chunks) * STEADY_CHUNK_BYTES
        }
    }
}
