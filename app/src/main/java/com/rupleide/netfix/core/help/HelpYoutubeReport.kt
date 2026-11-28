package com.rupleide.netfix.core.help

internal fun youtubeReportMeasures(initial: String?, lastAfterStep: String?): String = buildString {
    initial?.let { append("Первый замер YouTube: $it\n") }
    lastAfterStep?.takeIf { it != initial }?.let {
        append("Последний замер YouTube после шага: $it\n")
    }
}
