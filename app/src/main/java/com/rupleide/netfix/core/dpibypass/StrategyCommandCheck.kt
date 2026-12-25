package com.rupleide.netfix.core.dpibypass

object StrategyCommandCheck {
    private const val MAX_LENGTH = 16_000
    private const val MAX_GROUPS = 63
    private const val MAX_SHOWN_VALUE = 30
    private const val MAX_BUFFER = 4L * 1024 * 1024
    private const val MAX_UDP_FAKES = 1_000L

    private val flags = "NXUFSZY".toSet()
    private val withValue = "bcxALuTBKHVRsdoqfntlOQeMrmagWj#/z@^&C".toSet()
    private val forbidden = "CGJkPyEDwIip".toSet()
    private val longFlags = setOf("quic-block", "skip-client-close", "keep-when-full", "dead-connect")
    private val longNames = mapOf(
        "no-domain" to 'N', "no-ipv6" to 'X', "no-udp" to 'U', "tfo" to 'F', "md5sig" to 'S', "wait-send" to 'Z',
        "drop-sack" to 'Y', "buf-size" to 'b', "max-conn" to 'c', "debug" to 'x', "auto" to 'A', "auto-mode" to 'L',
        "cache-ttl" to 'u', "timeout" to 'T', "copy" to 'B', "proto" to 'K', "hosts" to 'H', "pf" to 'V',
        "round" to 'R', "split" to 's', "disorder" to 'd', "oob" to 'o', "disoob" to 'q', "fake" to 'f',
        "fake-sni" to 'n', "ttl" to 't', "fake-data" to 'l', "fake-offset" to 'O', "fake-tls-mod" to 'Q',
        "oob-data" to 'e', "mod-http" to 'M', "tlsrec" to 'r', "tlsminor" to 'm', "udp-fake" to 'a',
        "def-ttl" to 'g', "await-int" to 'W', "ipset" to 'j', "comment" to '#', "cache-merge" to '/',
        "quic-giveup" to 'z', "keep-timeout-suffix" to '@', "dead-ttl" to '^', "reply-timeout" to '&',
        "connect-to" to 'C', "redirect-to" to 'G', "redirect-set" to 'J', "dns-to" to 'k', "protect-path" to 'P',
        "cache-file" to 'y', "transparent" to 'E', "daemon" to 'D', "pidfile" to 'w', "conn-ip" to 'I',
        "ip" to 'i', "port" to 'p'
    )

    private val longDashes = setOf('\u2012', '\u2013', '\u2014', '\u2015', '\u2212')
    private val offsetPattern = Regex("[+-]?(?:0[xX]([0-9a-fA-F]+)|([0-9]*))(?::([0-9]+))?(?::([0-9]+))?(?:\\+[shn][a-z]*)?")
    private val timeoutPattern = Regex("[0-9]+(?:\\.[0-9]+)?(?::[0-9]*(?:\\.[0-9]+)?){0,3}")
    private val priorityPattern = Regex("p[^=]*=[0-9]+(?:\\.[0-9]+)?")
    private val fakeSizePattern = Regex("m[^=]*=-?[0-9]{1,9}")

    fun problemIn(raw: String, ownProxyAllowed: Boolean = false): String? {
        if (raw.isBlank()) return "Команда пустая"
        if (raw.length > MAX_LENGTH) return "Команда слишком длинная"
        if (hasOpenQuote(raw)) return "Не закрыта кавычка"
        if ("{list:" in raw) return "Списки {list:…} NetFix не понимает. Впишите вместо них адреса сайтов"
        val command = sanitizePastedByeDpiCommand(raw)
        if (command.any { it != '\t' && it.isISOControl() }) return "В команде есть лишние символы. Скопируйте её заново"
        return problemInTokens(shellSplit(command), if (ownProxyAllowed) forbidden - 'C' else forbidden)
    }

    private fun problemInTokens(tokens: List<String>, refused: Set<Char>): String? {
        val first = tokens.firstOrNull() ?: return "В команде нет ни одного приёма"
        if (first.first() !in longDashes && !first.startsWith("-")) return "Команда должна начинаться с дефиса, например -o1"
        var index = 0
        var groups = 1
        while (index < tokens.size) {
            val token = tokens[index++]
            if (token.first() in longDashes) return "Вместо дефиса стоит длинное тире: ${shown(token)}. Скопируйте команду заново"
            if (token.startsWith("--")) {
                val name = token.drop(2).substringBefore('=')
                val label = "--$name"
                if (name in longFlags) continue
                val key = longNames[name] ?: return unknown(label)
                if (key in refused) return refused(label)
                if (key in flags) continue
                val value = if ('=' in token) token.substringAfter('=') else tokens.getOrNull(index++) ?: return missing(label)
                problemInValue(key, label, value, groups)?.let { return it }
                if (key == 'A') groups++
            } else if (token.startsWith("-") && token.length > 1) {
                var position = 1
                while (position < token.length) {
                    val key = token[position++]
                    val label = "-$key"
                    if (key in refused) return refused(label)
                    if (key in flags) continue
                    if (key !in withValue) return unknown(label)
                    val value = if (position < token.length) token.substring(position) else tokens.getOrNull(index++) ?: return missing(label)
                    problemInValue(key, label, value, groups)?.let { return it }
                    if (key == 'A') groups++
                    break
                }
            } else {
                return "Лишнее слово ${shown(token)}. Если в значении есть пробелы, возьмите его в кавычки"
            }
            if (groups > MAX_GROUPS) return "В команде слишком много частей -A"
        }
        return null
    }

