package com.rupleide.netfix.core.help

import java.io.EOFException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertPathValidatorException
import java.security.cert.CertificateException
import java.security.cert.CertificateExpiredException
import java.security.cert.CertificateNotYetValidException
import javax.net.ssl.SSLPeerUnverifiedException

enum class HostFailure(val text: String) {
    Dns("адрес не нашёлся в DNS"),
    Certificate("пришёл чужой сертификат"),
    CertificateDate("сертификат не подходит по дате, проверьте дату и время на устройстве"),
    Timeout("сервер не ответил вовремя"),
    Refused("сервер отказал в соединении"),
    Reset("соединение оборвалось"),
    Unreachable("до сервера нет пути"),
    Socks("обход не соединился с сервером, ошибка SOCKS"),
    ProxyDown("порт обхода не отвечает"),
    NotHttp("пришёл непонятный ответ"),
    Cut("ответ пришёл не целиком"),
    Region("сервис ответил, что страна не подходит"),
    Other("другая ошибка соединения")
}

data class HostCheck(val verdict: HostVerdict, val failure: HostFailure? = null, val detail: String? = null) {
    val isOk: Boolean get() = verdict == HostVerdict.Ok
}

object HelpFailures {
    private const val MAX_CAUSES = 8
    private const val MAX_DETAIL = 120
    private const val HOSTS_SHOWN = 3
    private val httpError = Regex("^HTTP (\\d{3})$")

    fun of(error: Throwable): HostFailure {
        val chain = generateSequence(error) { it.cause }.take(MAX_CAUSES).toList()
        val messages = chain.joinToString(" ") { it.message.orEmpty() }.lowercase()
        return when {
            chain.any { it is CertificateExpiredException || it is CertificateNotYetValidException } -> HostFailure.CertificateDate
            chain.any { it is CertificateException || it is CertPathValidatorException || it is SSLPeerUnverifiedException } -> HostFailure.Certificate
            "connect to socks proxy" in messages -> HostFailure.ProxyDown
            "socks" in messages -> HostFailure.Socks
            chain.any { it is SocketTimeoutException } -> HostFailure.Timeout
            chain.any { it is UnknownHostException } -> HostFailure.Dns
            "etimedout" in messages || "timed out" in messages -> HostFailure.Timeout
            chain.any { it is NoRouteToHostException } || "unreach" in messages -> HostFailure.Unreachable
            "refused" in messages -> HostFailure.Refused
            chain.any { it is EOFException } || listOf("reset", "epipe", "broken pipe", "closed").any { it in messages } -> HostFailure.Reset
            chain.any { it is ConnectException } -> HostFailure.Unreachable
            else -> HostFailure.Other
        }
    }

    fun blocked(error: Throwable): HostCheck =
        HostCheck(HostVerdict.Blocked, of(error), "${error.javaClass.simpleName}: ${error.message.orEmpty()}".take(MAX_DETAIL))

    fun describe(checks: Map<String, HostCheck>): String? {
        val failed = checks.filterValues { !it.isOk }
        if (failed.isEmpty()) return null
        return failed.entries
            .groupBy({ it.value.failure ?: HostFailure.Other }, { it.key.substringBefore('/') })
            .entries
            .sortedByDescending { it.value.size }
            .joinToString(". ") { (failure, hosts) ->
                val shown = hosts.distinct()
                val more = shown.size - HOSTS_SHOWN
                failure.text.replaceFirstChar { it.uppercase() } + ": " + shown.take(HOSTS_SHOWN).joinToString() + if (more > 0) " и ещё $more" else ""
            }
    }

    fun video(raw: String?, playerReason: String? = null): String? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (text == "player: нет ссылки на поток") {
            return "YouTube не дал ссылку на видео" + (playerReason?.let { ", $it" } ?: "")
        }
        if (text.startsWith("player:")) return "Плеер YouTube не ответил, ${errorWords(text)}"
        httpError.find(text)?.let { return "Видеосервер ответил ошибкой HTTP ${it.groupValues[1]}" }
        return when {
            text.startsWith("тело HTTP") -> "Видеосервер закончил ответ раньше времени"
            text.startsWith("чтение тела") -> "Видео оборвалось на загрузке, ${errorWords(text)}"
            else -> "Видеосервер не ответил, ${errorWords(text)}"
        }
    }

    private fun errorWords(text: String): String = when {
        "Trust anchor" in text || "Certificate" in text || "CertPath" in text -> HostFailure.Certificate.text
        "connect to SOCKS proxy" in text -> HostFailure.ProxyDown.text
        "SOCKS" in text -> HostFailure.Socks.text
        "SocketTimeout" in text || "timed out" in text -> HostFailure.Timeout.text
        "UnknownHost" in text -> HostFailure.Dns.text
        "refused" in text -> HostFailure.Refused.text
        "ConnectException" in text || "NoRouteToHost" in text -> HostFailure.Unreachable.text
        "SSL" in text -> "ошибка защищённого соединения"
        "SocketException" in text || "EOFException" in text || "ProtocolException" in text -> HostFailure.Reset.text
        else -> text.substringAfterLast(": ").take(MAX_DETAIL)
    }
}
