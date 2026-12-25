package com.rupleide.netfix.core.dpibypass

import android.content.Context
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.YoutubeTrace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.Socket

enum class ReachVerdict(val text: String) {
    Open("серверы видео принимают подключения, способ может помочь"),
    OnlyBackup("основной сервер видео не принимает подключения, отвечает только запасной"),
    SilentOnce("серверы видео не принимают подключения, проверена одна ссылка"),
    Silent("серверы видео не принимают подключения на двух ссылках, способы вряд ли помогут"),
    Unknown("вывода нет: не получена ссылка на ролик или не отвечает контрольный адрес")
}

data class ReachRound(val control: Boolean, val servers: List<Boolean>)

object VideoReach {
    private const val CONNECT_MS = 4_000
    private const val ROUND_MS = 7_000L
    private const val LINK_MS = 5_000
    private const val CONTROL_HOST = "www.google.com"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var lastText: String? = null
        private set

    fun verdict(rounds: List<ReachRound>): ReachVerdict {
        val last = rounds.lastOrNull() ?: return ReachVerdict.Unknown
        if (last.servers.isEmpty()) return ReachVerdict.Unknown
        return when {
            last.servers.first() -> ReachVerdict.Open
            last.servers.any { it } -> ReachVerdict.OnlyBackup
            rounds.any { !it.control } -> ReachVerdict.Unknown
            rounds.size > 1 -> ReachVerdict.Silent
            else -> ReachVerdict.SilentOnce
        }
    }

    fun note(context: Context, networkId: String) {
        scope.launch { check(context, networkId, secondLink = false) }
    }

    suspend fun check(context: Context, networkId: String, secondLink: Boolean): ReachVerdict? {
        if (!CompatibilityManager.videoSilentServersEnabled(context.getPreferences())) return null
        val started = System.currentTimeMillis()
        val rounds = mutableListOf<ReachRound>()
        VideoTargets.cached(networkId)?.let { rounds += round(it.hosts) }
        if (secondLink && verdict(rounds) == ReachVerdict.SilentOnce) {
            withinLimit(LINK_MS + 1_000L) { VideoTargets.renew(context, networkId, Proxy.NO_PROXY, LINK_MS) }
                ?.let { rounds += round(it.hosts) }
        }
        val verdict = verdict(rounds)
        val text = "${verdict.text} (${(System.currentTimeMillis() - started) / 1000.0} с)"
        lastText = text
        YoutubeTrace.log("доступность серверов: $text")
        return verdict
    }

    private suspend fun round(hosts: List<String>): ReachRound {
        val answers = (listOf(CONTROL_HOST) + hosts)
            .map { host -> scope.async { withinLimit(ROUND_MS) { connects(host) } ?: false } }
            .awaitAll()
        return ReachRound(answers.first(), answers.drop(1))
    }

    private suspend fun <T> withinLimit(limitMs: Long, block: () -> T): T? {
        val work = scope.async { runCatching(block).getOrNull() }
        return withTimeoutOrNull(limitMs) { work.await() }
    }

    private fun connects(host: String): Boolean {
        val found = runCatching { InetAddress.getAllByName(host).toList() }.getOrDefault(emptyList())
        val addresses = listOfNotNull(
            found.firstOrNull { it.address.size == 4 },
            ScanResolve.resolve(host)?.let { InetAddress.getByName(it) }
        ).ifEmpty { found.take(1) }.distinct()
        return addresses.any { address ->
            val started = System.currentTimeMillis()
            val failure = runCatching {
                Socket().use { it.connect(InetSocketAddress(address, 443), CONNECT_MS / addresses.size) }
            }.exceptionOrNull()
            val spent = System.currentTimeMillis() - started
            YoutubeTrace.log("прямое подключение к $host: ${if (failure == null) "есть" else "⚠ ${YoutubeTrace.reason(failure)}"}, $spent мс")
            failure == null
        }
    }
}
