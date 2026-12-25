package com.rupleide.netfix.core.dpibypass

data class BreakCandidate(val strategy: String, val youtubeOk: Int, val youtubeTotal: Int, val averageMs: Long, val video: VideoReport?) {
    val sitesOpen: Boolean get() = youtubeTotal > 0 && youtubeOk * 4 >= youtubeTotal * 3
    val videoGoes: Boolean get() = video != null && !video.blocked && (video.state == VideoState.Loaded || video.state == VideoState.Partial)
    val steady: Boolean get() = sitesOpen && videoGoes && (video?.steadySeconds ?: 0) >= BreakPlan.STEADY_ENOUGH_SECONDS
    val score: Int get() = if (youtubeOk == 0) 0 else (video?.rank ?: 0) * 100 + youtubeOk
}

object BreakPlan {
    const val TOTAL_MS = 15 * 60_000L
    const val FIRST_BATCH = 40
    const val STEADY_ENOUGH_SECONDS = 20
    const val VERIFY_LIMIT_MS = 4 * 60_000L
    const val SECOND_CHECKED = 10
    private const val FIRST_SCAN_END_MS = 4 * 60_000L
    private const val SECOND_SCAN_END_MS = 9 * 60_000L
    private const val TUNE_END_MS = 12 * 60_000L
    private const val BACKUP_START_MS = 13 * 60_000L
    private const val WORTH_STARTING_MS = 60_000L

    fun scanTime(pass: Int, elapsedMs: Long): Long =
        ((if (pass == 0) FIRST_SCAN_END_MS else SECOND_SCAN_END_MS) - elapsedMs).worthIt()

    fun tuneTime(elapsedMs: Long): Long = (TUNE_END_MS - elapsedMs).worthIt()

    fun backupFits(elapsedMs: Long): Boolean = elapsedMs < BACKUP_START_MS

    fun steadyVideo(report: VideoReport?): Boolean = BreakCandidate("", 1, 1, 0, report).steady

    private fun Long.worthIt(): Long = if (this < WORTH_STARTING_MS) 0 else this

    fun better(first: BreakCandidate?, second: BreakCandidate?): BreakCandidate? = when {
        first == null || (second != null && second.score > first.score) -> second
        else -> first
    }

    fun leader(checked: List<BreakCandidate>): BreakCandidate? =
        checked.maxWithOrNull(compareBy<BreakCandidate> { it.steady }.thenBy { it.score }.thenBy { it.video?.speedKbps ?: 0 })

    fun slowStart(best: BreakCandidate): String =
        if (best.video?.state == VideoState.Partial) "Основной сервер видео молчит, работает запасной, поэтому ролик может начаться не сразу." else ""

    fun worthKeeping(found: BreakCandidate?, before: BreakCandidate?): Boolean =
        found != null && found.score > (before?.score ?: 0)

    fun whatIsClosed(best: BreakCandidate?): String = when {
        best == null || best.youtubeOk == 0 -> "Ни один способ не открыл даже сайт YouTube."
        best.video?.state == VideoState.Unknown -> "Сайт YouTube открывается, но ролик для проверки YouTube не отдал."
        best.video?.stoppedAtSecond != null -> "Видео начинается, но сеть обрывает его через несколько секунд."
        else -> "Сайт YouTube открывается, а видео не идёт: похоже, сеть закрыла видеосерверы."
    }
}
