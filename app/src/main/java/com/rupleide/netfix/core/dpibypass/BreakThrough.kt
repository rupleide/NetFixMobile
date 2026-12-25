package com.rupleide.netfix.core.dpibypass

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.help.HelpActions
import com.rupleide.netfix.core.help.HelpApplyResult
import com.rupleide.netfix.core.help.HelpFacts
import com.rupleide.netfix.core.help.HelpFix
import com.rupleide.netfix.core.help.HelpMeasure
import com.rupleide.netfix.core.help.HelpProbes
import com.rupleide.netfix.core.help.HelpSymptom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BreakStep(val title: String) {
    Prepare("Смотрю, что мешает"),
    Current("Проверяю ваш способ"),
    Methods("Перебираю способы"),
    Backup("Пробую Cloudflare"),
    Tune("Придумываю свои варианты"),
    Dns("Подбираю DNS"),
    Final("Проверяю результат"),
    Back("Возвращаю как было")
}

enum class BreakResult { Works, Partly, Nothing, NotStarted }

data class BreakOutcome(val result: BreakResult, val title: String, val text: String, val canSearchOther: Boolean = false, val backupTried: Boolean = false)

object BreakThrough {
    private const val TAG = "BreakThrough"
    private const val REPORT_KEY = "break_through_report"
    private const val DNS_TARGET = "YouTube"
    private const val POLL_MS = 300L
    private const val EXTRA_WAIT_MS = 45_000L
    private const val BACKUP_NETWORK = "backup"
    private const val BACKUP_CONNECT_MS = 25_000L

    private class GiveUp(val title: String, override val message: String) : Exception(message)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lines = mutableListOf<String>()

    @Volatile
    private var job: Job? = null
    @Volatile
    private var stageJob: Job? = null
    @Volatile
    private var tester: StrategyTester? = null
    @Volatile
    private var backupWorks: Boolean? = null
    @Volatile
    private var justChecked: BreakCandidate? = null

    var isRunning by mutableStateOf(false)
        private set
    var stopping by mutableStateOf(false)
        private set
    var step by mutableStateOf(BreakStep.Prepare)
        private set
    var startedAt by mutableStateOf(0L)
        private set
    var outcome by mutableStateOf<BreakOutcome?>(null)
        private set
    private var ownDetail by mutableStateOf("")

    val visible: Boolean get() = isRunning || outcome != null

    val detail: String
        get() = when {
            StrategyTestManager.isVerifying -> StrategyTestManager.steadySecond?.let { "Лучший способ: ролик идёт $it с" }
                ?: StrategyTestManager.verifyMessage.substringAfter(": ").replaceFirstChar { it.uppercase() }
            StrategyTestManager.isTesting -> scanDetail()
            DeepTune.isRunning -> DeepTune.progress
            step == BreakStep.Dns -> HelpActions.progressText ?: ownDetail
            else -> ownDetail
        }

    private fun scanDetail(): String {
        if (StrategyTestManager.scanFinalTotal > 0) return "Уточняю лучшие: ${StrategyTestManager.scanFinalDone} из ${StrategyTestManager.scanFinalTotal}"
        val found = StrategyTestManager.testResults.count { StrategyTester.isSuccessfulStatus(it.third) }
        val checked = "Проверено ${StrategyTestManager.currentTestIndex} из ${StrategyTestManager.totalStrategiesCount}"
        return if (found > 0) "$checked, подходят $found" else checked
    }

    private fun elapsed(): Long = System.currentTimeMillis() - startedAt

    private fun go(next: BreakStep, text: String = "") {
        step = next
        ownDetail = text
    }

    private fun log(line: String) {
        val second = elapsed() / 1000
        synchronized(lines) { lines += "%d:%02d %s".format(second / 60, second % 60, line) }
        AppDebugManager.i(TAG, line)
    }

    fun report(context: Context): String? = context.getPreferences().getString(REPORT_KEY, null)

    fun close() {
        if (!isRunning) outcome = null
    }

    fun recover(context: Context) {
        if (!BreakSnapshot.exists(context)) return
        BreakSnapshot.bringBack(context)
        AppDebugManager.i(TAG, "Прошлая попытка прервалась, вернул настройки как были")
    }

