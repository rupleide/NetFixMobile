package com.rupleide.netfix.core.dpibypass

import java.security.cert.CertificateException
import java.util.concurrent.ConcurrentHashMap

enum class BlockKind(val title: String) {
    Reset("соединение сброшено"),
    Timeout("нет ответа"),
    Cut16Kb("обрыв после 16 КБ"),
    FakePage("подменён сертификат"),
    Dns("не найден адрес"),
    Other("другое");

    companion object {
        private val cutRange = 12_000L..28_000L

        fun of(error: Throwable?, receivedBytes: Long): BlockKind {
            if (generateSequence(error) { it.cause }.take(6).any { it is CertificateException }) return FakePage
            if (receivedBytes in cutRange) return Cut16Kb
            return when (error?.let(ScanFailureReason::fromThrowable)) {
                ScanFailureReason.CONNECTION_RESET_BY_PEER, ScanFailureReason.TLS_HANDSHAKE_FAILED, ScanFailureReason.CONNECTION_REFUSED -> Reset
                ScanFailureReason.CONNECTION_TIMEOUT -> Timeout
                ScanFailureReason.DNS_RESOLUTION_FAILED -> Dns
                else -> Other
            }
        }
    }
}

object BlockStats {
    private val counts = ConcurrentHashMap<BlockKind, Int>()

    fun reset() = counts.clear()

    fun add(kind: BlockKind) {
        counts.merge(kind, 1, Int::plus)
    }

    fun summary(): String? = counts.entries.sortedByDescending { it.value }
        .joinToString(", ") { "${it.key.title}: ${it.value}" }
        .ifBlank { null }
}
