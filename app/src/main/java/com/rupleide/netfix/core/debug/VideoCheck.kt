package com.rupleide.netfix.core.debug

import com.rupleide.netfix.core.dpibypass.ByeDpiVpnService
import com.rupleide.netfix.core.dpibypass.StreamChunkProbe
import com.rupleide.netfix.core.dpibypass.StreamProbeResult
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

object VideoCheck {
    private const val TIMEOUT_MS = 8_000
    private const val CHUNK_BYTES = StreamChunkProbe.CHUNK_BYTES
    private const val ATTEMPTS = 3

    @Volatile
    var isRunning = false
        private set

    fun run(context: android.content.Context? = null): List<String> {
        isRunning = true
        try {
            val lines = mutableListOf<String>()
            if (context != null) lines += ensureBypassOn(context)
            lines += networkProbes()
            val port = ByeDpiVpnService.liveProxyPort
            val viaNetFix = port?.let { Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", it)) }
            if (viaNetFix == null) lines += "NetFix выключен: проверяю только напрямую"
            val url = viaNetFix?.let {
                StreamChunkProbe.streamUrl(it, TIMEOUT_MS) { reason -> lines += "Запрос ссылки через NetFix: $reason" }
            } ?: StreamChunkProbe.streamUrl(Proxy.NO_PROXY, TIMEOUT_MS) { reason -> lines += "Запрос ссылки напрямую: $reason" }
            if (url == null) {
                lines += "Нет ссылки на поток, видеосерверы не проверены"
                return lines.also(::log)
            }
            val nodes = listOfNotNull(url, StreamChunkProbe.fallbackNodeUrl(url))
            nodes.forEachIndexed { index, nodeUrl ->
                val host = runCatching { URL(nodeUrl).host }.getOrDefault("?")
                val role = if (index == 0) "основной" else "запасной"
                lines += "Сервер видео ($role): $host, адрес ${resolve(host)}"
                resolveAll(host).firstOrNull()?.let { lines += tlsProbe("  напрямую, этапы", it, host, request = false) }
                lines += measure("  напрямую", nodeUrl, Proxy.NO_PROXY)
                if (viaNetFix != null) lines += measure("  через NetFix", nodeUrl, viaNetFix)
            }
            return lines.also(::log)
        } finally {
            isRunning = false
        }
    }

    private fun measure(label: String, nodeUrl: String, proxy: Proxy): List<String> =
        (1..ATTEMPTS).map { attempt -> "$label, попытка $attempt: ${describe(StreamChunkProbe.download(nodeUrl, proxy, TIMEOUT_MS, CHUNK_BYTES))}" }

    private fun describe(result: StreamProbeResult): String =
        when {
            result.loaded ->
                "фрагмент загрузился: ${result.bytes / 1024} КБ, первый байт ${result.firstByteMs} мс, ${result.speedKbps} КБ/с"
            result.bytes > 0 ->
                "загрузка началась и остановилась: ${result.bytes} байт, первый байт ${result.firstByteMs} мс (${result.failure ?: "без ответа"})"
            else ->
                "видео не получено: 0 байт (${result.failure ?: "без ответа"})"
        }

    private fun resolve(host: String): String =
        runCatching { InetAddress.getAllByName(host).joinToString { it.hostAddress.orEmpty() } }.getOrDefault("не найден")

    private fun ensureBypassOn(context: android.content.Context): List<String> {
        if (ByeDpiVpnService.liveProxyPort != null) return emptyList()
        val appContext = context.applicationContext
        if (com.rupleide.netfix.core.dpibypass.ServiceManager.prepare(appContext) != null) {
            return listOf("NetFix выключен и разрешение VPN не выдано: проверяю только напрямую")
        }
        appContext.getSharedPreferences(appContext.packageName + "_preferences", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("service_enabled", true).apply()
        com.rupleide.netfix.core.dpibypass.ServiceManager.start(appContext, com.rupleide.netfix.data.Mode.VPN)
        var waited = 0
        while (ByeDpiVpnService.liveProxyPort == null && waited < 12) {
            Thread.sleep(1000)
            waited += 1
        }
        Thread.sleep(2000)
        return listOf(if (ByeDpiVpnService.liveProxyPort != null) "NetFix был выключен, включил его на время проверки" else "NetFix не включился за 12 секунд")
    }

    private val ALTERNATE_GOOGLE_IPS = listOf("216.239.38.120", "216.239.32.20", "216.239.34.20")

    private fun networkProbes(): List<String> {
        val lines = mutableListOf<String>()
        val bypassOn = ByeDpiVpnService.liveProxyPort != null
        lines += "Проверка сети: NetFix ${if (bypassOn) "включён" else "выключен"}"
        lines += "IPv6 на устройстве: ${globalIpv6Description()}"
        val v4 = resolveAll("youtube.com").filter { it !is Inet6Address }
        val v6 = resolveAll("youtube.com").filterIsInstance<Inet6Address>()
        lines += "youtube.com по системному DNS: IPv4 ${v4.joinToString { it.hostAddress.orEmpty() }.ifEmpty { "нет" }}, IPv6 ${v6.joinToString { it.hostAddress.orEmpty() }.ifEmpty { "нет" }}"
        v4.firstOrNull()?.let { lines += tlsProbe("напрямую, IPv4 из DNS", it) }
        v6.firstOrNull()?.let { lines += tlsProbe("напрямую, IPv6 из DNS", it) }
        ALTERNATE_GOOGLE_IPS.forEach { ip ->
            lines += tlsProbe("напрямую, адрес Google $ip", InetAddress.getByName(ip))
        }
        resolveAll("ipv6.google.com").filterIsInstance<Inet6Address>().firstOrNull()?.let {
            lines += tlsProbe("напрямую, IPv6 Google", it)
        }
        return lines
    }

    private fun globalIpv6Description(): String = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { iface -> iface.inetAddresses.toList().filterIsInstance<Inet6Address>().map { iface.name to it } }
            .filter { (_, a) -> !a.isLinkLocalAddress && !a.isLoopbackAddress && (a.address[0].toInt() and 0xFE) != 0xFC }
            .map { (name, _) -> name }
            .distinct()
            .let { if (it.isEmpty()) "нет глобального адреса" else "есть, интерфейс ${it.joinToString()}" }
    }.getOrDefault("не удалось определить")

    private fun resolveAll(host: String): List<InetAddress> =
        runCatching { InetAddress.getAllByName(host).toList() }.getOrDefault(emptyList())

    private fun tlsProbe(label: String, address: InetAddress, sni: String = "www.youtube.com", request: Boolean = true): String {
        val started = System.currentTimeMillis()
        val socket = java.net.Socket()
        var connectMs: Long? = null
        var handshakeMs: Long? = null
        return try {
            socket.connect(InetSocketAddress(address, 443), 4_000)
            connectMs = System.currentTimeMillis() - started
            socket.soTimeout = 4_000
            val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(socket, sni, 443, true) as SSLSocket
            ssl.startHandshake()
            handshakeMs = System.currentTimeMillis() - started
            if (!request) return "$label: TCP $connectMs мс, TLS $handshakeMs мс"
            ssl.outputStream.write("GET /generate_204 HTTP/1.1\r\nHost: $sni\r\nConnection: close\r\n\r\n".toByteArray())
            ssl.outputStream.flush()
            val firstLine = ssl.inputStream.bufferedReader().readLine().orEmpty()
            "$label: TCP $connectMs мс, TLS $handshakeMs мс, ответ: $firstLine"
        } catch (error: Throwable) {
            val stage = when {
                connectMs == null -> "TCP не соединился"
                handshakeMs == null -> "TCP $connectMs мс, TLS не прошёл"
                else -> "TCP $connectMs мс, TLS $handshakeMs мс, ответа нет"
            }
            "$label: $stage (${error.javaClass.simpleName} через ${System.currentTimeMillis() - started} мс)"
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun log(lines: List<String>) {
        lines.forEach {
            if (com.rupleide.netfix.BuildConfig.DEBUG) {
                android.util.Log.i("NetFixVideoCheck", it)
            }
            AppDebugManager.log("Проверка видео: $it")
        }
    }
}
