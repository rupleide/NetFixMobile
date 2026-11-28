package com.rupleide.netfix.core.tgproxy

object StaleProxyDetector {
    const val WINDOW_SAMPLES = 12
    private const val BAD_PER_WINDOW = 5

    fun counter(stats: String?, name: String): Long? =
        stats?.let { Regex("(?:^|\\s)$name=(\\d+)").find(it)?.groupValues?.get(1)?.toLongOrNull() }

    private const val STALE_KEY_BAD = 4

    fun staleKey(bad: Long, routed: Long): Boolean = bad >= STALE_KEY_BAD && routed == 0L

    fun suspected(badSamples: List<Long>): Boolean {
        if (badSamples.size < 2) return false
        return badSamples.last() - badSamples.first() >= BAD_PER_WINDOW
    }
}
