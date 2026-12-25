package com.rupleide.netfix.core.help

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.dnscheck.DnsCheckResult
import com.rupleide.netfix.core.dnscheck.TunnelDnsCatalog
import com.rupleide.netfix.core.dnscheck.TunnelDnsCheck
import com.rupleide.netfix.core.dnscheck.TunnelDnsPreset
import com.rupleide.netfix.core.dpibypass.AppListMode
import com.rupleide.netfix.core.dpibypass.BreakThrough
import com.rupleide.netfix.core.dpibypass.CloudflareUnfreeze
import com.rupleide.netfix.core.dpibypass.DeepTune
import com.rupleide.netfix.core.dpibypass.ServiceManager
import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import com.rupleide.netfix.core.dpibypass.aiBypassApps
import com.rupleide.netfix.core.dpibypass.appListMode
import com.rupleide.netfix.core.dpibypass.excludedApps
import com.rupleide.netfix.core.dpibypass.setExcludedApps
import com.rupleide.netfix.core.dpibypass.getPreferences
import com.rupleide.netfix.core.dpibypass.rememberAiAppChoice
import com.rupleide.netfix.core.dpibypass.selectedAppsWithDefaults
import com.rupleide.netfix.core.tgproxy.TgProxyController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AiAction { OpenModes, OpenPrivateDns, OpenHelper }

data class PhoneDns(val name: String, val host: String)

data class AiOutcome(
    val good: Boolean,
    val title: String,
    val text: String,
    val action: AiAction? = null,
    val opened: Set<String> = emptySet(),
    val phoneDns: PhoneDns? = null,
    val verdicts: List<AiVerdict> = emptyList()
)

object AiPlan {
    fun phoneCandidates(presets: List<TunnelDnsPreset>, currentKey: String): List<PhoneDns> =
        presets
            .filter { it.ai && !CompatibilityManager.isIpLiteral(it.address) }
            .sortedByDescending { it.name == currentKey }
            .map { PhoneDns(it.name, it.address) }

    fun withPhoneDns(outcome: AiOutcome, dns: PhoneDns): AiOutcome = outcome.copy(
        text = outcome.text + "\nDNS «${dns.name}» можно включить на весь телефон и пользоваться без NetFix.",
        phoneDns = dns
    )

    fun phoneOutcome(expected: PhoneDns, actualHost: String?, opened: Set<String>): AiOutcome = when {
        actualHost.isNullOrBlank() ->
            AiOutcome(false, "DNS пока не включён", "На телефоне ничего не изменилось, в NetFix всё работает как раньше.", phoneDns = expected)
        !actualHost.equals(expected.host, ignoreCase = true) ->
            AiOutcome(false, "Включён другой DNS", "Сейчас на телефоне стоит $actualHost, а нужен ${expected.host}.", phoneDns = expected)
        opened.isEmpty() ->
            AiOutcome(false, "DNS не отвечает", "Выберите в настройках телефона «Отключено», иначе может пропасть интернет.", AiAction.OpenPrivateDns)
        else ->
            AiOutcome(true, "DNS включён на весь телефон", "Через него открывается ${opened.joinToString(" и ")}. Выключить можно там же, в «Частном DNS».")
    }

    const val REOPEN = "Закройте приложения полностью и откройте снова."
    val services = listOf("ChatGPT", "Gemini")

    fun opened(result: DnsCheckResult?): Set<String> {
        if (result == null) return emptySet()
        return TunnelDnsCheck.targets
            .filter { it.label in services && result.verdictFor(it) == HostVerdict.Ok }
            .map { it.label }
            .toSet()
    }

    fun pickBetter(current: Set<String>, checked: Map<String, DnsCheckResult>): String? =
        checked.entries
            .filter { opened(it.value).size > current.size && opened(it.value).containsAll(current) }
            .maxWithOrNull(
                compareBy<Map.Entry<String, DnsCheckResult>> { opened(it.value).size }
                    .thenBy { it.value.okTargets }
                    .thenByDescending { it.value.answerMs.takeIf { ms -> ms >= 0 } ?: Long.MAX_VALUE }
            )?.key

    fun likelyFirst(keys: List<String>, saved: (String) -> DnsCheckResult?): List<String> =
        keys.sortedByDescending { opened(saved(it)).size }

    fun verdicts(result: DnsCheckResult?): List<AiVerdict> =
        if (result == null) emptyList() else TunnelDnsCheck.targets.mapNotNull { result.aiVerdict(it) }

    fun withVerdicts(outcome: AiOutcome, verdicts: List<AiVerdict>): AiOutcome =
        outcome.copy(verdicts = verdicts)

