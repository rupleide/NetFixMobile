package com.rupleide.netfix.core.help

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rupleide.netfix.BuildConfig
import com.rupleide.netfix.core.debug.AppDebugManager as Log
import com.rupleide.netfix.core.dpibypass.appListMode
import com.rupleide.netfix.core.dpibypass.getPreferences
import com.rupleide.netfix.core.dpibypass.goesThroughNetFix
import com.rupleide.netfix.core.tgproxy.TgProxyStatsSample
import com.rupleide.netfix.service.VendorAutoStartHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HelpStage { Pick, PickApp, PickDetail, Checking, Fix, Applying, Verify, Done, Report }

enum class HelpReportStep { Consent, Building, Ready }

data class HelpAutoCheck(val passed: Boolean, val text: String, val problem: String? = null)

data class HelpAttempt(val fix: HelpFix, val answer: HelpAnswer, val note: String? = null, val title: String = fix.titleFor(null)) {
    val kind: HelpOutcomeKind get() = HelpOutcome.kindOf(fix.role, answer, note)
    val reportLine: String get() = describeAttempt(fix, answer, note)
}

fun describeAttempt(fix: HelpFix, answer: HelpAnswer, note: String?): String = when {
    answer == HelpAnswer.Skipped && fix.role == HelpFixRole.Advice -> "Показан совет"
    answer == HelpAnswer.Skipped && note != null -> "Не получилось ($note)"
    else -> answer.label + (note?.let { " ($it)" } ?: "")
}

object HelpSession {
    internal const val RESTART_SCAN_REQUEST = "resume_scan_after_full_exit"

    internal fun shouldResumeScanAfterFullExit(context: Context): Boolean =
        context.getPreferences().getBoolean(RESTART_SCAN_REQUEST, false)

    internal fun saveScanContinuation(editor: android.content.SharedPreferences.Editor) {
        if (stage == HelpStage.Fix && currentFix == HelpFix.RestartNetFix) {
            editor.putBoolean(RESTART_SCAN_REQUEST, true)
        }
    }

