package com.rupleide.netfix.core.dpibypass

import android.content.SharedPreferences
import com.rupleide.netfix.core.compat.CompatibilityManager

class ScanSize(val limit: Int, val total: Int) {
    val all: Boolean get() = limit >= total
    private val small: Boolean get() = !all && limit <= 15
    private val middle: Boolean get() = !all && limit in 16..40

    val finalists: Int get() = if (small) 3 else 5
    val candidates: Int get() = if (small) 4 else if (middle) 6 else 10
    val rechecks: Int get() = if (small) 1 else if (middle) 2 else 3
    val steadySeconds: Int get() = if (small) 20 else if (middle) 30 else VideoProbe.STEADY_SECONDS
    val enoughAfter: Int get() = (limit / 2).coerceIn(10, QuickCutoff.MIN_CHECKED)

    fun minutes(perStrategyMs: Long): Int =
        ((limit * perStrategyMs + (finalists + 2) * FINALIST_MS + 59_999) / 60_000).toInt()

    companion object {
        const val KEY = "scan_strategy_limit"
        const val DEFAULT = 40
        const val USUAL_MS = 2_600L
        private const val PACE_KEY = "scan_ms_per_strategy"
        private const val FINALIST_MS = 7_000L
        private val stops = listOf(10, 15, 24, 40, 60)

        fun enabled(prefs: SharedPreferences): Boolean =
            CompatibilityManager.scanSizeEnabled(prefs) && CompatibilityManager.fastScanEnabled(prefs)

        fun choices(total: Int): List<Int> = stops.filter { it < total } + total

        fun current(prefs: SharedPreferences, total: Int): ScanSize? {
            if (!enabled(prefs)) return null
            val limit = if (StrategyTester.checksAll(prefs)) total else prefs.getInt(KEY, DEFAULT).coerceIn(1, total)
            return ScanSize(limit, total)
        }

        fun save(prefs: SharedPreferences, limit: Int, total: Int) {
            prefs.edit().putInt(KEY, limit).putBoolean(StrategyTester.KEY_SCAN_ALL, limit >= total).apply()
        }

        fun pace(prefs: SharedPreferences): Long = prefs.getLong(PACE_KEY, USUAL_MS).coerceIn(500, 6_000)

        fun rememberPace(prefs: SharedPreferences, spentMs: Long, checked: Int) {
            if (checked >= 10) prefs.edit().putLong(PACE_KEY, spentMs / checked).apply()
        }

        fun pick(strategies: List<String>, workedBefore: List<String>, limit: Int): List<String> {
            val known = workedBefore.map(StrategyTester::normalizeStrategy).distinct()
            val byKey = strategies.associateBy(StrategyTester::normalizeStrategy)
            return (known.mapNotNull { byKey[it] }.take(limit / 2) + strategies).distinct().take(limit)
        }

        fun giveUpAfter(answeredMs: Collection<Long>, total: Int, fullMs: Long): Long {
            if (answeredMs.size * 2 < total) return fullMs
            val usual = answeredMs.sorted()[answeredMs.size / 2]
            return maxOf(usual * 4, answeredMs.max() * 3 / 2).coerceIn(minOf(2_000L, fullMs), fullMs)
        }
    }
}
