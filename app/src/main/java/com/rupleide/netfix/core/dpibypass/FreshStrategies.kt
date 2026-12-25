package com.rupleide.netfix.core.dpibypass

import android.content.SharedPreferences
import com.rupleide.netfix.core.compat.CompatibilityManager

object FreshStrategies {
    val LIST = listOf(
        "-o1 -s1+s -s3+s -s6+s -s9+s -s12+s -s15+s -s20+s -s30+s -a1",
        "-d1 -s1+s -s3+s -d6+s -s9+s -d12+s -s15+s -d20+s -s30+s -a1",
        "-o1 -r5+s -s25+s -a1 -At,r,s -o1 -d3+s -s6+s -d9+s -s20+s -d25+s -s30+s -a1",
        "-d1 -d3+s -s6+s -d9+s -s20+s -d25+s -s30+s -a1 -At,r,s -d1 -r5+s -s25+s -a1",
        "-d1 -s4 -d8 -s1+s -d5+s -s10+s -d20+s -a1 -At,r,s -s50 -r5+s -s50+s -a1",
        "-Kt -H :googlevideo.com -o1 -s1+s -s3+s -s6+s -s9+s -s12+s -s15+s -s20+s -s30+s -An -o1 -r-5+se -a1 -At,r,s -d1 -n {sni} -Qr -f-1 -a1",
        "-Kt -H :googlevideo.com -d1 -s1+s -s3+s -d6+s -s9+s -d12+s -s15+s -d20+s -s30+s -An -d1 -s1+s -r1+s -a1",
        "-d1 -d3:5:3+s -r1+s -a1",
        "-d1 -s1+s -d2+s -s3+s -d6+s -s12+s -d14+s -s20+s -d24+s -s30+s -a1",
        "-o1 -a1 -At,r,s -q1 -a1 -At,r,s -f-1 -r1+s -a1",
        "-q1 -a1 -At,r,s -o1 -a1 -At,r,s -f-1 -r1+s -a1",
        "-o1 -a1 -At,r,s -f1+nm -t6 -a1",
        "-s3:5:2+sm -f-200 -Qr -a1 -At,r,s -d1 -s4+sm -s8+sm -d10:3:4+sm -a1 -At,r,s -o2 -f-30 -At,r,s -Mh -r6+s -s2:7:2+sm -s16:6:3+sm -f-250 -a1 -At,r,s -s3+sm -s6+sm -s7+sm -q30+sm -a1",
        "-q2 -s4 -s3+s -r3+s -s5+s -s6+s -s7+s -s9+s -Mh,d,r -a1 -At,r,s -s2+s -r2+s -d4+s -d5+s -s6+s -s7+s -d8+s -a1",
        "-n {sni} -Qr -s1+sm -f-204 -a1 -At,r,s -d1 -s3+s -s5+s -a1 -At,r,s -o2 -f-43 -a1 -At,r,s -r6 -Mh -s1+s -s3+sm -a1",
        "-n {sni} -Qr -f-205 -a1 -At,r,s -s1:3:2+sm -a1 -At,r,s -s5:8:2+sm -a1 -At,r,s -d3 -q7 -r6 -Mh -f-43 -a1",
        "-o1 -a1 -At,r,s -f-1 -a1 -At,r,s -d1+sm -a1 -At,r,s -n {sni} -Qr -f1 -d1+sm -s2+sm -S -a1",
        "-d1 -q2 -a1 -At,r,s -s5 -o1+s -d3+s -s6+s -d9+s -s12+s -d15+s -s20+s -d25+s -s30+s -d35+s -a1",
        "-f1+nm -t6 -a1 -At,r,s -s1+sm -a1 -At,r,s -s5+sm -a1 -At,r,s -d3 -q7 -r6 -Mh -a1",
        "-d1 -d3+s -s5+s -d6+s -s7+s -d8+s -s10+s -a1 -t12 -At,r,s -r6",
        "-q1 -f2 -q3+h -n {sni} -Qr -r1+s -t15 -a1",
        "-n {sni} -o2 -d2:5:2+h -o50+s -f-4 -r2+s -a1",
        "-f-1 -Qr -a1 -At,r,s -r1+s -d8+s -a1",
        "-r-1+s -s3:7:2+sm -d16:3:1+sm -o20+sm -f300+s -f-1 -Qr -a1",
        "-o2 -O4 -a1 -At,r,s -s5 -o1+s -r20+s -a1",
        "-n {sni} -Qr -d2 -o3 -f6 -d11 -f9+hm -t7 -a1",
        "-q1+s -o5+s -s14+s -s29+s -s30+s -f-1 -S -a1",
        "-d1 -s1+s -o2+s -r1+s -e1 -m1 -f-1 -t2 -a1",
        "-d1 -o2 -a1 -At,r,s -o1 -a1 -At,r,s -f-1 -r1+s -a1",
        "-q1+s -o5+s -s29+s -f-1 -S -a1",
        "-o2 -d6+s -q5+hm -a1"
    )

    val NUMBERED: List<String> get() = StrategyTester.defaultStrategies + LIST

    val EVERY: List<String>
        get() = NUMBERED + StrategyTester.YOUTUBE_VIDEO_STRATEGIES + StrategyTester.COMMUNITY_STRATEGIES + StrategyTester.MORE_USER_STRATEGIES

    private val replacedNumbers = listOf(3, 5, 6, 7, 9, 10, 11, 16, 17, 18, 19, 21, 24, 28, 30, 34, 35, 38, 41, 43, 52, 69)

    val REPLACED: Set<String> by lazy { numbered(replacedNumbers).toSet() + StrategyTester.YOUTUBE_VIDEO_STRATEGIES[6] }

    val FIRST: List<String> by lazy {
        numbered(listOf(15, 75, 76)) +
            StrategyTester.MORE_USER_STRATEGIES.last() +
            numbered(listOf(26, 13, 77, 78, 80, 81, 22)) +
            StrategyTester.MORE_USER_STRATEGIES.dropLast(1) +
            numbered(listOf(79, 31, 25)) +
            StrategyTester.COMMUNITY_STRATEGIES +
            listOf(0, 2, 3, 5, 7, 4).map { StrategyTester.YOUTUBE_VIDEO_STRATEGIES[it] } +
            numbered(listOf(12, 4, 1, 29, 20, 40, 42, 55, 59, 74, 84, 85, 8, 82, 70))
    }

    private fun numbered(numbers: List<Int>): List<String> = numbers.map { NUMBERED[it - 1] }

    fun arrange(current: List<String>): List<String> {
        val known = current.toSet() + LIST
        val rest = current.filter { it in StrategyTester.YOUTUBE_VIDEO_STRATEGIES } + LIST + current
        return (FIRST.filter { it in known } + rest).distinct() - REPLACED
    }

    fun stillNeeded(prefs: SharedPreferences, workedBefore: List<String>): List<String> {
        if (!CompatibilityManager.freshStrategyListEnabled(prefs)) return emptyList()
        val worked = workedBefore.map(StrategyTester::normalizeStrategy).toSet()
        return REPLACED.filter { StrategyTester.normalizeStrategy(it) in worked }
    }
}