    fun withPrivateDns(outcome: AiOutcome, host: String?): AiOutcome {
        if (host == null) return outcome
        val name = if (host.isBlank()) "частный DNS" else "частный DNS $host"
        return outcome.copy(
            text = outcome.text + "\nНа телефоне включён $name, из-за него приложения могут не открыться. Выберите «Отключено».",
            action = AiAction.OpenPrivateDns,
            phoneDns = null
        )
    }

    fun outcome(opened: Set<String>, changes: List<String>): AiOutcome {
        return when {
            opened.containsAll(services) ->
                AiOutcome(true, "Сайты открываются", (changes + REOPEN).joinToString(" "), opened = opened)
            opened.isNotEmpty() -> {
                val closed = services.first { it !in opened }
                AiOutcome(true, "Открывается ${opened.first()}", (changes + REOPEN + "Для $closed рабочий DNS пока не нашёлся.").joinToString(" "), AiAction.OpenHelper, opened)
            }
            else ->
                AiOutcome(false, "Пока не получилось", "Ни один DNS не подошёл. Вернул настройки как были, попробуйте позже.", AiAction.OpenHelper)
        }
    }
}

object AiUnlock {
    private const val TAG = "AiUnlock"
    private const val PHONE_DNS_SETTLE_MS = 2_500L

    private class Blocked(val outcome: AiOutcome) : Exception(outcome.text)
    private class ConsentNeeded(val intent: Intent) : Exception()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null

    var isRunning by mutableStateOf(false)
        private set
    var stopping by mutableStateOf(false)
        private set
    var consent by mutableStateOf<Intent?>(null)
        private set
    var outcome by mutableStateOf<AiOutcome?>(null)
        private set
    private var ownText by mutableStateOf("")

    val visible: Boolean get() = isRunning || outcome != null
    val progress: String get() = HelpActions.progressText ?: ownText

    fun close() {
        if (!isRunning) outcome = null
    }

    fun stop() {
        if (!isRunning || stopping) return
        stopping = true
        job?.cancel()
    }

    fun consentAsked() {
        consent = null
    }

    fun consentDenied() {
        outcome = AiOutcome(false, "Нужно разрешение", "Без разрешения на VPN NetFix не включится. Нажмите ещё раз и разрешите подключение.")
    }

    fun start(context: Context) {
        if (isRunning) return
        val app = context.applicationContext
        outcome = null
        if (StrategyTestManager.isTesting || StrategyTestManager.isVerifying || DeepTune.isRunning || BreakThrough.isRunning || HelpSession.isBusy) {
            outcome = AiOutcome(false, "Идёт другая проверка", "Дождитесь, пока она закончится, и нажмите ещё раз.")
            return
        }
        isRunning = true
        stopping = false
        ownText = "Смотрю, что мешает"
        job = scope.launch {
            val prefs = app.getPreferences()
            val before = HelpSnapshot.capture(prefs, HelpSnapshot.NETWORK_KEYS + "ai_apps_user_removed")
            val facts = HelpFacts(bypassRunning = HelpActions.bypassUp(), tgProxyRunning = TgProxyController.isRunning)
            var keep = false
            var result: AiOutcome? = null
            try {
                val worked = work(app)
                result = worked
                keep = worked.good
                val privateDns = withContext(Dispatchers.IO) { HelpProbes.privateDnsHost(app) }
                if (privateDns != null) {
                    result = AiPlan.withPrivateDns(worked, privateDns)
                } else if (keep) {
                    findPhoneDns(app, worked.opened)?.let { result = AiPlan.withPhoneDns(worked, it) }
                }
            } catch (e: CancellationException) {
                AppDebugManager.i(TAG, "Остановлено")
            } catch (e: ConsentNeeded) {
                consent = e.intent
            } catch (e: Blocked) {
                result = e.outcome
            } catch (e: Exception) {
                AppDebugManager.i(TAG, "Сбой: ${e.javaClass.simpleName} ${e.message}")
                result = AiOutcome(false, "Не получилось", "Проверка прервалась. Попробуйте ещё раз.", AiAction.OpenHelper)
            } finally {
                withContext(NonCancellable) {
                    if (!keep) {
                        ownText = "Возвращаю как было"
                        val changed = HelpSnapshot.changedKeys(prefs, before)
                        if (changed.isNotEmpty()) {
                            HelpSnapshot.restore(prefs, before)
                            if (facts.bypassRunning) HelpActions.restartAffected(app, changed, strategyAlreadyApplied = false, allowStart = false)
                        }
                        HelpActions.undoStart(app, facts)
                    }
                    result?.let { AppDebugManager.i(TAG, "Итог: ${it.title}. ${it.text}" + it.verdicts.joinToString("") { verdict -> "\n${verdict.line}" }) }
                    outcome = result
                    isRunning = false
                    stopping = false
                }
            }
        }
    }

    private var phoneDnsWanted: PhoneDns? = null
    private var phoneSettingsVisited = false
    var checkingPhone by mutableStateOf(false)
        private set