    fun stop() {
        if (!isRunning || stopping || step == BreakStep.Back) return
        stopping = true
        job?.cancel()
        val active = tester
        scope.launch {
            StrategyTestManager.stopVerification()
            stageJob?.cancel()
            DeepTune.stop()
            active?.abortActiveChecks()
        }
    }

    fun start(context: Context, searchOther: Boolean = false) {
        if (isRunning || StrategyTestManager.isTesting || StrategyTestManager.isVerifying || DeepTune.isRunning) return
        val app = context.applicationContext
        synchronized(lines) { lines.clear() }
        outcome = null
        backupWorks = null
        stopping = false
        startedAt = System.currentTimeMillis()
        go(BreakStep.Prepare)
        isRunning = true
        job = scope.launch {
            val wasOn = HelpActions.bypassUp()
            var result: BreakOutcome? = null
            var keep = false
            try {
                result = execute(app, searchOther)
                keep = result.result == BreakResult.Works || result.result == BreakResult.Partly
            } catch (reason: GiveUp) {
                result = BreakOutcome(BreakResult.NotStarted, reason.title, reason.message)
            } catch (_: CancellationException) {
                log("Остановлено")
            } catch (error: Exception) {
                AppDebugManager.e(TAG, "Попытка прервалась ошибкой", error)
                log("Ошибка: ${error.javaClass.simpleName}")
                result = BreakOutcome(BreakResult.NotStarted, "Что-то пошло не так", "Попытка прервалась. Вернул всё как было.")
            } finally {
                withContext(NonCancellable) {
                    if (keep) BreakSnapshot.forget(app) else putBack(app, wasOn)
                    result?.let { log("Итог: ${it.title}. ${it.text}") }
                    val text = synchronized(lines) { lines.joinToString("\n") }
                    app.getPreferences().edit().putString(REPORT_KEY, text).apply()
                    tester = null
                    stageJob = null
                    outcome = result?.copy(backupTried = backupWorks != null)
                    stopping = false
                    isRunning = false
                }
            }
        }
    }

    private suspend fun putBack(app: Context, wasOn: Boolean) {
        if (!BreakSnapshot.exists(app)) return
        go(BreakStep.Back, "Ещё несколько секунд")
        stageJob?.join()
        while (StrategyTestManager.isTesting || StrategyTestManager.isVerifying || DeepTune.isRunning) delay(POLL_MS)
        StrategyTester(app).stopRunningVpnForTests()
        BreakSnapshot.bringBack(app)
        WarpBackup.refresh(app)
        withContext(Dispatchers.Main) { StrategyTestManager.reloadSavedState(app) }
        if (wasOn) HelpActions.startNetFix(app)
    }

