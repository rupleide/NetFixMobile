package com.rupleide.netfix.core.help

import com.rupleide.netfix.core.dpibypass.StreamChunkProbe
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

data class HelpCoverResult(val loaded: Boolean, val bytes: Long, val ms: Long, val failure: HostFailure? = null, val httpCode: Int? = null) {
    val text: String
        get() = when {
            loaded -> "загрузились, ${bytes / 1024} КБ за $ms мс"
            httpCode != null -> "не загрузились, сервер ответил ошибкой HTTP $httpCode"
            else -> "не загрузились, ${(failure ?: HostFailure.Other).text}"
        }
}

object HelpYoutubeExtras {
    private const val TIMEOUT_MS = 5_000
    private const val COVER_URL = "https://i.ytimg.com/vi/${StreamChunkProbe.LONG_VIDEO_ID}/hqdefault.jpg"
    private const val SHORTS_PAGE = "www.youtube.com/shorts/"

    fun proxyFor(port: Int?): Proxy =
        if (port == null) Proxy.NO_PROXY else Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port))

    fun cover(port: Int?): HelpCoverResult {
        val started = System.nanoTime()
        fun elapsed() = (System.nanoTime() - started) / 1_000_000
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(COVER_URL).openConnection(proxyFor(port)) as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Connection", "close")
            val code = connection.responseCode
            if (code !in 200..299) return HelpCoverResult(false, 0, elapsed(), httpCode = code)
            val length = connection.contentLengthLong
            val received = connection.inputStream.use { it.readBytes().size.toLong() }
            val whole = received > 0 && (length <= 0 || received >= length)
            HelpCoverResult(whole, received, elapsed(), if (whole) null else HostFailure.Cut)
        } catch (e: Exception) {
            HelpCoverResult(false, 0, elapsed(), HelpFailures.of(e))
        } finally {
            connection?.disconnect()
        }
    }

    fun shorts(port: Int?, dnsServer: String?): HostCheck = HelpHostCheck.inspect(SHORTS_PAGE, dnsServer, port)

    fun shortsText(check: HostCheck): String =
        if (check.isOk) "открылась" else "не открылась, ${(check.failure ?: HostFailure.Other).text}"

    fun report(port: Int?, dnsServer: String?): String =
        reportText(port != null, cover(port), shorts(port, dnsServer))

    fun reportText(viaNetFix: Boolean, cover: HelpCoverResult, shorts: HostCheck): String {
        val way = if (viaNetFix) "через NetFix" else "без NetFix"
        return "Обложки $way: ${cover.text}\nСтраница Shorts $way: ${shortsText(shorts)}\n"
    }
}