    fun choosePhoneDns(dns: PhoneDns) {
        phoneDnsWanted = dns
        phoneSettingsVisited = false
        outcome = null
    }

    fun phoneSettingsOpened() {
        phoneSettingsVisited = phoneDnsWanted != null
    }

    fun forgetPhoneDns() {
        phoneDnsWanted = null
        phoneSettingsVisited = false
    }

    fun returnedFromPhoneSettings(context: Context) {
        val wanted = phoneDnsWanted ?: return
        if (!phoneSettingsVisited || isRunning) return
        forgetPhoneDns()
        val app = context.applicationContext
        isRunning = true
        stopping = false
        ownText = "Проверяю DNS «${wanted.name}» на телефоне"
        checkingPhone = true
        job = scope.launch {
            var result: AiOutcome? = null
            try {
                delay(PHONE_DNS_SETTLE_MS)
                val actual = HelpProbes.privateDnsHost(app)
                val opened = if (wanted.host.equals(actual, ignoreCase = true)) AiPlan.opened(TunnelDnsCheck.checkForPhone(app, wanted.host, AiPlan.services)) else emptySet()
                result = AiPlan.phoneOutcome(wanted, actual, opened)
                AppDebugManager.i(TAG, "DNS на весь телефон: ${result.title}")
            } finally {
                outcome = result
                isRunning = false
                stopping = false
                checkingPhone = false
            }
        }
    }