    private fun problemInValue(key: Char, label: String, value: String, groups: Int): String? {
        if (key in "Hjl" && !(value.startsWith(":") && value.length > 1)) {
            return "После $label нужно двоеточие и значение, например ${if (key == 'H') "-H :youtube.com" else "$label :значение"}"
        }
        return if (isValueValid(key, value, groups)) null else "У $label неверное значение ${shown(value)}"
    }

    private fun isValueValid(key: Char, value: String, groups: Int): Boolean = when (key) {
        's', 'd', 'o', 'q', 'f', 'O' -> isOffset(value, Int.MAX_VALUE.toLong())
        'r' -> isOffset(value, 0xffff)
        't', 'm', 'g' -> isNumber(value, 1L..255L)
        'a' -> isNumber(value, 0L..MAX_UDP_FAKES)
        'b' -> isNumber(value, 1L..MAX_BUFFER)
        'c' -> isNumber(value, 1L..32_766L)
        'u', 'z', '^', '&' -> isNumber(value, 1L..Int.MAX_VALUE.toLong())
        'x', 'W' -> isNumber(value, 0L..Int.MAX_VALUE.toLong())
        '/' -> isNumber(value, 0L..32L)
        'V' -> isRange(value, 0xffff)
        'R' -> isRange(value, Int.MAX_VALUE.toLong())
        'B' -> value.startsWith("i") || isNumber(value, 1L..groups.toLong())
        'T' -> timeoutPattern.matches(value)
        'A' -> isAutoList(value)
        'L' -> isLetterList(value, "osn")
        'K' -> isLetterList(value, "thui")
        'M' -> isLetterList(value, "rhd")
        'Q' -> value.split(',').all { it.startsWith("r") || it.startsWith("o") || fakeSizePattern.matches(it) }
        '@' -> value.length in 1..253
        else -> value.isNotEmpty()
    }

    private fun isAutoList(value: String): Boolean {
        val parts = value.split(',')
        return parts.withIndex().all { (index, part) ->
            if (part.startsWith("p")) index == parts.lastIndex && priorityPattern.matches(part)
            else part.isNotEmpty() && part.first() in "trscn"
        }
    }

    private fun isLetterList(value: String, letters: String): Boolean =
        value.split(',').all { it.isNotEmpty() && it.first() in letters }

    private fun isOffset(value: String, maxPosition: Long): Boolean {
        val match = offsetPattern.matchEntire(value) ?: return false
        val (hex, decimal, repeats, skip) = match.destructured
        val position = if (hex.isNotEmpty()) hex.toLongOrNull(16) else if (decimal.isEmpty()) 0L else decimal.toLongOrNull()
        if (position == null || position > maxPosition) return false
        if (repeats.isNotEmpty() && !isNumber(repeats, 1L..Int.MAX_VALUE.toLong())) return false
        return skip.isEmpty() || isNumber(skip, 0L..Int.MAX_VALUE.toLong())
    }

    private fun isNumber(value: String, allowed: LongRange): Boolean = value.toLongOrNull()?.let { it in allowed } == true

    private fun isRange(value: String, max: Long): Boolean {
        val parts = value.split('-')
        return parts.size in 1..2 && parts.all { isNumber(it, 1L..max) }
    }

    private fun hasOpenQuote(text: String): Boolean {
        var quote: Char? = null
        var index = 0
        while (index < text.length) {
            val char = text[index]
            if (quote == null) {
                if (char == '"' || char == '\'') quote = char
            } else if (char == '\\' && text.getOrNull(index + 1) == quote) {
                index++
            } else if (char == quote) {
                quote = null
            }
            index++
        }
        return quote != null
    }

    private fun shown(value: String): String =
        "«" + (if (value.length > MAX_SHOWN_VALUE) value.take(MAX_SHOWN_VALUE) + "…" else value) + "»"

    private fun unknown(label: String) = "NetFix не знает ключ $label"

    private fun missing(label: String) = "После $label не хватает значения"

    private fun refused(label: String) = "Ключ $label не разрешён: он меняет адреса, порты или файлы"
}