    private suspend fun execute(app: Context, searchOther: Boolean): BreakOutcome {
        val prefs = app.getPreferences()
        if (SiteList.leavesOutYoutube(prefs)) throw GiveUp("YouTube убран из обхода", "Список «Сайты» не пускает YouTube через обход. Измените его в «Настройках», «Обход приложений», и попробуйте снова.")
        val facts = prepare(app)
        val kind = facts.networkKind ?: throw GiveUp("Нет сети", "Подключитесь к Wi-Fi или мобильной сети и попробуйте снова.")
        val discordWanted = StrategyTester.discordCheckEnabled(prefs)
        val scanKeys = listOf(StrategyTester.KEY_SCAN_CHECK_DISCORD, StrategyTester.KEY_SCAN_ALL, ScanSize.KEY)
        val scanSettings = com.rupleide.netfix.core.help.HelpSnapshot.capture(prefs, scanKeys)

        BreakSnapshot.take(app)
        val known = StrategyTestManager.workedBefore(app)
        val original = HelpProbes.currentStrategy(app)
        StrategyTester(app).stopRunningVpnForTests()
        prefs.edit()
            .putBoolean("service_enabled", false)
            .putBoolean(StrategyTester.KEY_SCAN_CHECK_DISCORD, false)
            .putBoolean(StrategyTester.KEY_SCAN_ALL, false)
            .putInt(ScanSize.KEY, BreakPlan.FIRST_BATCH + 20)
            .apply()
        val backupWasOn = prefs.getBoolean(WarpBackup.KEY_ON, false)
        if (backupWasOn) WarpBackup.setOn(app, false)
        val changes = unlock(app, facts)

        go(BreakStep.Current, "Это около минуты")
        val worker = StrategyTester(app)
        tester = worker
        worker.prepareLiveHosts()
        VideoReach.check(app, VideoTargets.networkId(app, kind), secondLink = true)?.let { log("Без NetFix: ${it.text}") }
        val before = original?.let { strategy ->
            justChecked?.takeIf { searchOther && it.strategy == strategy } ?: watched(worker, probe(worker, strategy))
        }
        justChecked = before
        before?.let { log("Текущий способ: ${describe(it)}") }

        var best: BreakCandidate? = null
        if (!searchOther && before?.steady == true) {
            best = before
        } else {
            best = search(app, kind, worker, known, if (searchOther) original else null)
        }

        if (backupWorks == true) return switchToBackup(app, kind, original, scanSettings, changes)

        val steady = best?.steady == true
        if (best == null || (!steady && !BreakPlan.worthKeeping(best, before))) {
            val closed = if (searchOther && before?.steady == true) "Другого способа, на котором ролик идёт без остановок, не нашлось." else BreakPlan.whatIsClosed(best ?: before)
            return BreakOutcome(BreakResult.Nothing, "Пробить не получилось", listOfNotNull(closed, "Cloudflare тоже не помог.".takeIf { backupWorks == false }, blockedBy(facts), "Вернул всё как было. Попробуйте другую сеть.").joinToString(" "))
        }

        if (HelpProbes.currentStrategy(app)?.let(StrategyTester::normalizeStrategy) != StrategyTester.normalizeStrategy(best.strategy)) {
            withContext(Dispatchers.Main) { StrategyTestManager.chooseConfigFor(app, kind, best.strategy) }
        }
        if (best !== before) withContext(Dispatchers.Main) { StrategyTestManager.rememberCheck(app, kind, best) }
        prefs.edit().remove(DeepTune.PREV_KEY_PREFIX + kind.preferenceSuffix).remove(DeepTune.PREV_CASCADE_OFF_KEY).apply()
        com.rupleide.netfix.core.help.HelpSnapshot.restore(prefs, scanSettings)

        go(BreakStep.Dns, "Включаю NetFix")
        val name = StrategyTestManager.getStrategyName(best.strategy, app)
        val started = HelpActions.startNetFix(app)
        HelpActions.awaitBypassSettled(app)
        if (started != HelpApplyResult.Done) {
            log("NetFix не включился")
            return BreakOutcome(BreakResult.Partly, "Способ нашёлся, но NetFix не включился", "Включён способ «$name». Нажмите большую кнопку на главном экране.")
        }
        val dns = fixDns(app, facts)

        go(BreakStep.Final, "Открываю YouTube через NetFix")
        val measured = HelpMeasure.measure(app, HelpSymptom.YoutubeDown, facts, null)
        log("Проверка через NetFix: ${measured?.text ?: "не получилась"}")

        val sameMethod = best === before
        val extra = listOfNotNull(dns, changes, "Cloudflare выключил, он не понадобился.".takeIf { backupWasOn }, "Discord при этом не проверял.".takeIf { discordWanted && !sameMethod }).joinToString(" ")
        val reopen = "Закройте YouTube полностью и откройте снова."
        return when {
            !steady -> BreakOutcome(BreakResult.Partly, "Стало лучше, но не идеально", listOf(BreakPlan.whatIsClosed(best), "Оставил лучший из найденных: «$name».", extra, reopen).filter { it.isNotBlank() }.joinToString(" "))
            measured?.partial == true || measured?.success == false -> BreakOutcome(BreakResult.Partly, "Способ нашёлся, проверьте YouTube", listOf("На способе «$name» ролик шёл, но через включённый NetFix ответило не всё.", extra, reopen).filter { it.isNotBlank() }.joinToString(" "), canSearchOther = true)
            sameMethod -> BreakOutcome(BreakResult.Works, "По проверке видео идёт", listOf("Ролик минуту шёл без остановок на вашем способе «$name».", BreakPlan.slowStart(best), extra, reopen, "Не поможет, поищу другой способ.").filter { it.isNotBlank() }.joinToString(" "), canSearchOther = true)
            else -> BreakOutcome(BreakResult.Works, "Получилось", listOf("Ролик минуту шёл без остановок. Включён способ «$name».", BreakPlan.slowStart(best), extra, reopen).filter { it.isNotBlank() }.joinToString(" "))
        }
    }

