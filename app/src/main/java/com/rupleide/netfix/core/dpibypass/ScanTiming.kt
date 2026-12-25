package com.rupleide.netfix.core.dpibypass

class QuickCutoff(private val fullMs: Long, private val floorMs: Long = 1_000, private val minChecked: Int = MIN_CHECKED) {
    private val siteTimes = mutableMapOf<String, MutableList<Long>>()
    private val halfTimes = mutableListOf<Long>()
    private val scores = mutableListOf<Int>()
    private var goodStrategies = 0

    fun limitFor(strategy: String, site: String, answered: Map<String, Long>): Long {
        if (goodStrategies < LEARN_FROM || waitsForSilence(strategy)) return fullMs
        val slowdown = answered.mapNotNull { (host, ms) -> usualMs(host)?.let { ms.toDouble() / it } }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        if (hopeless(answered.size)) return (median(halfTimes) * MARGIN * slowdown).toLong().coerceIn(floorMs, fullMs)
        val usual = usualMs(site) ?: return if (goodStrategies >= SILENT_AFTER) floorMs else fullMs
        return (usual * MARGIN * slowdown).toLong().coerceIn(floorMs, fullMs)
    }

    fun record(answered: Map<String, Long>, total: Int) {
        scores += answered.size
        if (answered.size * 2 < total) return
        goodStrategies += 1
        halfTimes += answered.values.sorted()[answered.size / 2]
        answered.forEach { (site, ms) -> siteTimes.getOrPut(site) { mutableListOf() } += ms }
    }

    fun enoughGood(total: Int): Boolean {
        if (scores.size < minChecked) return false
        val sorted = scores.sortedDescending()
        val steadyBest = sorted[STEADY_BEST - 1]
        return steadyBest * 3 >= total * 2 && sorted[FINAL_PLACES - 1] >= steadyBest - 1
    }

    private fun median(times: List<Long>): Long = times.sorted().let { it[it.size / 2] }.coerceAtLeast(1)

    private fun usualMs(site: String): Long? = siteTimes[site]?.let(::median)

    private fun hopeless(answered: Int): Boolean =
        scores.size >= FINAL_PLACES && answered * 2 < scores.sortedDescending()[FINAL_PLACES - 1]

    companion object {
        const val FINAL_PLACES = 7
        const val MIN_CHECKED = 30
        private const val STEADY_BEST = 3
        private const val LEARN_FROM = 4
        private const val SILENT_AFTER = 8
        private const val MARGIN = 2.0
        private val silenceTimer = Regex("""(?:^|\s)(?:-T|--timeout)""")

        fun waitsForSilence(strategy: String): Boolean = silenceTimer.containsMatchIn(strategy)
    }
}

private val videoServerHost = Regex("""^rr\d+---""")

fun replaceVideoHosts(sites: List<String>, live: List<String>): List<String> =
    if (live.isEmpty()) sites else sites.filterNot { videoServerHost.containsMatchIn(it) } + live.distinct()
