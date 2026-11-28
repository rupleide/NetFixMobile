package com.rupleide.netfix.core.dpibypass

object StrategyShare {
    const val MARKER = "Способ NetFix"
    private const val MAX_TEXT = 4000
    private val namePattern = Regex("«([^»\\n]{1,60})»")

    data class Shared(val name: String?, val command: String)

    fun shareText(name: String?, command: String): String {
        val title = if (name.isNullOrBlank()) MARKER else "$MARKER «${name.trim()}»"
        return "$title\n$command\n\nЧтобы добавить: «Поделиться» → NetFix или вставьте в «Свой способ»"
    }

    fun extract(text: String?): Shared? {
        if (text.isNullOrBlank() || text.length > MAX_TEXT) return null
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val command = lines
            .map { sanitizePastedByeDpiCommand(it) }
            .firstOrNull { isCommand(it) }
            ?: return null
        val name = lines.firstOrNull { it.startsWith(MARKER) }
            ?.let { namePattern.find(it)?.groupValues?.get(1)?.trim() }
            ?.takeIf { it.isNotEmpty() }
        return Shared(name, command)
    }

    private fun isCommand(line: String): Boolean {
        val args = runCatching { shellSplit(line) }.getOrNull() ?: return false
        return args.size >= 2 && args.first().startsWith("-") && args.first().length > 1
    }
}