    private suspend fun prepare(app: Context): HelpFacts {
        if (HelpProbes.otherVpnActive(app)) throw GiveUp("Включён другой VPN", StrategyTestManager.OTHER_VPN_MESSAGE)
        val facts = HelpProbes.collect(app, HelpSymptom.YoutubeDown, null)
        if (!facts.internetDirect) throw GiveUp("Нет интернета", "Интернет не работает даже без NetFix. Проверьте Wi-Fi или мобильную сеть.")
        if (facts.vpnPermissionMissing) throw GiveUp("Нужно разрешение", "Сначала один раз включите NetFix на главном экране и разрешите подключение.")
        log("Сеть ${facts.networkKind?.displayName}, подмена адресов: ${if (facts.networkDnsSpoofed) "да" else "нет"}, частный DNS: ${if (facts.privateDnsActive) "да" else "нет"}")
        return facts
    }

    private suspend fun unlock(app: Context, facts: HelpFacts): String? {
        val prefs = app.getPreferences()
        val done = mutableListOf<String>()
        if (!facts.targetInBypass && facts.targetPackage != null) {
            HelpActions.apply(app, HelpFix.AddAppToBypass, facts)
            done += "YouTube теперь идёт через NetFix."
        }
        if (!CompatibilityManager.isLatestBehavior(prefs)) {
            CompatibilityManager.enableEverythingNew(prefs)
            done += "Включил новое из этой версии."
        } else {
            val switchedOff = CompatFeature.entries
                .filter { it.onByDefault && !it.name.startsWith("Tg") && it != CompatFeature.BatterySaver && !CompatibilityManager.featureEnabled(prefs, it) }
            switchedOff.forEach { CompatibilityManager.setFeature(prefs, it, true) }
            if (switchedOff.isNotEmpty()) done += "Включил то, что было выключено в «Тонкой настройке»."
        }
        if (PlainStrategy.userOn(prefs)) {
            PlainStrategy.setUserOn(prefs, false)
            done += "Выключил «Только мой способ»."
        }
        VideoCascade.turnOnAgain(prefs)
        prefs.edit().putBoolean("wants_youtube_bypass", true).apply()
        done.forEach { log(it) }
        return done.joinToString(" ").ifBlank { null }
    }

