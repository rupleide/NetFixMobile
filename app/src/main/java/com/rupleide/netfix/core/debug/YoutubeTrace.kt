package com.rupleide.netfix.core.debug

import com.rupleide.netfix.core.dpibypass.ByeDpiProxy
import java.net.Proxy

object YoutubeTrace {
    const val PREFIX = "YouTube:"
    private const val MAX_REASON = 160
    private const val MAX_ADDRESSES = 2_000
    private const val RESTART_WAIT_MS = 5_000L
    private const val MAX_RESTARTS = 20
    private const val CORE_LOG_TAG = "proxy"

    private val youtubeSuffixes = listOf(
        "youtube.com", "youtu.be", "googlevideo.com", "ytimg.com", "ggpht.com", "youtube-nocookie.com",
        "youtubekids.com", "youtubei.googleapis.com", "youtube.googleapis.com", "yt3.googleusercontent.com"
    )
    private val link = Regex("https?://\\S+")
    private val addressNumbers = HashMap<String, Int>()
    private val core = CoreVideoTrace(::addressLabel, ::log)
    private var reader: Thread? = null
    private var toldAboutSilence = false

    @Volatile
    private var process: Process? = null

    @Volatile
    private var linesSeen = 0L

    val enabled: Boolean get() = AppDebugManager.isLoggingEnabled()

    fun log(message: String) = AppDebugManager.log("$PREFIX $message")

    fun isYoutube(host: String): Boolean {
        val name = host.trimEnd('.').lowercase()
        return youtubeSuffixes.any { name == it || name.endsWith(".$it") }
    }

    fun addressLabel(address: String): String = synchronized(addressNumbers) {
        val known = addressNumbers[address]
        if (known == null && addressNumbers.size >= MAX_ADDRESSES) return "адрес без номера"
        "адрес №${known ?: (addressNumbers.size + 1).also { addressNumbers[address] = it }}"
    }

    fun addressList(addresses: List<String>): String {
        val shown = addresses.take(2).joinToString(transform = ::addressLabel)
        return if (addresses.size > 2) "$shown и ещё ${addresses.size - 2}" else shown
    }

    fun reason(error: Throwable): String =
        "${error.javaClass.simpleName}: ${link.replace(error.message.orEmpty(), "(ссылка)")}".take(MAX_REASON)

    fun way(proxy: Proxy): String = if (proxy == Proxy.NO_PROXY) "без обхода" else "через обход"

    fun summary(): String = core.summary()

    @Synchronized
    fun coreStarting() {
        if (!enabled || reader != null) return
        reader = Thread(::readCoreLog, "netfix-core-trace").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    @Synchronized
    fun coreStopped(workedMs: Long) {
        if (reader == null || linesSeen > 0 || toldAboutSilence || workedMs < RESTART_WAIT_MS) return
        toldAboutSilence = true
        log("телефон не отдаёт записи ядра, соединений YouTube в журнале не будет")
    }

    fun recordingStarted() {
        if (ByeDpiProxy.currentHolder() != null) coreStarting()
    }

    @Synchronized
    fun recordingStopped() {
        reader?.interrupt()
        reader = null
        process?.destroy()
        process = null
        core.clear()
    }

    private fun readCoreLog() {
        val me = Thread.currentThread()
        var restarts = 0
        while (!me.isInterrupted && restarts <= MAX_RESTARTS) {
            try {
                val started = ProcessBuilder("logcat", "-v", "epoch", "-T", "1", "--pid=${android.os.Process.myPid()}", "-s", "$CORE_LOG_TAG:V")
                    .redirectErrorStream(true)
                    .start()
                process = started
                if (me.isInterrupted) started.destroy()
                started.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { line -> if (core.accept(line)) linesSeen += 1 }
                }
            } catch (_: Exception) {
            }
            if (me.isInterrupted) return
            restarts += 1
            try {
                Thread.sleep(RESTART_WAIT_MS)
            } catch (_: InterruptedException) {
                return
            }
        }
    }
}
