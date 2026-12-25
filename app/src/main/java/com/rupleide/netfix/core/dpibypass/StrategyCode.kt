package com.rupleide.netfix.core.dpibypass

import java.security.MessageDigest
import java.util.Locale

object StrategyCode {
    const val MAX_QR_LENGTH = 700
    private const val PREFIX = "NF-"
    private const val LENGTH = 6
    private const val BITS = 5
    private const val ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val CYRILLIC = "АВЕКМНРСТУХ"
    private const val LATIN = "ABEKMHPCTYX"
    private val codePattern = Regex("NF-?([0-9A-Z]{6})")
    private val separators = Regex("[\\s\u2012-\u2015]+")

    private val strategyByCode: Map<String, String> by lazy {
        FreshStrategies.EVERY.distinct().associateBy { hashOf(it) }
    }

    private val codeByCommand: Map<String, String> by lazy {
        strategyByCode.entries.associate { (code, strategy) -> StrategyTester.buildRunnableCommand(strategy) to code }
    }

    fun codeOf(strategy: String): String? =
        codeByCommand[StrategyTester.buildRunnableCommand(strategy)]?.let { PREFIX + it }

    fun looksLikeCode(text: String): Boolean = hashIn(text) != null

    fun strategyFor(text: String): String? = hashIn(text)?.let { strategyByCode[it] }

    private fun hashIn(text: String): String? {
        if (text.length > 40) return null
        val clean = text.trim().uppercase(Locale.ROOT)
            .map { char -> CYRILLIC.indexOf(char).let { if (it >= 0) LATIN[it] else char } }
            .joinToString("")
            .replace(separators, "-")
        return codePattern.matchEntire(clean)?.groupValues?.get(1)
    }

    private fun hashOf(strategy: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(StrategyTester.normalizeStrategy(strategy).toByteArray(Charsets.UTF_8))
        val bits = digest.take(4).fold(0L) { value, byte -> (value shl 8) or (byte.toLong() and 0xff) }
        return (0 until LENGTH).map { ALPHABET[((bits shr (it * BITS)) and 31L).toInt()] }.joinToString("")
    }
}