    private suspend fun search(app: Context, kind: NetworkKind, worker: StrategyTester, known: List<String>, except: String?): BreakCandidate? {
        val prefs = app.getPreferences()
        val exceptKey = except?.let(StrategyTester::normalizeStrategy)
        val every = (StrategyTester.scanStrategies(prefs) + FreshStrategies.stillNeeded(prefs, known)).distinct()
        val tried = mutableSetOf<String>()
        var best: BreakCandidate? = null

        for (pass in 0..1) {
            if (pass == 1) {
                tryBackup(app)
                if (backupWorks == true) return best
            }
            val limit = BreakPlan.scanTime(pass, elapsed())
            val batch = if (pass == 0) ScanSize.pick(every, known, BreakPlan.FIRST_BATCH) else every - tried
            if (limit == 0L || batch.isEmpty()) continue
            go(BreakStep.Methods)
            val scan = StrategyTestManager.startTesting(app, ScanBatch(batch, keepEarlier = pass > 0)) ?: continue
            waitFor(scan, limit) { StrategyTestManager.finishScanEarly() }
            if (StrategyTestManager.hasConnectionError) {
                throw GiveUp("Поиск прервался", (StrategyTestManager.scanErrorText ?: "Пропал интернет.") + " Вернул всё как было.")
            }
            tried += batch.take(StrategyTestManager.currentTestIndex)
            val passed = StrategyTestManager.testResults
                .filter { StrategyTester.isSuccessfulStatus(it.third) && (it.second in batch || (pass == 0 && StrategyTestManager.isCustomStrategy(it.second))) && StrategyTester.normalizeStrategy(it.second) != exceptKey }
                .sortedByDescending { StrategyTester.successScore(it.third) ?: 0.0 }
                .map { it.second }
            log("Проход ${pass + 1}: проверено ${tried.size}, подходят ${passed.size}. Причины неудач: ${BlockStats.summary() ?: "нет"}")
            if (passed.isEmpty()) continue
            val verify = StrategyTestManager.startVerification(app, verifyScope(kind), among = passed.take(BreakPlan.SECOND_CHECKED)) ?: continue
            waitFor(verify, BreakPlan.VERIFY_LIMIT_MS) { StrategyTestManager.stopVerification() }
            val leader = BreakPlan.leader(
                StrategyTestManager.verifySoFar.map { BreakCandidate(it.strategy, it.youtubeOk, it.youtubeTotal, it.averageMs, it.video) }
            )
            if (leader == null) {
                log("За проход ни один способ не успел провериться")
                continue
            }
            go(BreakStep.Final, "Смотрю ролик на лучшем способе")
            val checked = if (leader.steady) leader else watched(worker, leader)
            log("Лучший за проход: ${describe(checked)}")
            best = BreakPlan.better(best, checked)
            if (best?.steady == true) return best
        }

        val limit = BreakPlan.tuneTime(elapsed())
        if (limit == 0L) return best
        go(BreakStep.Tune)
        val base = best?.strategy ?: HelpProbes.currentStrategy(app) ?: every.first()
        withContext(Dispatchers.Main) { StrategyTestManager.chooseConfigFor(app, kind, base) }
        DeepTune.start(app, limitMs = limit)
        val stopAt = System.currentTimeMillis() + limit + EXTRA_WAIT_MS
        while (DeepTune.isRunning) {
            if (System.currentTimeMillis() > stopAt) DeepTune.stop()
            delay(POLL_MS)
        }
        log("Свои варианты: ${DeepTune.progress}")
        if (!DeepTune.changed) return best
        val own = HelpProbes.currentStrategy(app) ?: return best
        go(BreakStep.Final, "Смотрю ролик на новом способе")
        val checked = watched(worker, probe(worker, own))
        log("Свой вариант: ${describe(checked)}")
        return BreakPlan.better(best, checked)
    }

    private suspend fun tryBackup(app: Context) {
        if (!BreakPlan.backupFits(elapsed())) return
        go(BreakStep.Backup, "Подключаюсь к Cloudflare")
        VideoTargets.forget()
        try {
            val report = WarpBackup.tryOut(app) { port ->
                val probe = VideoProbe(app, BACKUP_NETWORK)
                ownDetail = "Проверяю видео"
                val first = withContext(Dispatchers.IO) { probe.check(port) }
                if (first.blocked || (first.state != VideoState.Loaded && first.state != VideoState.Partial)) first
                else probe.watchSteadily(port, first) { second -> ownDetail = "Ролик идёт $second из ${VideoProbe.STEADY_SECONDS} с" }
            }
            if (report == null) {
                if (WarpBackup.available(app) && WarpBackup.agreed(app)) backupWorks = false
                log("Запасной путь: ${if (backupWorks == null) "не проверял" else "не подключился"}")
                return
            }
            backupWorks = BreakPlan.steadyVideo(report)
            log("Запасной путь: ${report.detailText}")
        } finally {
            VideoTargets.forget()
        }
    }

