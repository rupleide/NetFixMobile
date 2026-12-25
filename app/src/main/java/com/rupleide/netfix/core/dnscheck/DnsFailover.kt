package com.rupleide.netfix.core.dnscheck

import java.util.concurrent.ConcurrentHashMap

class DnsFailover(private val failuresToSkip: Int = 3, private val skipForMs: Long = 120_000L) {
    private data class State(val failures: Int, val silentUntil: Long?)

    private val states = ConcurrentHashMap<String, State>()

    fun order(servers: List<String>, now: Long): List<String> = servers.sortedBy { isSilent(it, now) }

    fun isSilent(server: String, now: Long): Boolean {
        val until = states[server]?.silentUntil ?: return false
        return now < until
    }

    fun answered(server: String): Boolean = states.remove(server)?.silentUntil != null

    fun failed(server: String, now: Long): Boolean {
        if (states.size >= MAX_STATES && !states.containsKey(server)) states.clear()
        var becameSilent = false
        states.compute(server) { _, old ->
            val failures = (old?.failures ?: 0) + 1
            becameSilent = failures >= failuresToSkip && old?.silentUntil == null
            State(failures, if (failures >= failuresToSkip) now + skipForMs else null)
        }
        return becameSilent
    }

    fun reset() = states.clear()

    private companion object {
        const val MAX_STATES = 32
    }
}
