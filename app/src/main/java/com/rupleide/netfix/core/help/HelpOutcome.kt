package com.rupleide.netfix.core.help

enum class HelpOutcomeKind(val label: String, val total: String) {
    Helped("помогло", "Помогло"),
    Done("сделано", "Сделано"),
    DidNotHelp("не помогло, вернул", "Не помогло"),
    Worse("стало хуже, вернул", "Стало хуже"),
    Failed("не получилось", "Не получилось"),
    Skipped("пропущено", "Пропущено"),
    Read("прочитано", "")
}

object HelpOutcome {
    const val FASTER_PERCENT = 20

    fun kindOf(role: HelpFixRole, answer: HelpAnswer, note: String?): HelpOutcomeKind = when (answer) {
        HelpAnswer.Worked -> HelpOutcomeKind.Helped
        HelpAnswer.Applied, HelpAnswer.Manual -> HelpOutcomeKind.Done
        HelpAnswer.Same -> if (role == HelpFixRole.Change) HelpOutcomeKind.DidNotHelp else HelpOutcomeKind.Done
        HelpAnswer.Worse -> HelpOutcomeKind.Worse
        HelpAnswer.Skipped -> when {
            role == HelpFixRole.Advice -> HelpOutcomeKind.Read
            note != null -> HelpOutcomeKind.Failed
            else -> HelpOutcomeKind.Skipped
        }
    }

    fun summary(kinds: List<HelpOutcomeKind>): String =
        HelpOutcomeKind.entries
            .filter { it.total.isNotEmpty() }
            .mapNotNull { kind -> kinds.count { it == kind }.takeIf { it > 0 }?.let { "${kind.total}: $it" } }
            .joinToString(", ")

    fun onlySkipped(kinds: List<HelpOutcomeKind>): Boolean =
        kinds.any { it == HelpOutcomeKind.Skipped } && kinds.all { it == HelpOutcomeKind.Skipped || it == HelpOutcomeKind.Read }

    fun keepsChange(fix: HelpFix, answer: HelpAnswer, note: String?): Boolean =
        fix.kind == HelpFixKind.Auto && kindOf(fix.role, answer, note) in setOf(HelpOutcomeKind.Helped, HelpOutcomeKind.Done)

    fun stateText(symptom: HelpSymptom?, facts: HelpFacts?): String? {
        if (facts == null) return null
        val proxyOnly = symptom == HelpSymptom.TelegramNoConnect || symptom == HelpSymptom.TelegramDrops || symptom == HelpSymptom.TelegramSlowMedia
        if (proxyOnly) return if (facts.tgProxyRunning) "Прокси Telegram включён" else "Прокси Telegram выключен"
        val netFix = if (facts.bypassRunning) "NetFix включён" else "NetFix выключен"
        val app = when {
            facts.targetLabel != null -> facts.targetLabel to facts.targetInBypass
            facts.browserLabel != null -> facts.browserLabel to facts.browserInBypass
            else -> return netFix
        }
        return "$netFix. ${app.first} ${if (app.second) "идёт через NetFix" else "идёт мимо NetFix"}"
    }

    fun notFasterText(currentKbps: Long?, bestKbps: Long): String {
        if (currentKbps == null) return "Скорость текущего способа замерить не вышло, лучший другой дал $bestKbps КБ/с"
        val speeds = "Сейчас видео $currentKbps КБ/с, лучший другой способ дал $bestKbps КБ/с"
        return if (bestKbps <= currentKbps) {
            "$speeds. Текущий не медленнее, оставил его"
        } else {
            "$speeds. Способ меняю, только если он быстрее больше чем на $FASTER_PERCENT%: скорость и сама скачет от замера к замеру"
        }
    }

    fun isFaster(currentKbps: Long?, bestKbps: Long): Boolean = bestKbps > (currentKbps ?: 0L) * (100 + FASTER_PERCENT) / 100.0

    fun fasterText(name: String, currentKbps: Long?, bestKbps: Long): String =
        "Включил «$name»: видео $bestKbps КБ/с, ${currentKbps?.let { "было $it КБ/с" } ?: "раньше замерить не вышло"}"
}
