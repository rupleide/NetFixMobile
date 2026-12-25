package com.rupleide.netfix.core.dpibypass

import android.content.Context
import com.rupleide.netfix.core.help.HelpProbes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Proxy

data class VideoServerLine(val host: String, val role: String, val direct: String, val viaNetFix: String?, val works: Boolean?)

data class VideoServersResult(val message: String?, val servers: List<VideoServerLine>)

object VideoServersCheck {
    private const val TIMEOUT_MS = 6_000

    suspend fun run(context: Context): VideoServersResult = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        if (StrategyTestManager.isTesting || StrategyTestManager.isVerifying) {
            return@withContext VideoServersResult("Сейчас идёт проверка способов, повторите позже", emptyList())
        }
        val networkId = VideoTargets.networkId(app, app.currentNetworkKind())
        val proxy = HelpProbes.liveProxyPort(app)?.let { Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", it)) }
        val links = (if (proxy != null) VideoTargets.links(app, networkId, proxy, TIMEOUT_MS) else null)
            ?: VideoTargets.links(app, networkId, Proxy.NO_PROXY, TIMEOUT_MS)
            ?: return@withContext VideoServersResult(
                VideoTargets.refusalReason(networkId)?.let { "$it. Повторите минут через десять" }
                    ?: if (proxy == null) "YouTube не ответил. Включите NetFix и повторите" else "YouTube не ответил даже через NetFix",
                emptyList()
            )
        val lines = listOfNotNull(links.chunkUrl, StreamChunkProbe.fallbackNodeUrl(links.chunkUrl)).mapIndexed { index, url ->
            val direct = StreamChunkProbe.download(url, Proxy.NO_PROXY, TIMEOUT_MS, StreamChunkProbe.CHUNK_BYTES)
            val through = proxy?.let { StreamChunkProbe.download(url, it, TIMEOUT_MS, StreamChunkProbe.CHUNK_BYTES) }
            val main = through ?: direct
            VideoServerLine(
                host = java.net.URL(url).host,
                role = if (index == 0) "Основной сервер" else "Запасной сервер",
                direct = describe(direct),
                viaNetFix = through?.let(::describe),
                works = if (VideoReport.refusedByServer(main)) null else main.loaded
            )
        }
        VideoServersResult(if (proxy == null) "NetFix выключен, проверил только без него" else null, lines)
    }

    fun describe(result: StreamProbeResult): String = when {
        result.loaded -> "работает, ${result.speedKbps} КБ/с"
        VideoReport.refusedByServer(result) -> "сервер отвечает, но ролик не отдал"
        result.bytes > 0 -> "оборвался на ${result.bytes / 1024} КБ"
        else -> "не отвечает"
    }
}