    private suspend fun switchToBackup(app: Context, kind: NetworkKind, original: String?, scanSettings: Map<String, Any?>, changes: String?): BreakOutcome {
        go(BreakStep.Final, "Включаю NetFix")
        if (original != null && HelpProbes.currentStrategy(app)?.let(StrategyTester::normalizeStrategy) != StrategyTester.normalizeStrategy(original)) {
            withContext(Dispatchers.Main) { StrategyTestManager.chooseConfigFor(app, kind, original) }
        }
        com.rupleide.netfix.core.help.HelpSnapshot.restore(app.getPreferences(), scanSettings)
        WarpBackup.setOn(app, true)
        val started = HelpActions.startNetFix(app)
        HelpActions.awaitBypassSettled(app)
        val connectBy = System.currentTimeMillis() + BACKUP_CONNECT_MS
        while (started == HelpApplyResult.Done && WarpBackup.state != WarpState.Working && System.currentTimeMillis() < connectBy) delay(POLL_MS)
        return when {
            started != HelpApplyResult.Done ->
                BreakOutcome(BreakResult.Partly, "Cloudflare работает, но NetFix не включился", "Нажмите большую кнопку на главном экране.")
            WarpBackup.state != WarpState.Working ->
                BreakOutcome(BreakResult.Partly, "Cloudflare ещё подключается", "Подождите минуту и откройте YouTube.")
            else ->
                BreakOutcome(BreakResult.Works, "Получилось", listOfNotNull("Помог Cloudflare: ролик минуту шёл без остановок.", changes, "Закройте YouTube полностью и откройте снова.").joinToString(" "))
        }
    }

    private suspend fun waitFor(stage: Job, limitMs: Long, finish: () -> Unit) {
        stageJob = stage
        val finishAt = System.currentTimeMillis() + limitMs
        while (stage.isActive) {
            val now = System.currentTimeMillis()
            if (now > finishAt) finish()
            if (now > finishAt + EXTRA_WAIT_MS) stage.cancel()
            delay(POLL_MS)
        }
        stage.join()
        stageJob = null
    }

    private fun verifyScope(kind: NetworkKind) =
        if (kind == NetworkKind.Mobile) StrategyTestManager.VerifyScope.Mobile else StrategyTestManager.VerifyScope.Wifi

    private suspend fun probe(worker: StrategyTester, strategy: String): BreakCandidate {
        val probe = worker.probeStrategy(strategy)
        return BreakCandidate(strategy, probe.youtubeOk, probe.youtubeTotal, probe.averageMs, probe.video)
    }

    private suspend fun watched(worker: StrategyTester, candidate: BreakCandidate): BreakCandidate {
        val report = candidate.video
        if (report == null || !candidate.sitesOpen || !candidate.videoGoes) return candidate
        return candidate.copy(video = worker.watchVideo(candidate.strategy, report) { second ->
            ownDetail = "Ролик идёт $second из ${VideoProbe.STEADY_SECONDS} с"
        })
    }

    private suspend fun fixDns(app: Context, facts: HelpFacts): String? {
        if (facts.privateDnsActive) return null
        ownDetail = "Проверяю, как DNS открывает YouTube"
        if (HelpActions.currentDnsOpens(app, DNS_TARGET)) {
            log("DNS менять не нужно")
            return null
        }
        val prefs = app.getPreferences()
        val before = com.rupleide.netfix.core.help.HelpSnapshot.capture(prefs)
        val applied = HelpActions.apply(app, HelpFix.TunnelDnsBest, facts, dnsTarget = DNS_TARGET)
        val text = HelpActions.lastChoice
        log("DNS: ${text ?: (applied as? HelpApplyResult.Failed)?.reason ?: "без изменений"}")
        if (applied != HelpApplyResult.Done) return null
        HelpActions.restartAffected(app, com.rupleide.netfix.core.help.HelpSnapshot.changedKeys(prefs, before), strategyAlreadyApplied = true)
        HelpActions.awaitBypassSettled(app)
        return "Поменял DNS на тот, с которым YouTube открывается."
    }

    private fun blockedBy(facts: HelpFacts): String? =
        "В телефоне включён «Частный DNS», он мешает NetFix.".takeIf { facts.privateDnsActive && !facts.isTv }

    private fun describe(candidate: BreakCandidate): String =
        "YouTube ${candidate.youtubeOk}/${candidate.youtubeTotal}, ${candidate.video?.detailText ?: "видео не проверено"}: ${candidate.strategy}"
}