    internal fun resumeScanAfterFullExit(context: Context) {
        if (!shouldResumeScanAfterFullExit(context)) return
        context.getPreferences().edit().remove(RESTART_SCAN_REQUEST).apply()
        reset()
        symptom = HelpSymptom.ScanZero
        runChecks(context, afterFullExit = true)
    }
    private const val TAG = "Help"
    private const val MAX_CHAT_TEXT = 3500
    private const val MAX_CAPTION = 1000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val timeFormat = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())

    var stage by mutableStateOf(HelpStage.Pick)
        private set
    var symptom by mutableStateOf<HelpSymptom?>(null)
        private set
    var pickedPackage by mutableStateOf<String?>(null)
        private set
    var facts by mutableStateOf<HelpFacts?>(null)
        private set
    var findings by mutableStateOf<List<HelpFinding>>(emptyList())
        private set
    var queue by mutableStateOf<List<HelpFix>>(emptyList())
        private set
    var index by mutableStateOf(0)
        private set
    var errorText by mutableStateOf<String?>(null)
        private set
    var baseline by mutableStateOf<HelpScore?>(null)
        private set
    var pendingConsent by mutableStateOf<Intent?>(null)
        private set
    var solved by mutableStateOf(false)
        private set
    var reportStep by mutableStateOf(HelpReportStep.Consent)
        private set
    var reportFile by mutableStateOf<java.io.File?>(null)
        private set
    var autoCheck by mutableStateOf<HelpAutoCheck?>(null)
        private set
    var checking by mutableStateOf(false)
        private set
    var waitingForUser by mutableStateOf(false)
        private set
    var notice by mutableStateOf<String?>(null)
    var appliedNote by mutableStateOf<String?>(null)
        private set
    var busyText by mutableStateOf<String?>(null)
        private set
    var userNote by mutableStateOf("")
    var userProvider by mutableStateOf("")
    var detail by mutableStateOf<HelpDetail?>(null)
        private set
    val attempts = mutableStateListOf<HelpAttempt>()
    val earlier = mutableStateListOf<HelpAttempt>()

    private var fixSnapshot: Map<String, Any?>? = null
    var scoreBeforeFix by mutableStateOf<HelpScore?>(null)
        private set
    var scoreAfterFix by mutableStateOf<HelpScore?>(null)
        private set
    private var initialYoutubeMeasure: String? = null
    private var lastYoutubeStepMeasure: String? = null
    private var telegramBaseline: TgProxyStatsSample? = null
    private val triedStrategies = mutableSetOf<String>()
    private var loggingWasOff = false
    private var loggingOwned = false
    private var job: Job? = null

    val currentFix: HelpFix? get() = queue.getOrNull(index)

    val isBusy: Boolean get() = stage == HelpStage.Checking || stage == HelpStage.Applying || reportStep == HelpReportStep.Building

    fun reset() {
        if (isBusy) return
        rememberAppliedChanges()
        stage = HelpStage.Pick
        symptom = null
        detail = null
        youtubeExtras = null
        userProvider = ""
        pickedPackage = null
        facts = null
        findings = emptyList()
        queue = emptyList()
        index = 0
        errorText = null
        baseline = null
        pendingConsent = null
        solved = false
        reportStep = HelpReportStep.Consent
        reportFile = null
        userNote = ""
        autoCheck = null
        waitingForUser = false
        notice = null
        appliedNote = null
        attempts.clear()
        fixSnapshot = null
        scoreBeforeFix = null
        scoreAfterFix = null
        initialYoutubeMeasure = null
        lastYoutubeStepMeasure = null
        telegramBaseline = null
        triedStrategies.clear()
        HelpActions.resetDnsChoice()
    }

    private fun rememberAppliedChanges() {
        val fix = currentFix
        val app = appContext
        if (stage == HelpStage.Verify && fixSnapshot != null && fix != null && app != null) {
            record(app, fix, HelpAnswer.Applied, "ответа не было, изменение осталось")
        }
        attempts.filter { HelpOutcome.keepsChange(it.fix, it.answer, it.note) }.forEach { kept ->
            earlier.removeAll { it.title == kept.title }
            earlier.add(kept)
        }
    }

    fun choose(context: Context, chosen: HelpSymptom) {
        reset()
        if (chosen != HelpSymptom.Other && scanGoesOn()) {
            notice = "Сейчас идёт подбор или проверка способов. Дождитесь конца и выберите проблему снова."
            return
        }
        symptom = chosen
        Log.i(TAG, "Помощник: выбрана проблема «${chosen.title}»")
        when {
            chosen == HelpSymptom.Other -> openReport()
            chosen.needsAppPick -> stage = HelpStage.PickApp
            HelpDetail.optionsFor(chosen).isNotEmpty() -> stage = HelpStage.PickDetail
            else -> runChecks(context)
        }
    }

    private fun scanGoesOn(): Boolean =
        com.rupleide.netfix.core.dpibypass.StrategyTestManager.isTesting ||
            com.rupleide.netfix.core.dpibypass.StrategyTestManager.isVerifying ||
            com.rupleide.netfix.core.dpibypass.BreakThrough.isRunning

    fun pickDetail(context: Context, chosen: HelpDetail) {
        detail = chosen
        Log.i(TAG, "Помощник: не работает «${chosen.title}»")
        runChecks(context)
    }

    fun pickApp(context: Context, packageName: String) {
        pickedPackage = packageName
        runChecks(context)
    }

    fun back() {
        if (isBusy) return
        when (stage) {
            HelpStage.PickApp, HelpStage.PickDetail, HelpStage.Done -> reset()
            HelpStage.Report -> if (reportStep == HelpReportStep.Consent) {
                if (queue.isEmpty()) reset() else stage = HelpStage.Done
            } else {
                stage = HelpStage.Done
            }
            HelpStage.Fix, HelpStage.Verify -> reset()
            else -> Unit
        }
    }

    fun runChecks(context: Context, afterFullExit: Boolean = false) {
        val chosen = symptom ?: return
        stage = HelpStage.Checking
        errorText = null
        val app = context.applicationContext
        job = scope.launch {
            HelpActions.awaitCloudflare()
            val collected = try {
                HelpProbes.collect(app, chosen, pickedPackage, detail)
            } catch (e: Exception) {
                Log.e(TAG, "Помощник: проверка упала", e)
                HelpFacts(detail = detail)
            }
            appContext = app
            telegramBaseline = HelpMeasure.telegramSample()
            baseline = if (afterFullExit || HelpMeasure.kindFor(chosen, collected) == HelpMeasureKind.TelegramTraffic) null else try {
                HelpMeasure.measure(app, chosen, collected, telegramBaseline, explain = true)
            } catch (e: Exception) {
                null
            }
            if (chosen == HelpSymptom.YoutubeDown && initialYoutubeMeasure == null) {
                initialYoutubeMeasure = baseline?.full
            }
            facts = if (baseline != null) collected.copy(currentProbe = null) else collected
            rebuildFindings()
            queue = when {
                afterFullExit -> listOf(HelpFix.RescanNetwork)
                chosen == HelpSymptom.ScanZero && baseline?.success == true -> listOf(HelpFix.RestartNetFix)
                else -> HelpPlanner.fixes(chosen, collected).let {
                    if (baseline?.success == true) HelpPlanner.whenVideoIsFine(it, chosen, collected) else it
                }
            }
            index = 0
            Log.i(TAG, "Помощник: замер ${baseline?.full}; найдено ${findings.joinToString(" | ") { it.text }}; план: ${queue.joinToString { it.name }}")
            stage = if (queue.isEmpty()) HelpStage.Done else HelpStage.Fix
        }
    }

    private var appContext: Context? = null

    private fun rebuildFindings() {
        val chosen = symptom ?: return
        val current = facts ?: return
        val list = HelpPlanner.findings(chosen, current).toMutableList()
        baseline?.let { score ->
            score.problem?.let { list.add(0, HelpFinding(HelpLevel.Warn, it)) }
            list.add(0, HelpFinding(if (score.success) HelpLevel.Ok else HelpLevel.Bad, score.text))
        }
        findings = list.distinctBy { it.text }.sortedBy { if (it.level == HelpLevel.Bad) 0 else if (it.level == HelpLevel.Warn) 1 else 2 }
    }

    private fun refreshFacts() {
        val app = appContext ?: return
        val current = facts ?: return
        val prefs = app.getPreferences()
        val privateDns = HelpProbes.privateDnsHost(app)
        com.rupleide.netfix.core.dpibypass.WarpBackup.refresh(app)
        val tgRunningNow = com.rupleide.netfix.core.tgproxy.TgProxyController.isRunning
        facts = current.copy(
            bypassWanted = prefs.getBoolean("wants_youtube_bypass", true),
            cloudflareOffer = com.rupleide.netfix.core.dpibypass.WarpBackup.canOffer(app),
            cloudflareOn = com.rupleide.netfix.core.dpibypass.WarpBackup.enabled,
            cloudflareSilent = com.rupleide.netfix.core.dpibypass.WarpBackup.state == com.rupleide.netfix.core.dpibypass.WarpState.Silent,
            bypassRunning = com.rupleide.netfix.core.dpibypass.ServiceManager.isConnected ||
                com.rupleide.netfix.data.appStatus.first == com.rupleide.netfix.data.AppStatus.Running,
            tgProxyRunning = tgRunningNow,
            tgPortOpen = when {
                !tgRunningNow -> false
                !current.tgProxyRunning -> true
                else -> current.tgPortOpen
            },
            secureDnsOn = com.rupleide.netfix.core.compat.CompatibilityManager.secureDnsEnabled(prefs),
            freePortOn = com.rupleide.netfix.core.compat.CompatibilityManager.freeProxyPortEnabled(prefs),
            tgCfPinned = com.rupleide.netfix.core.tgproxy.TgProxyController.pinnedCfDomain(app),
            youtubeInBypass = HelpProbes.preferredYoutube(app)?.let { prefs.goesThroughNetFix(it) } ?: true,
            targetInBypass = current.targetPackage?.let { HelpProbes.carriedByNetFix(app, it) } ?: false,
            browserInBypass = current.browserPackage?.let { prefs.goesThroughNetFix(it) } ?: false,
            smartTubeInBypass = HelpProbes.smartTubePackages.any { HelpProbes.isInstalled(app, it) && prefs.goesThroughNetFix(it) },
            appListMode = prefs.appListMode(),
            youtubeSites = HelpSites.youtubeLeftOut(prefs),
            tunnelDns = com.rupleide.netfix.core.compat.CompatibilityManager.tunnelDnsMode(prefs),
            tunnelDnsName = com.rupleide.netfix.core.compat.CompatibilityManager.customTunnelDnsName(prefs)
                .takeIf { com.rupleide.netfix.core.compat.CompatibilityManager.tunnelDnsMode(prefs) == com.rupleide.netfix.core.compat.TunnelDnsMode.Custom },
            privateDnsActive = privateDns != null,
            privateDnsHost = privateDns?.takeIf { it.isNotBlank() },
            otherVpnActive = HelpProbes.otherVpnActive(app),
            behaviorVersion = com.rupleide.netfix.core.compat.CompatibilityManager.behaviorVersion(prefs),
            behaviorLatest = com.rupleide.netfix.core.compat.CompatibilityManager.isLatestBehavior(prefs),
            tgCfPriority = com.rupleide.netfix.core.tgproxy.TgProxyController.isCfPriority(app),
            watchdogOn = com.rupleide.netfix.core.compat.CompatibilityManager.tgProxyWatchdogEnabled(prefs),
            tgStable = prefs.getBoolean("tg_proxy_wakelock_enabled", false),
            tgNewMethodsOff = HelpProbes.tgNewMethodsOff(prefs),
            tgCustomDc = HelpProbes.tgCustomDc(app),
            tgCfFrontOn = com.rupleide.netfix.core.compat.CompatibilityManager.tgProxyCfFrontEnabled(prefs),
            tgCfPlainOn = com.rupleide.netfix.core.compat.CompatibilityManager.tgProxyCfPlainEnabled(prefs),
            discordCheckOn = com.rupleide.netfix.core.dpibypass.StrategyTester.discordCheckEnabled(prefs),
            batteryRestricted = !VendorAutoStartHelper.isBatteryOptimizationIgnored(app),
            proxyPort = com.rupleide.netfix.core.dpibypass.ByeDpiVpnService.liveProxyPort
                ?.takeIf { com.rupleide.netfix.core.dpibypass.ServiceManager.isConnected },
            currentProbe = null
        )
        rebuildFindings()
    }

    private fun record(context: Context, fix: HelpFix, answer: HelpAnswer, note: String? = null) {
        val title = fix.titleFor(facts?.appLabel)
        attempts.add(HelpAttempt(fix, answer, note, title))
        val line = "${timeFormat.format(Date())} ${symptom?.title ?: ""}${detail?.let { " (${it.title})" }.orEmpty()}: $title: ${describeAttempt(fix, answer, note)}"
        HelpRepairStore.appendJournal(context, line)
        Log.i(TAG, "Помощник: $line")
    }

    private fun fixName(fix: HelpFix): String = "«${fix.titleFor(facts?.appLabel)}»"

    fun apply(context: Context, useSaved: Boolean = false) {
        val fix = currentFix ?: return
        val currentFacts = facts ?: HelpFacts()
        errorText = null
        notice = null
        autoCheck = null
        waitingForUser = false
        if (fix == HelpFix.RestartNetFix) {
            com.rupleide.netfix.data.settingsSectionRequestGlobal = 8
            return
        }
        if (fix.role == HelpFixRole.Advice) {
            record(context, fix, HelpAnswer.Skipped, "показан совет")
            next()
            return
        }
        stage = HelpStage.Applying
        val app = context.applicationContext
        job = scope.launch {
            val prefs = app.getPreferences()
            if (fix.kind == HelpFixKind.Auto) {
                HelpRepairStore.beginIfNeeded(app, symptom ?: HelpSymptom.Other)
                fixSnapshot = HelpSnapshot.capture(prefs)
            } else {
                if (fix in HelpPlanner.cloudflareSwitches) HelpRepairStore.beginIfNeeded(app, symptom ?: HelpSymptom.Other)
                fixSnapshot = null
            }
            scoreBeforeFix = baseline
            bypassUpBeforeFix = HelpActions.bypassUp()
            tgUpBeforeFix = com.rupleide.netfix.core.tgproxy.TgProxyController.isRunning
            val result = try {
                HelpActions.apply(app, fix, currentFacts, triedStrategies, HelpPlanner.dnsTargetFor(symptom ?: HelpSymptom.Other, currentFacts.targetPackage), useSaved)
            } catch (e: Exception) {
                Log.e(TAG, "Помощник: исправление упало", e)
                HelpApplyResult.Failed("Не получилось: ${e.message ?: e.javaClass.simpleName}")
            }
            when (result) {
                is HelpApplyResult.NeedsVpnConsent -> {
                    pendingConsent = result.intent
                    stage = HelpStage.Fix
                }
                is HelpApplyResult.Failed -> {
                    record(app, fix, HelpAnswer.Skipped, result.reason)
                    val recordsKey = com.rupleide.netfix.core.dpibypass.CloudflareUnfreeze.KEY_RECORDS
                    if (fix == HelpFix.CloudflareUnfreeze && prefs.contains(recordsKey)) fixSnapshot = fixSnapshot?.minus(recordsKey)
                    if (fix in setOf(HelpFix.StartBypass, HelpFix.StartTgProxy, HelpFix.RequestVpnPermission)) {
                        fixSnapshot?.let { HelpSnapshot.restore(prefs, it) }
                        fixSnapshot = null
                    } else if (fixSnapshot != null) {
                        revertFixNow(app)
                    } else {
                        HelpActions.undoStart(app, HelpFacts(bypassRunning = bypassUpBeforeFix, tgProxyRunning = tgUpBeforeFix))
                    }
                    notice = "${fixName(fix)} не получилось. ${result.reason}."
                    next()
                }
                HelpApplyResult.Done -> {
                    appliedNote = HelpActions.lastChoice
                    fixSnapshot?.let { snapshot ->
                        HelpActions.restartAffected(app, HelpSnapshot.changedKeys(prefs, snapshot), strategyAlreadyApplied = fix.changesStrategy)
                    }
                    if (fix.changesStrategy) HelpProbes.currentStrategy(app)?.let { triedStrategies.add(it) }
                    HelpActions.keepBypassUp(app, bypassUpBeforeFix)
                    if (fix.role == HelpFixRole.Manual) {
                        stage = HelpStage.Verify
                        waitingForUser = true
                    } else {
                        evaluate(app, fix)
                    }
                }
            }
        }
    }

    private fun manualStateDone(app: Context, fix: HelpFix): Boolean? = when (fix) {
        HelpFix.DisableOtherVpn -> !HelpProbes.otherVpnActive(app)
        HelpFix.DisablePrivateDns -> HelpProbes.privateDnsHost(app) == null
        HelpFix.YoutubeViaCloudflare, HelpFix.TelegramWithCloudflare -> com.rupleide.netfix.core.dpibypass.WarpBackup.enabled
        HelpFix.BatteryUnrestricted -> VendorAutoStartHelper.isBatteryOptimizationIgnored(app)
        else -> null
    }

    private fun manualStateHint(fix: HelpFix): String = when {
        fix == HelpFix.DisableOtherVpn -> "Другой VPN всё ещё включён."
        fix == HelpFix.DisablePrivateDns -> "«Частный DNS» всё ещё включён."
        fix == HelpFix.BatteryUnrestricted -> "Разрешение на работу в фоне ещё не выдано."
        fix in HelpPlanner.cloudflareSwitches -> "Cloudflare ещё не включён."
        else -> "Пока не вижу изменения."
    }

    private val askPersonOnly = setOf(HelpFix.VideoWithoutQuic) + HelpPlanner.cloudflareSwitches

    private fun asksPerson(fix: HelpFix, symptom: HelpSymptom): Boolean =
        fix in askPersonOnly || (fix == HelpFix.YoutubeUsualWay && symptom == HelpSymptom.YoutubeSlow)

    private suspend fun evaluate(app: Context, fix: HelpFix) {
        val currentSymptom = symptom ?: return
        if (currentSymptom == HelpSymptom.WontStart && fix != HelpFix.StartBypass) HelpActions.startNetFix(app)
        if (HelpMeasure.kindFor(currentSymptom, facts) == HelpMeasureKind.TelegramTraffic) {
            telegramBaseline = HelpMeasure.telegramSample()
            stage = HelpStage.Verify
            waitingForUser = true
            return
        }
        HelpActions.awaitBypassSettled(app)
        if (asksPerson(fix, currentSymptom)) {
            decide(app, fix, null)
            return
        }
        if (bypassUpBeforeFix && currentSymptom != HelpSymptom.WontStart && HelpActions.bypassIsDead(app)) {
            record(app, fix, HelpAnswer.Same, "NetFix не запустился после этого шага")
            if (fix.role == HelpFixRole.Change) revertFixNow(app)
            HelpActions.keepBypassUp(app, true)
            if (HelpActions.bypassIsDead(app)) {
                refreshFacts()
                notice = "NetFix не запускается. Нажмите ${HelpPlanner.fullExitPath(facts?.isTv == true)}, откройте его и начните заново."
                finishUnsolved()
            } else {
                notice = "${fixName(fix)}: с этим NetFix не запустился, вернул как было."
                next()
            }
            return
        }
        val score = try {
            HelpMeasure.measure(app, currentSymptom, facts, telegramBaseline, explain = true)
        } catch (e: Exception) {
            null
        }
        decide(app, fix, score)
    }

    private suspend fun decide(app: Context, fix: HelpFix, score: HelpScore?) {
        val currentSymptom = symptom ?: return
        scoreAfterFix = score
        if (currentSymptom == HelpSymptom.YoutubeDown && score != null) {
            lastYoutubeStepMeasure = score.full
        }
        waitingForUser = false
        val before = scoreBeforeFix
        if (score == null) {
            stage = HelpStage.Verify
            return
        }
        autoCheck = HelpAutoCheck(score.success, score.text, score.problem)
        if (score.needsPlaybackCheck) {
            stage = HelpStage.Verify
            return
        }
        val improved = before == null || score.value > before.value
        val worse = before != null && score.value < before.value
        val askPersonOnTv = facts?.isTv == true && fix.role == HelpFixRole.Change && !worse
        when {
            askPersonOnTv && !(score.success && currentSymptom in HelpPlanner.doneWithoutQuestion) -> {
                if (score.success || improved) baseline = score
                stage = HelpStage.Verify
            }
            score.success -> {
                baseline = score
                if (currentSymptom in HelpPlanner.doneWithoutQuestion) {
                    record(app, fix, HelpAnswer.Worked, "проверил сам: ${score.full}")
                    fixSnapshot = null
                    refreshFacts()
                    solved = true
                    stage = HelpStage.Done
                } else {
                    stage = HelpStage.Verify
                }
            }
            fix.role == HelpFixRole.Change && !improved -> {
                record(app, fix, HelpAnswer.Same, listOfNotNull(appliedNote, "проверил сам: ${score.full}").joinToString(", "))
                revertFixNow(app)
                notice = "${fixName(fix)} не помогло, вернул как было. ${score.full}."
                next()
            }
            else -> {
                baseline = score
                record(app, fix, HelpAnswer.Applied, listOfNotNull(appliedNote, "проверил сам: ${score.full}").joinToString(", "))
                fixSnapshot = null
                notice = if (improved && before != null) {
                    "${fixName(fix)}: стало лучше, но не до конца. ${score.full}."
                } else {
                    "${fixName(fix)}: сделал. ${score.full}."
                }
                next()
            }
        }
    }

    fun checkNow(context: Context) {
        val fix = currentFix ?: return
        if (checking || stage != HelpStage.Verify) return
        val app = context.applicationContext
        checking = true
        scope.launch {
            try {
                val currentSymptom = symptom ?: return@launch
                if (fix.role == HelpFixRole.Manual) {
                    val state = manualStateDone(app, fix)
                    if (state == false) {
                        autoCheck = HelpAutoCheck(false, manualStateHint(fix))
                        return@launch
                    }
                    if (state == null) {
                        waitingForUser = false
                        return@launch
                    }
                    if (currentSymptom == HelpSymptom.WontStart) HelpActions.startNetFix(app)
                }
                val kind = HelpMeasure.kindFor(currentSymptom, facts)
                HelpActions.awaitBypassSettled(app)
                if (asksPerson(fix, currentSymptom)) {
                    decide(app, fix, null)
                    return@launch
                }
                val score = HelpMeasure.measure(app, currentSymptom, facts, telegramBaseline, explain = true)
                if (kind == HelpMeasureKind.TelegramTraffic && score != null && !score.success) {
                    autoCheck = HelpAutoCheck(false, "${score.text}. Откройте Telegram, подождите 10 секунд и вернитесь.")
                    return@launch
                }
                decide(app, fix, score)
            } finally {
                checking = false
            }
        }
    }

    fun consentHandled(context: Context, granted: Boolean) {
        pendingConsent = null
        if (granted) {
            apply(context)
        } else {
            errorText = "Без разрешения NetFix не запустится"
        }
    }

    fun skip(context: Context) {
        val fix = currentFix ?: return
        record(context, fix, HelpAnswer.Skipped)
        next()
    }

    fun answer(context: Context, answer: HelpAnswer) {
        val fix = currentFix ?: return
        val recorded = if (fix.role == HelpFixRole.Manual && answer == HelpAnswer.Same) HelpAnswer.Manual else answer
        record(context, fix, recorded, scoreAfterFix?.full?.let { "проверка: $it" })
        if (answer == HelpAnswer.Worked) {
            fixSnapshot = null
            refreshFacts()
            solved = true
            stage = HelpStage.Done
            return
        }
        val after = scoreAfterFix
        val keep = fix.role == HelpFixRole.Precondition
        if (answer == HelpAnswer.Worse && fix in setOf(HelpFix.StartBypass, HelpFix.StartTgProxy, HelpFix.RequestVpnPermission)) {
            HelpActions.undoStart(context, facts ?: HelpFacts())
            fixSnapshot?.let { HelpSnapshot.restore(context.applicationContext.getPreferences(), it) }
            fixSnapshot = null
        }
        if (keep && after != null) baseline = after
        if (fix.role == HelpFixRole.Change && !keep) {
            val app = context.applicationContext
            busyText = "Возвращаю как было"
            stage = HelpStage.Applying
            job = scope.launch {
                revertFixNow(app)
                HelpActions.awaitBypassSettled(app)
                busyText = null
                next()
            }
        } else {
            next()
        }
    }

    private suspend fun revertFixNow(app: Context) {
        val snapshot = fixSnapshot ?: return
        fixSnapshot = null
        val prefs = app.getPreferences()
        val changed = HelpSnapshot.changedKeys(prefs, snapshot)
        HelpSnapshot.restore(prefs, snapshot)
        com.rupleide.netfix.core.dpibypass.WarpBackup.refresh(app)
        if (changed.any { it.startsWith("byedpi_cmd_args") || it == "universal_strategy" }) {
            com.rupleide.netfix.core.dpibypass.StrategyTestManager.reloadSavedState(app)
        }
        HelpActions.restartAffected(app, changed, strategyAlreadyApplied = false, allowStart = false)
        HelpActions.undoStart(app, HelpFacts(bypassRunning = bypassUpBeforeFix, tgProxyRunning = tgUpBeforeFix))
        HelpActions.keepBypassUp(app, bypassUpBeforeFix)
        Log.i(TAG, "Помощник: откат исправления, вернул ${changed.joinToString()}")
    }

    private var bypassUpBeforeFix = false
    private var tgUpBeforeFix = false

    private fun next() {
        val doneFix = currentFix
        val before = facts
        refreshFacts()
        val after = facts
        val routeChanged = after?.cloudflareOn != before?.cloudflareOn || after?.cloudflareOffer != before?.cloudflareOffer
        if ((doneFix == HelpFix.AllowYoutubeSites || doneFix in HelpPlanner.cloudflareSwitches) && routeChanged && after != null) {
            symptom?.let { queue = HelpPlanner.replanned(queue, index + 1, it, after) }
        }
        autoCheck = null
        appliedNote = null
        scoreAfterFix = null
        waitingForUser = false
        index += 1
        val current = symptom
        if (baseline?.success == true && current != null && after != null) {
            queue = queue.take(index) + HelpPlanner.whenVideoIsFine(queue.drop(index), current, after)
        }
        val privateDnsStillOn = facts?.privateDnsActive == true
        while (privateDnsStillOn && index < queue.size && HelpPlanner.changesTunnelDns(queue[index])) index += 1
        if (HelpActions.dnsCannotHelp && queue.getOrNull(index) == HelpFix.TunnelDnsNext) index += 1
        while (baseline?.success == true && (queue.getOrNull(index) == HelpFix.AdviceVpn || queue.getOrNull(index) == HelpFix.AdviceRestartDevice)) index += 1
        if (index >= queue.size) finishUnsolved() else stage = HelpStage.Fix
    }

    private fun finishUnsolved() {
        solved = false
        stage = HelpStage.Done
    }

    fun revertAll(context: Context): Boolean {
        if (isBusy) return false
        val app = context.applicationContext
        val changed = HelpRepairStore.restoreBefore(app)
        com.rupleide.netfix.core.dpibypass.WarpBackup.refresh(app)
        val youtubeNoLongerWanted = "wants_youtube_bypass" in changed && !app.getPreferences().getBoolean("wants_youtube_bypass", true)
        if (youtubeNoLongerWanted) {
            HelpActions.undoStart(app, HelpFacts(bypassRunning = false, tgProxyRunning = true))
        } else {
            scope.launch { HelpActions.restartAffected(app, changed, strategyAlreadyApplied = false, allowStart = false) }
        }
        Log.i(TAG, "Помощник: всё возвращено как было до ремонта (${changed.size} настроек)")
        fixSnapshot = null
        attempts.clear()
        earlier.clear()
        return true
    }

    fun keepChanges(context: Context) {
        HelpRepairStore.clear(context)
        earlier.clear()
    }

    fun resumeVerify(chosen: HelpSymptom) {
        if (symptom == chosen && currentFix != null && (stage == HelpStage.Verify || stage == HelpStage.Fix)) {
            stage = HelpStage.Verify
        }
    }

    fun openReport() {
        if (isBusy) return
        stage = HelpStage.Report
        reportStep = HelpReportStep.Consent
        reportFile = null
    }

    fun onOpened(context: Context) {
        if (loggingOwned) return
        val app = context.applicationContext
        val ownership = app.getSharedPreferences(LOGGING_PREFS, Context.MODE_PRIVATE)
        loggingOwned = true
        loggingWasOff = ownership.getBoolean(KEY_HELP_TURNED_LOGGING_ON, false) ||
            !com.rupleide.netfix.core.debug.AppDebugManager.isLoggingEnabled()
        if (loggingWasOff) {
            ownership.edit().putBoolean(KEY_HELP_TURNED_LOGGING_ON, true).apply()
            if (!com.rupleide.netfix.core.debug.AppDebugManager.isLoggingEnabled()) {
                com.rupleide.netfix.core.debug.AppDebugManager.setEnabled(app, true)
            }
        }
        if (symptom == null) logMark = com.rupleide.netfix.core.debug.AppDebugManager.loggedTotal
        Log.i(TAG, "Помощник открыт, журнал пишется для отчёта")
    }

    fun onClosed(context: Context) {
        if (isBusy || symptom != null) return
        val app = context.applicationContext
        if (loggingOwned && loggingWasOff) {
            com.rupleide.netfix.core.debug.AppDebugManager.setEnabled(app, false)
            app.getSharedPreferences(LOGGING_PREFS, Context.MODE_PRIVATE).edit().remove(KEY_HELP_TURNED_LOGGING_ON).apply()
        }
        loggingOwned = false
        loggingWasOff = false
    }

    private const val LOGGING_PREFS = "netfix_help_logging"
    private const val KEY_HELP_TURNED_LOGGING_ON = "help_turned_logging_on"
    private var logMark = 0L
    private var youtubeExtras: String? = null

    private fun StringBuilder.appendAnswers() {
        detail?.let { append("Что именно не работает: ${it.title}\n") }
        userProvider.trim().takeIf { it.isNotEmpty() }?.let { append("Провайдер и город со слов пользователя: $it\n") }
    }

    fun buildReport(context: Context) {
        reportStep = HelpReportStep.Building
        val app = context.applicationContext
        job = scope.launch {
            symptom?.takeIf { it != HelpSymptom.Other }?.let { chosen ->
                Log.i(TAG, "Помощник: повторная проверка для отчёта")
                val fresh = try {
                    HelpProbes.collect(app, chosen, pickedPackage, detail)
                } catch (e: Exception) {
                    Log.e(TAG, "Помощник: повторная проверка упала", e)
                    null
                }
                fresh?.let { recheck ->
                    Log.i(TAG, "Помощник: сейчас ${HelpPlanner.findings(chosen, recheck).joinToString(" | ") { it.text }}")
                    if (facts == null) {
                        facts = recheck
                        findings = HelpPlanner.findings(chosen, recheck)
                    }
                }
            }
            if (symptom in HelpPlanner.youtubeSymptoms) {
                youtubeExtras = try {
                    kotlinx.coroutines.withContext(Dispatchers.IO) {
                        val port = HelpProbes.liveProxyPort(app)
                        HelpYoutubeExtras.report(port, if (port == null) null else HelpProbes.tunnelDnsServer(app))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Помощник: проверка обложек упала", e)
                    null
                }
            }
            val file = HelpReport.write(app, helpSection(app))
            reportFile = file
            reportStep = HelpReportStep.Ready
        }
    }

    fun finishReport() {
        reset()
    }

    fun helpSection(context: Context): String = buildString {
        append("Версия: ${BuildConfig.VERSION_NAME}\n")
        append("Проблема: ${symptom?.title ?: "не выбрана"}\n")
        facts?.targetLabel?.let { append("Приложение: $it (${facts?.targetPackage})\n") }
        if (userNote.isNotBlank()) append("Словами пользователя: ${userNote.trim()}\n")
        appendAnswers()
        HelpProbes.operatorName(context)?.let { append("Оператор мобильной сети: $it\n") }
        HelpOutcome.stateText(symptom, facts)?.let { append("Сейчас: $it\n") }
        appendYoutubeMeasure()
        if (findings.isNotEmpty()) {
            append("Проверки:\n")
            findings.forEach { append("  [${it.level.name}] ${it.text}\n") }
        }
        val journal = HelpRepairStore.journal(context)
        if (journal.isNotEmpty()) {
            append("Что пробовали:\n")
            journal.forEach { append("  $it\n") }
        } else if (attempts.isNotEmpty()) {
            append("Что пробовали:\n")
            attempts.forEach { append("  ${it.title}: ${it.reportLine}\n") }
        } else {
            append("Исправления не пробовали\n")
        }
        append("Снимок «до ремонта»: ${HelpRepairStore.takenAt(context)?.let { timeFormat.format(Date(it)) } ?: "нет"}\n")
    }

    fun shareText(): String =
        "NetFix Mobile ${BuildConfig.VERSION_NAME}, подробный отчёт помощника: ${symptom?.title ?: "другая проблема"}"

    private fun StringBuilder.appendYoutubeMeasure() {
        if (symptom == HelpSymptom.YoutubeDown) {
            append(youtubeReportMeasures(initialYoutubeMeasure, lastYoutubeStepMeasure))
        }
        youtubeExtras?.let { append(it) }
    }

    fun chatText(): String {
        val text = buildString {
            append("NetFix Mobile ${BuildConfig.VERSION_NAME}, помощник\n")
            append("Проблема: ${symptom?.title ?: "другая"}")
            facts?.targetLabel?.let { append(" ($it)") }
            append('\n')
            appendAnswers()
            append("${if (facts?.isTv == true) "Приставка" else "Телефон"}: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}\n")
            val problems = findings.filter { it.level != HelpLevel.Ok }
            if (problems.isNotEmpty()) {
                append("Нашёл:\n")
                problems.forEach { append("• ${it.text}\n") }
            }
            val tried = attempts.filter { it.answer != HelpAnswer.Skipped || it.note != null }
            if (tried.isNotEmpty()) {
                append("Пробовали:\n")
                tried.forEach { append("• ${it.title}: ${it.reportLine}\n") }
            }
        }
        return com.rupleide.netfix.core.debug.DiagnosticMasker.mask(text).take(MAX_CHAT_TEXT)
    }

    private val errorMarkers = listOf("Exception", "Error", "ERROR", "Ошибка", "Не удалось", "failed", "Failed", "code -", com.rupleide.netfix.core.debug.AppDebugManager.CORE_PROBLEM_MARK)

    fun supportText(context: Context): String {
        val app = context.applicationContext
        val f = facts
        val text = buildString {
            userNote.trim().takeIf { it.isNotEmpty() }?.let { append(it).append("\n\n") }
            append("NetFix Mobile ${BuildConfig.VERSION_NAME}, помощник\n")
            append("Проблема: ${symptom?.title ?: "другая"}")
            f?.targetLabel?.let { append(" ($it)") }
            append('\n')
            appendAnswers()
            HelpProbes.operatorName(app)?.let { append("Оператор мобильной сети: $it\n") }
            append("${if (facts?.isTv == true) "Приставка" else "Телефон"}: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}\n")
            if (f != null) {
                val network = when {
                    f.onEthernet -> "кабель"
                    f.networkKind == com.rupleide.netfix.core.dpibypass.NetworkKind.Mobile -> "мобильная"
                    else -> "Wi-Fi"
                }
                append("Сеть: $network, работа сети как в ${f.behaviorVersion}, DNS ${HelpPlanner.dnsLabel(f.tunnelDns)}")
                f.privateDnsHost?.let { append(", частный DNS $it") }
                append('\n')
            }
            append("Способ: «${com.rupleide.netfix.core.dpibypass.StrategyTestManager.getActiveStrategyName(app)}»\n")
            append("NetFix: ${if (com.rupleide.netfix.core.dpibypass.ServiceManager.isConnected) "включён" else "выключен"}, прокси Telegram: ${if (com.rupleide.netfix.core.tgproxy.TgProxyController.isRunning) "включён" else "выключен"}\n")
            appendYoutubeMeasure()
            val problems = findings.filter { it.level != HelpLevel.Ok }
            if (problems.isNotEmpty()) {
                append("\nНашёл:\n")
                problems.forEach { append("• ${it.text}\n") }
            }
            val tried = attempts.filter { it.answer != HelpAnswer.Skipped || it.note != null }
            if (tried.isNotEmpty()) {
                append("\nПробовали:\n")
                tried.forEach { append("• ${it.title}: ${it.reportLine}\n") }
            }
        }
        val masked = com.rupleide.netfix.core.debug.DiagnosticMasker.mask(text)
        val journalBudget = MAX_SUPPORT_TEXT - masked.length - JOURNAL_HEADER.length
        val journal = journalLines(journalBudget)
        val full = if (journal.isEmpty()) masked else masked + JOURNAL_HEADER + journal.joinToString("\n")
        return full.take(MAX_SUPPORT_TEXT)
    }

    private fun journalLines(budget: Int): List<String> {
        if (budget <= 0) return emptyList()
        val lines = com.rupleide.netfix.core.debug.AppDebugManager.logsSince(logMark)
            .map { com.rupleide.netfix.core.debug.DiagnosticMasker.mask(it.take(MAX_LOG_LINE_LENGTH)) }
        val important = lines.indices.filter { i -> lines[i].contains("$TAG:") || errorMarkers.any { lines[i].contains(it) } }
        val chosen = sortedSetOf<Int>()
        var left = budget
        for (i in important.asReversed()) {
            val cost = lines[i].length + 1
            if (cost > left) break
            chosen.add(i)
            left -= cost
        }
        for (i in lines.indices.reversed()) {
            if (i in chosen) continue
            val cost = lines[i].length + 1
            if (cost > left) break
            chosen.add(i)
            left -= cost
        }
        return chosen.map { lines[it] }
    }

    private const val JOURNAL_HEADER = "\nЖурнал:\n"
    private const val MAX_LOG_LINE_LENGTH = 220
    private const val MAX_SUPPORT_TEXT = 4000

    fun caption(): String {
        val own = userNote.trim()
        val auto = chatText()
        val combined = if (own.isNotEmpty()) "$own\n\n$auto" else auto
        return if (combined.length <= MAX_CAPTION) combined else combined.take(MAX_CAPTION - 1) + "…"
    }
}