    private suspend fun findPhoneDns(app: Context, opened: Set<String>): PhoneDns? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || opened.isEmpty()) return null
        ownText = "Проверяю DNS для всего телефона"
        val candidates = AiPlan.phoneCandidates(TunnelDnsCatalog.presets, HelpActions.currentDns(app))
        val works = coroutineScope {
            candidates.map { dns ->
                async { AiPlan.opened(TunnelDnsCheck.checkForPhone(app, dns.host, AiPlan.services)) }
            }.awaitAll()
        }
        candidates.zip(works).forEach { (dns, open) ->
            AppDebugManager.i(TAG, "Для телефона ${dns.name}: ${if (open.isEmpty()) "ничего" else open.joinToString()}")
        }
        return candidates.zip(works).firstOrNull { (_, open) -> open.containsAll(opened) }?.first
    }

    private suspend fun work(app: Context): AiOutcome {
        val prefs = app.getPreferences()
        checkObstacles(app)
        val changes = mutableListOf<String>()

        if (!HelpActions.bypassUp()) {
            ownText = "Включаю NetFix"
            when (val started = HelpActions.startNetFix(app)) {
                is HelpApplyResult.NeedsVpnConsent -> throw ConsentNeeded(started.intent)
                is HelpApplyResult.Failed -> throw Blocked(AiOutcome(false, "NetFix не включился", started.reason, AiAction.OpenHelper))
                HelpApplyResult.Done -> changes += "Включил NetFix."
            }
            HelpActions.awaitBypassSettled(app)
        }

        val basics = HelpSnapshot.capture(prefs)
        val installed = aiBypassApps.filter { HelpProbes.isInstalled(app, it) }
        if (prefs.appListMode() == AppListMode.SelectedAppsOnly) {
            val selected = prefs.selectedAppsWithDefaults()
            val missing = installed
                .filterNot { HelpProbes.carriedByNetFix(app, it, selected) }
                .flatMap { HelpProbes.packagesThatCarry(app, it) }
                .toSet() - selected
            if (missing.isNotEmpty()) {
                prefs.edit().putStringSet("selected_apps", selected + missing).remove("selected_apps_installed_count").apply()
                missing.forEach { prefs.rememberAiAppChoice(it, true) }
                changes += "Добавил приложения в NetFix."
            }
        }
        if (prefs.appListMode() == AppListMode.AllExceptSelected) {
            val excluded = prefs.excludedApps()
            val returned = installed.flatMap { HelpProbes.packagesThatCarry(app, it) }.toSet().intersect(excluded)
            if (returned.isNotEmpty()) {
                prefs.setExcludedApps(excluded - returned)
                changes += "Добавил приложения в NetFix."
            }
        }
        if (!CompatibilityManager.secureDnsEnabled(prefs)) {
            CompatibilityManager.setFeature(prefs, CompatFeature.SecureDns, true)
            changes += "Включил защищённый DNS."
        }
        applyChanges(app, basics)

        ownText = "Проверяю ChatGPT и Gemini"
        val currentKey = HelpActions.currentDns(app)
        val current = HelpActions.checkDns(app, currentKey)
        if (current == null || current.verdicts.isEmpty()) {
            throw Blocked(AiOutcome(false, "Проверить не вышло", current?.failure ?: "NetFix не отвечает, попробуйте ещё раз.", AiAction.OpenHelper))
        }
        var opened = AiPlan.opened(current)
        var shown: DnsCheckResult = current
        log(currentKey, opened)

        if (opened.size < AiPlan.services.size) {
            val checked = linkedMapOf<String, DnsCheckResult>()
            val network = TunnelDnsCheck.networkKey(app)
            val others = AiPlan.likelyFirst(HelpActions.dnsKeys(app).filter { it != currentKey }) { TunnelDnsCheck.resultFor(network, it) }
            for ((index, key) in others.withIndex()) {
                ownText = "Ищу рабочий DNS: ${index + 1} из ${others.size}"
                val result = HelpActions.checkDns(app, key) ?: continue
                checked[key] = result
                log(key, AiPlan.opened(result))
                if (AiPlan.opened(result).size == AiPlan.services.size) break
            }
            val better = AiPlan.pickBetter(opened, checked)
            if (better != null) {
                ownText = "Включаю DNS $better"
                val beforeDns = HelpSnapshot.capture(prefs)
                if (HelpActions.applyDns(prefs, better)) {
                    applyChanges(app, beforeDns)
                    ownText = "Проверяю ещё раз"
                    val rechecked = HelpActions.checkDns(app, better)
                    val confirmed = AiPlan.opened(rechecked)
                    if (rechecked != null && confirmed.size > opened.size) {
                        opened = confirmed
                        shown = rechecked
                        changes += "Поставил DNS «$better»."
                    } else {
                        restore(app, beforeDns)
                    }
                }
            }
        }

        if ("ChatGPT" !in opened && CloudflareUnfreeze.isEnabled(app) && !CloudflareUnfreeze.recentlyNotNeeded(app)) {
            val beforeUnfreeze = HelpSnapshot.capture(prefs)
            val freed = HelpActions.apply(app, HelpFix.CloudflareUnfreeze, HelpFacts()) == HelpApplyResult.Done
            val rechecked = if (freed) HelpActions.checkDns(app, HelpActions.currentDns(app)) else null
            val confirmed = AiPlan.opened(rechecked)
            if (rechecked != null && confirmed.size > opened.size) {
                opened = confirmed
                shown = rechecked
                changes += "Нашёл рабочий адрес Cloudflare."
            } else {
                restore(app, beforeUnfreeze)
            }
        }

        val outcome = AiPlan.withVerdicts(AiPlan.outcome(opened, changes), AiPlan.verdicts(shown))
        return if (outcome.good && installed.isEmpty()) {
            outcome.copy(text = outcome.text.replace(AiPlan.REOPEN, "Чтобы открыть их в браузере, добавьте браузер в «Обход приложений»."))
        } else {
            outcome
        }
    }

    private suspend fun checkObstacles(app: Context) {
        val blocked = withContext(Dispatchers.IO) {
            when {
                !app.getPreferences().getBoolean("wants_youtube_bypass", true) ->
                    AiOutcome(false, "Обход выключен", "Сейчас включён режим «Только Telegram». Выберите «Telegram и YouTube» и нажмите ещё раз.", AiAction.OpenModes)
                HelpProbes.otherVpnActive(app) ->
                    AiOutcome(false, "Мешает другой VPN", "Выключите его и нажмите ещё раз. Вместе с ним NetFix не работает.")
                HelpProbes.privateDnsHost(app) != null ->
                    AiOutcome(false, "Включён частный DNS", "${HelpProbes.privateDnsHost(app).orEmpty().ifBlank { "Он" }} не даёт NetFix подобрать другой. Выберите «Отключено» и нажмите ещё раз.", AiAction.OpenPrivateDns)
                ServiceManager.rootMode(app) ->
                    AiOutcome(false, "Включён обход через root", "С ним DNS внутри NetFix не работает. Выключите его: «Настройки», «Совместимость», «Тонкая настройка».")
                else -> null
            }
        }
        if (blocked != null) throw Blocked(blocked)
    }

    private suspend fun applyChanges(app: Context, before: Map<String, Any?>) {
        val changed = HelpSnapshot.changedKeys(app.getPreferences(), before)
        if (changed.isEmpty()) return
        HelpActions.restartAffected(app, changed, strategyAlreadyApplied = false)
        HelpActions.awaitBypassSettled(app)
    }

    private suspend fun restore(app: Context, before: Map<String, Any?>) {
        val changed = HelpSnapshot.changedKeys(app.getPreferences(), before)
        if (changed.isEmpty()) return
        HelpSnapshot.restore(app.getPreferences(), before)
        HelpActions.restartAffected(app, changed, strategyAlreadyApplied = false)
        HelpActions.awaitBypassSettled(app)
    }

    private fun log(dns: String, opened: Set<String>) =
        AppDebugManager.i(TAG, "DNS $dns: ${if (opened.isEmpty()) "ничего" else opened.joinToString()}")
}
