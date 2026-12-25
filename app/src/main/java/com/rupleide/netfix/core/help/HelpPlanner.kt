package com.rupleide.netfix.core.help

import com.rupleide.netfix.core.compat.TunnelDnsMode
import com.rupleide.netfix.core.dnscheck.DnsCheckResult
import com.rupleide.netfix.core.dnscheck.TunnelDnsCheck
import com.rupleide.netfix.core.dpibypass.AppListMode
import com.rupleide.netfix.core.dpibypass.NetworkKind

object HelpPlanner {

    fun fixes(symptom: HelpSymptom, facts: HelpFacts): List<HelpFix> {
        val plan = LinkedHashSet<HelpFix>()
        fun add(fix: HelpFix, condition: Boolean = true) {
            if (condition) plan.add(fix)
        }
        val selectedOnly = facts.appListMode == AppListMode.SelectedAppsOnly
        val listEditable = facts.appListMode != AppListMode.AllTraffic
        val usesBypass = symptom !in setOf(HelpSymptom.TelegramNoConnect, HelpSymptom.TelegramDrops, HelpSymptom.TelegramSlowMedia, HelpSymptom.Other, HelpSymptom.BrokeApp) &&
            facts.detail != HelpDetail.TelegramCalls
        val usesTg = symptom in setOf(HelpSymptom.TelegramNoConnect, HelpSymptom.TelegramDrops, HelpSymptom.TelegramSlowMedia)
        val privateDnsBroken = facts.privateDnsActive && !facts.systemDnsWorks

        if (symptom != HelpSymptom.Other && !facts.internetDirect) {
            add(HelpFix.DisablePrivateDns, privateDnsBroken)
            add(HelpFix.AdviceNoInternet, !privateDnsBroken)
            return plan.toList()
        }
        add(HelpFix.DisableOtherVpn, facts.otherVpnActive && symptom != HelpSymptom.Other && symptom != HelpSymptom.BrokeApp)
        add(HelpFix.DisablePrivateDns, privateDnsBroken && symptom != HelpSymptom.Other)
        add(HelpFix.ReconnectNetwork, facts.networkDnsSpoofed && symptom in spoofSensitive)
        add(HelpFix.RequestVpnPermission, facts.vpnPermissionMissing && usesBypass)
        add(HelpFix.StartBypass, usesBypass && (!facts.bypassRunning || !facts.bypassWanted) && !facts.vpnPermissionMissing && symptom != HelpSymptom.ScanZero)
        add(HelpFix.StartTgProxy, usesTg && !facts.tgProxyRunning)

        when (symptom) {
            HelpSymptom.YoutubeDown -> {
                add(HelpFix.AddAppToBypass, !facts.youtubeInBypass && listEditable)
                add(HelpFix.AllowYoutubeSites, facts.youtubeSites != null)
                add(HelpFix.RestartNetFix, facts.currentProbeAllFailed && facts.bypassRunning && !facts.cloudflareOn)
                youtubeRoute(facts).forEach { add(it) }
                add(HelpFix.VideoWithoutQuic, facts.videoNoQuicOffer && !facts.cloudflareOn)
                if (!facts.privateDnsActive) dnsChain(facts).forEach { add(it) }
                add(HelpFix.NetworkAssistant, facts.networkAssistantRisk)
                add(HelpFix.RestartYoutube, !facts.isTv)
                add(HelpFix.FrozenAfterNetworkLoss, facts.freezesWithoutNetwork)
                add(HelpFix.SmartTubeConscrypt, facts.isTv && facts.smartTubeInstalled)
                add(HelpFix.SmartTubeProxy, facts.isTv && facts.smartTubeInstalled && facts.proxyPort != null)
                add(HelpFix.InstallNoDpiTube, !facts.noDpiTubeInstalled)
                add(HelpFix.AdviceRestartDevice, facts.currentProbeAllFailed)
                add(HelpFix.AdviceVpn)
            }
            HelpSymptom.YoutubeSlow -> {
                add(HelpFix.AllowYoutubeSites, facts.youtubeSites != null)
                add(HelpFix.ReconnectCloudflare, facts.cloudflareSilent)
                add(HelpFix.YoutubeUsualWay, facts.cloudflareOn)
                add(HelpFix.RestartYoutube, facts.cloudflareOn && !facts.isTv)
                add(HelpFix.DiscordNotNeeded, facts.discordCheckOn && !facts.cloudflareOn)
                if (!facts.systemDnsWorks && !facts.privateDnsActive) dnsChain(facts).forEach { add(it) }
                add(HelpFix.UseFasterVideoStrategy, !facts.cloudflareOn)
                add(HelpFix.YoutubeViaCloudflare, facts.cloudflareOffer)
                add(HelpFix.VideoWithoutQuic, facts.videoNoQuicOffer && !facts.cloudflareOn)
                add(HelpFix.NetworkAssistant, facts.networkAssistantRisk)
                add(HelpFix.InstallNoDpiTube, !facts.noDpiTubeInstalled)
                add(HelpFix.AdviceVpn)
            }
            HelpSymptom.YoutubeFromDesktop -> {
                add(HelpFix.AddAppToBypass, !facts.youtubeInBypass && listEditable)
                add(HelpFix.AllowYoutubeSites, facts.youtubeSites != null)
                add(HelpFix.RestartYoutube)
                add(HelpFix.NetworkAssistant, facts.networkAssistantRisk)
            }
            HelpSymptom.YoutubeBrowser -> {
                add(HelpFix.AddBrowserToBypass, facts.browserPackage != null && !facts.browserInBypass && listEditable)
                add(HelpFix.AllowYoutubeSites, facts.youtubeSites != null)
                add(HelpFix.AllAppsMode, facts.browserPackage == null && selectedOnly)
                add(HelpFix.ReconnectCloudflare, facts.cloudflareSilent)
                add(HelpFix.YoutubeUsualWay, facts.cloudflareOn)
                add(HelpFix.YoutubeViaCloudflare, facts.cloudflareOffer)
                add(HelpFix.UseNextStrategy, !facts.cloudflareOn)
                if (!facts.privateDnsActive) dnsChain(facts).forEach { add(it) }
                add(HelpFix.AdviceVpn)
            }
            HelpSymptom.TelegramNoConnect -> {
                add(HelpFix.TgReconnect)
                add(HelpFix.TgNewMethods, facts.tgNewMethodsOff)
                add(HelpFix.TgDcAuto, facts.tgCustomDc)
                add(HelpFix.FreePortOn, !facts.freePortOn)
                add(HelpFix.CheckCfServers, facts.tgCfEnabled)
                add(HelpFix.TgCfPriorityOff, facts.tgCfPriority)
                add(HelpFix.TgWatchdogOn, !facts.watchdogOn)
                add(HelpFix.TgBatterySaverOff, facts.tgBatterySaverOn)
            }
            HelpSymptom.TelegramDrops -> {
                add(HelpFix.TgReconnect, facts.tgStaleKey)
                add(HelpFix.TgNewMethods, facts.tgNewMethodsOff)
                add(HelpFix.TgDcAuto, facts.tgCustomDc)
                add(HelpFix.CheckCfServers, facts.tgCfEnabled && facts.tgCfPinned != null)
                add(HelpFix.TgWatchdogOn, !facts.watchdogOn)
                add(HelpFix.TgCfPriorityOff, facts.tgCfPriority)
                add(HelpFix.TgStableOn, !facts.tgStable)
                add(HelpFix.BatteryUnrestricted, facts.batteryRestricted)
                add(HelpFix.VendorAutostart)
                add(HelpFix.NetworkAssistant, facts.networkAssistantRisk)
                add(HelpFix.CheckCfServers, facts.tgCfEnabled)
                add(HelpFix.TgBatterySaverOff, facts.tgBatterySaverOn)
            }
            HelpSymptom.TelegramSlowMedia -> {
                add(HelpFix.TgCfFrontOff, facts.tgCfFrontOn)
                add(HelpFix.TgCfPlainOff, facts.tgCfPlainOn)
                add(HelpFix.CheckCfServers, facts.tgCfEnabled)
                add(HelpFix.TgCfPriorityOff, facts.tgCfPriority)
                val netFixOn = facts.bypassRunning && facts.bypassWanted
                add(HelpFix.ReconnectCloudflare, netFixOn && facts.cloudflareSilent)
                add(HelpFix.TelegramWithCloudflare, netFixOn && facts.cloudflareOffer)
            }
            HelpSymptom.TelegramApps -> if (facts.detail == HelpDetail.TelegramCalls) {
                add(HelpFix.AdviceTelegramCalls)
            } else {
                add(HelpFix.AddAppToBypass, facts.targetPackage != null && !facts.targetInBypass && listEditable)
                dnsChain(facts).forEach { add(it) }
                add(HelpFix.AdviceVpn)
            }
            HelpSymptom.Discord -> {
                add(HelpFix.AddAppToBypass, facts.targetPackage != null && !facts.targetInBypass && listEditable)
                add(HelpFix.UseDiscordStrategy)
                add(HelpFix.UseAnotherDiscordStrategy)
                add(HelpFix.CloudflareUnfreeze, !facts.cloudflareFreezeRuledOut)
                dnsChain(facts).forEach { add(it) }
                add(HelpFix.AdviceDiscordCalls, facts.detail == HelpDetail.DiscordCalls || facts.detail == HelpDetail.DiscordStream)
                add(HelpFix.AdviceVpn)
            }
            HelpSymptom.OtherApp -> {
                add(HelpFix.AddAppToBypass, facts.targetPackage != null && !facts.targetInBypass && listEditable)
                add(HelpFix.EnableSecureDns, !facts.secureDnsOn && facts.targetPackage in smartDnsApps)
                add(HelpFix.CloudflareUnfreeze, facts.targetPackage in cloudflareApps && !facts.cloudflareFreezeRuledOut)
                dnsChain(facts).forEach { add(it) }
                add(HelpFix.AdviceVpn)
            }
            HelpSymptom.BrokeApp -> if (facts.targetRegionBlocked) {
                add(HelpFix.AddAppToBypass, facts.targetPackage != null && !facts.targetInBypass && listEditable)
                dnsChain(facts).forEach { add(it) }
            } else {
                val notAffected = listEditable && !facts.targetInBypass
                add(HelpFix.AdviceVpnDetected, notAffected)
                add(HelpFix.RemoveAppFromBypass, facts.targetInBypass && listEditable)
                add(HelpFix.SelectedAppsMode, facts.appListMode == AppListMode.AllTraffic)
                if (!notAffected && !facts.privateDnsActive) add(HelpFix.TunnelDnsBest)
            }
            HelpSymptom.WontStart -> {
                add(HelpFix.FreePortOn, !facts.freePortOn || (facts.dpiPortBusy && !facts.dpiPortHeldByNetFix))
                add(HelpFix.StartBypass, !facts.bypassRunning && !facts.vpnPermissionMissing)
                add(HelpFix.ResetSettings)
                add(HelpFix.AdviceRestartDevice)
            }
            HelpSymptom.WorseAfterUpdate -> {
                add(HelpFix.NetworkPrevious, facts.previousVersion != null)
            }
            HelpSymptom.Tv -> {
                add(HelpFix.AddAppToBypass, facts.smartTubeInstalled && !facts.smartTubeInBypass && listEditable)
                add(HelpFix.AllowYoutubeSites, facts.youtubeSites != null)
                add(HelpFix.RestartNetFix, facts.currentProbeAllFailed && facts.bypassRunning && !facts.cloudflareOn)
                add(HelpFix.DnsSystem, facts.tunnelDns != TunnelDnsMode.System && facts.onEthernet && !facts.privateDnsActive)
                youtubeRoute(facts).forEach { add(it) }
                add(HelpFix.VideoWithoutQuic, facts.videoNoQuicOffer && !facts.cloudflareOn)
                if (!facts.privateDnsActive) dnsChain(facts).forEach { add(it) }
                add(HelpFix.SmartTubeConscrypt, facts.smartTubeInstalled)
                add(HelpFix.SmartTubeProxy, facts.smartTubeInstalled && facts.proxyPort != null)
                add(HelpFix.InstallNoDpiTube, !facts.noDpiTubeInstalled)
                add(HelpFix.AdviceRestartDevice, facts.currentProbeAllFailed)
                add(HelpFix.AdviceSmartTube, facts.smartTubeInstalled && facts.oldAndroid)
            }
            HelpSymptom.ScanZero -> {
                val hasCauses = plan.isNotEmpty() || !facts.behaviorLatest
                add(HelpFix.YoutubeViaCloudflare, facts.cloudflareOffer)
                add(HelpFix.RestartNetFix, facts.currentProbeAllFailed)
                add(HelpFix.NetworkLatest, !facts.behaviorLatest)
                add(HelpFix.DiscordNotNeeded, facts.discordCheckOn)
                add(HelpFix.RestartNetFix)
                add(HelpFix.RescanNetwork, hasCauses && HelpFix.DiscordNotNeeded !in plan)
                add(HelpFix.ResetSettings, !facts.cloudflareOn)
                add(HelpFix.AdviceRestartDevice)
                add(HelpFix.AdviceVpn)
            }
            HelpSymptom.StopsInBackground -> {
                add(HelpFix.FrozenAfterNetworkLoss, facts.freezesWithoutNetwork)
                add(HelpFix.BatteryUnrestricted, facts.batteryRestricted)
                add(HelpFix.VendorAutostart)
                add(HelpFix.NetworkAssistant, facts.networkAssistantRisk)
                add(HelpFix.TgStableOn, !facts.tgStable && facts.tgWanted)
            }
            HelpSymptom.Other -> Unit
        }
        return plan.toList()
    }

    fun dnsChain(facts: HelpFacts): List<HelpFix> = buildList {
        if (facts.privateDnsActive) add(HelpFix.DisablePrivateDns)
        if (!facts.secureDnsOn) add(HelpFix.EnableSecureDns)
        add(HelpFix.TunnelDnsBest)
        if (!facts.isTv) add(HelpFix.TunnelDnsNext)
    }

    private fun youtubeRoute(facts: HelpFacts): List<HelpFix> = buildList {
        if (facts.cloudflareOn) {
            if (facts.cloudflareSilent) add(HelpFix.ReconnectCloudflare)
            add(HelpFix.YoutubeUsualWay)
            return@buildList
        }
        if (facts.cloudflareOffer) add(HelpFix.YoutubeViaCloudflare)
        if (facts.discordCheckOn) add(HelpFix.DiscordNotNeeded)
        add(HelpFix.UseNextStrategy)
    }

    fun whenVideoIsFine(plan: List<HelpFix>, symptom: HelpSymptom, facts: HelpFacts): List<HelpFix> {
        if (!facts.cloudflareOn || facts.cloudflareSilent || symptom !in youtubeSymptoms) return plan
        if (symptom == HelpSymptom.YoutubeSlow) return plan - setOf(HelpFix.YoutubeUsualWay, HelpFix.InstallNoDpiTube, HelpFix.AdviceVpn)
        if (HelpFix.YoutubeUsualWay !in plan) return plan
        val rest = plan - HelpFix.YoutubeUsualWay
        val place = rest.indexOfFirst { it in lastResorts }.takeIf { it >= 0 } ?: rest.size
        return rest.take(place) + HelpFix.YoutubeUsualWay + rest.drop(place)
    }

    private val lastResorts = setOf(HelpFix.InstallNoDpiTube, HelpFix.AdviceRestartDevice, HelpFix.AdviceSmartTube, HelpFix.AdviceVpn)

    fun replanned(queue: List<HelpFix>, done: Int, symptom: HelpSymptom, facts: HelpFacts): List<HelpFix> {
        val passed = queue.take(done)
        return passed + fixes(symptom, facts).filter { it !in passed }
    }

    fun fullExitPath(isTv: Boolean): String = if (isTv) "«Настройки», «Сброс», «Полное закрытие»" else "«Настройки», «Полное закрытие»"

    fun changesTunnelDns(fix: HelpFix): Boolean = fix.changesTunnelDns

    fun dnsTargetFor(symptom: HelpSymptom, packageName: String?): String? = when (symptom) {
        HelpSymptom.YoutubeDown, HelpSymptom.YoutubeBrowser, HelpSymptom.Tv -> "YouTube"
        HelpSymptom.Discord -> "Discord"
        else -> when (packageName) {
            "com.instagram.android", "com.instagram.barcelona" -> "Instagram"
            "com.openai.chatgpt" -> "ChatGPT"
            com.rupleide.netfix.core.compat.CompatibilityManager.GEMINI_PACKAGE -> "Gemini"
            HelpAppHosts.GROK -> "Grok"
            HelpAppHosts.CLAUDE -> "Claude"
            "com.spotify.music" -> "Spotify"
            "com.twitter.android" -> "X (Twitter)"
            DISCORD_PACKAGE -> "Discord"
            YOUTUBE_PACKAGE -> "YouTube"
            else -> null
        }
    }

    data class DnsRank(val key: String, val targetOk: Boolean, val okTargets: Int, val answerMs: Long)

    fun rankDns(results: Map<String, DnsCheckResult>, target: String?): List<DnsRank> {
        val checkTarget = TunnelDnsCheck.targets.firstOrNull { it.label == target }
        return results
            .filterValues { it.verdicts.isNotEmpty() && it.okTargets > 0 }
            .map { (key, result) ->
                DnsRank(
                    key = key,
                    targetOk = checkTarget == null || result.verdictFor(checkTarget) == HostVerdict.Ok,
                    okTargets = result.okTargets,
                    answerMs = result.answerMs.takeIf { it >= 0 } ?: Long.MAX_VALUE
                )
            }
            .sortedWith(compareByDescending<DnsRank> { it.targetOk }.thenByDescending { it.okTargets }.thenBy { it.answerMs })
    }

    fun dnsWasChecked(results: Collection<DnsCheckResult>): Boolean = results.any { it.verdicts.isNotEmpty() }

    fun noWorkingDnsMessage(results: Collection<DnsCheckResult>): String = when {
        !dnsWasChecked(results) -> "Проверить DNS не получилось" + (results.firstNotNullOfOrNull { it.failure }?.let { ". $it" } ?: ", попробуйте ещё раз")
        results.none { it.answerMs >= 0 } -> "Ни один DNS не ответил через NetFix"
        else -> "DNS отвечают, но сайты не открываются ни с одним. Дело не в DNS, попробуйте другой способ"
    }

    fun pickDns(ranking: List<DnsRank>, currentKey: String?, tried: Set<String>, atLeastAsGoodAsCurrent: Boolean): DnsRank? {
        val current = ranking.firstOrNull { it.key == currentKey }
        val candidate = ranking.firstOrNull { it.key != currentKey && it.key !in tried && it.targetOk } ?: return null
        if (!atLeastAsGoodAsCurrent || current == null || !current.targetOk) return candidate
        return candidate.takeIf { it.okTargets >= current.okTargets }
    }

    val cloudflareSwitches: Set<HelpFix> = setOf(HelpFix.YoutubeViaCloudflare, HelpFix.TelegramWithCloudflare)

    val spoofSensitive: Set<HelpSymptom> = setOf(
        HelpSymptom.ScanZero,
        HelpSymptom.YoutubeDown,
        HelpSymptom.Discord,
        HelpSymptom.OtherApp,
        HelpSymptom.Tv
    )

    val doneWithoutQuestion: Set<HelpSymptom> = setOf(HelpSymptom.WontStart, HelpSymptom.ScanZero)

    fun detailFor(fix: HelpFix, facts: HelpFacts?): String? = when {
        fix == HelpFix.StartBypass && facts?.bypassWanted == false ->
            "Сейчас выбран режим «Только Telegram», поэтому обход выключен. Включу его для YouTube и Discord."
        fix == HelpFix.VendorAutostart && facts?.closesAppsItself == true ->
            "Huawei и Honor сами закрывают приложения. Откройте настройки телефона, «Батарея», «Запуск приложений», выключите переключатель у NetFix и включите все три пункта."
        fix == HelpFix.ResetSettings && facts?.cloudflareOn == true ->
            fix.whatChanges + " Cloudflare нужно будет включить заново."
        fix == HelpFix.NetworkPrevious && facts?.cloudflareOn == true ->
            fix.whatChanges + " YouTube через Cloudflare тоже выключится."
        fix == HelpFix.AdviceVpn && facts?.targetPackage == DISCORD_PACKAGE && facts.networkKind == NetworkKind.Mobile ->
            "Шаги закончились, точную причину назвать не могу. Проверьте Discord на Wi-Fi: если там работает, дело в мобильной сети. Напишите в поддержку, разберёмся вместе."
        fix == HelpFix.UseDiscordStrategy && facts?.discordBestLabel != null ->
            "Лучше всего Discord работает на ${facts.discordBestLabel}${facts.discordCurrentLabel?.let { ", у текущего $it" } ?: ""}. Включу его."
        fix == HelpFix.SmartTubeProxy && facts?.proxyPort != null ->
            "В SmartTube откройте Настройки, Общие, «Настройки сети» и включите «Использовать веб-прокси». Тип SOCKS, адрес 127.0.0.1, порт ${facts.proxyPort}, без логина и пароля. Работает, только пока включён NetFix."
        fix == HelpFix.AddAppToBypass && facts?.targetPackage == com.rupleide.netfix.core.compat.CompatibilityManager.GEMINI_PACKAGE ->
            "Gemini работает через приложение Google, поэтому добавлю сразу оба."
        else -> null
    }

    fun findings(symptom: HelpSymptom, facts: HelpFacts): List<HelpFinding> {
        val list = mutableListOf<HelpFinding>()
        fun ok(text: String) = list.add(HelpFinding(HelpLevel.Ok, text))
        fun warn(text: String) = list.add(HelpFinding(HelpLevel.Warn, text))
        fun bad(text: String) = list.add(HelpFinding(HelpLevel.Bad, text))

        if (facts.betaExpired) bad("Срок тестовой версии закончился")
        if (!facts.internetDirect) bad("Интернета нет даже без NetFix, проверьте Wi-Fi или ${if (facts.isTv) "кабель" else "мобильную сеть"}") else ok("Интернет есть")
        val network = when {
            facts.onEthernet -> "кабель"
            facts.networkKind == NetworkKind.Mobile -> "мобильная сеть"
            facts.networkKind == NetworkKind.Wifi -> "Wi-Fi"
            else -> "не определена"
        }
        ok("Сеть: $network")
        if (facts.otherVpnActive) bad("Включён другой VPN, с ним NetFix не работает")
        if (facts.privateDnsActive) {
            val host = facts.privateDnsHost?.let { " $it" } ?: ""
            val tunnelDnsMatters = symptom !in setOf(HelpSymptom.TelegramNoConnect, HelpSymptom.TelegramDrops, HelpSymptom.TelegramSlowMedia, HelpSymptom.Other)
            if (!facts.systemDnsWorks) bad("Частный DNS$host не отвечает, из-за него не открываются сайты")
            else if (tunnelDnsMatters) warn("На ${if (facts.isTv) "приставке" else "телефоне"} включён частный DNS$host. Пока он включён, DNS в NetFix не работает")
            else ok("Частный DNS$host работает")
        }
        if (facts.networkDnsSpoofed) bad("Сеть отдаёт неправильные адреса сайтов, способы так не проверить")
        if (!facts.systemDnsWorks && !facts.privateDnsActive && facts.internetDirect) warn("DNS вашей сети не отдаёт адрес youtube.com")
        if (facts.networkAssistantRisk) warn("Включены Wi-Fi и мобильная сеть. Если работает «Сетевой ассистент», часть трафика может идти мимо NetFix")
        if (facts.batteryRestricted && symptom in setOf(HelpSymptom.TelegramDrops, HelpSymptom.StopsInBackground)) warn("${if (facts.isTv) "Приставка" else "Телефон"} может усыплять NetFix в фоне")

        val tgSymptom = symptom == HelpSymptom.TelegramNoConnect || symptom == HelpSymptom.TelegramDrops || symptom == HelpSymptom.TelegramSlowMedia
        if (tgSymptom) {
            if (!facts.tgProxyRunning) bad("Прокси Telegram выключен")
            else if (!facts.tgPortOpen) bad("Прокси Telegram запущен, но порт не отвечает")
            else ok("Прокси Telegram работает")
            facts.tgPortMovedFrom?.let { warn("Порт прокси сменился с $it, в Telegram мог остаться старый") }
            if (facts.tgStaleKey) bad("Telegram подключается со старым ключом прокси. Остался прокси от прошлой установки NetFix")
            when (facts.tgTrafficFlowing) {
                false -> warn("Через прокси сейчас не идёт трафик")
                true -> ok("Через прокси идёт трафик")
                null -> Unit
            }
            ok("Приоритет Cloudflare: ${if (facts.tgCfPriority) "включён" else "выключен"}")
            ok("Сервер Cloudflare: ${facts.tgCfPinned?.let { "закреплён $it" } ?: "выбирается автоматически"}")
            ok("«Чинить зависший Telegram»: ${if (facts.watchdogOn) "включено" else "выключено"}")
        } else if (symptom != HelpSymptom.Other) {
            if (facts.vpnPermissionMissing) bad("У NetFix нет разрешения на VPN")
            if (!facts.bypassRunning) bad("NetFix выключен") else ok("NetFix включён")
            if (facts.dpiPortBusy) warn(
                if (facts.dpiPortHeldByNetFix) "NetFix мешает сам себе. Если обход не включается, закройте его: ${fullExitPath(facts.isTv)}"
                else "Порт NetFix занят другим приложением"
            )
            ok("Через NetFix идут: ${appsLabel(facts.appListMode)}")
            ok("DNS: ${dnsLabel(facts.tunnelDns)}")
            if (facts.secureDnsOn) ok("Защищённый DNS включён") else warn("Защищённый DNS выключен, адреса сайтов могут подменить по пути")
            ok("Работа сети: как в ${facts.behaviorVersion}${if (facts.behaviorLatest) " (новая)" else ""}")
            if (!facts.hasScanForNetwork && !(facts.cloudflareOn && symptom in youtubeSymptoms)) warn("Для этой сети ещё не подбирали способ")
            facts.currentProbe?.let { probe ->
                when {
                    probe.youtubeOk == 0 && probe.discordOk == 0 -> bad("Текущий способ обхода не работает: ${probe.describe}")
                    facts.currentProbeYoutubeWeak || facts.currentProbeDiscordWeak -> warn("Текущий способ обхода работает частично: ${probe.describe}")
                    else -> ok("Текущий способ обхода работает: ${probe.describe}")
                }
            }
        }
        if (symptom in setOf(HelpSymptom.YoutubeDown, HelpSymptom.YoutubeFromDesktop) && !facts.youtubeInBypass && facts.appListMode != AppListMode.AllTraffic) {
            bad("YouTube не идёт через NetFix")
        }
        if (symptom in youtubeSymptoms) facts.youtubeSites?.let { bad(HelpSites.text(it)) }
        if (symptom in youtubeSymptoms && facts.cloudflareOn) {
            when {
                !facts.bypassRunning -> ok("YouTube пойдёт через Cloudflare, когда включится NetFix")
                facts.cloudflareSilent -> bad("Cloudflare не отвечает, YouTube идёт обычным способом")
                else -> ok("YouTube идёт через Cloudflare")
            }
        }
        val target = facts.targetLabel
        if (target != null) {
            if (symptom != HelpSymptom.BrokeApp && facts.appListMode != AppListMode.AllTraffic) {
                if (facts.targetInBypass) ok("$target идёт через NetFix") else bad("$target не идёт через NetFix")
            }
            if (symptom == HelpSymptom.BrokeApp && facts.targetInBypass) warn("$target идёт через NetFix")
            if (facts.targetHostsDirect.isNotEmpty()) {
                if (facts.targetWorksDirect) ok("Сервера $target открываются и без NetFix")
                else warn("Без NetFix не открываются: ${facts.targetHostsDirect.filterValues { !it }.keys.joinToString { it.substringBefore('/') }}${reasons(facts.targetFailuresDirect)}")
            }
            if (facts.targetHostsViaBypass.isNotEmpty()) {
                val failed = facts.targetHostsViaBypass.filterValues { !it }.keys
                if (failed.isEmpty()) ok("Через NetFix сервера $target открываются") else warn("Через NetFix не открываются: ${failed.joinToString { it.substringBefore('/') }}${reasons(facts.targetFailuresViaBypass)}")
            }
        }
        if (target != null && facts.targetRegionBlocked) bad("$target отвечает, что ваша страна не подходит, попробуем другой DNS")
        if (symptom == HelpSymptom.YoutubeBrowser && facts.browserPackage != null && facts.appListMode != AppListMode.AllTraffic) {
            val browser = facts.browserLabel ?: "Браузер"
            if (facts.browserInBypass) ok("$browser идёт через NetFix. Это браузер по умолчанию, другие не проверял")
            else bad("$browser не идёт через NetFix. Это браузер по умолчанию, другие не проверял")
        }
        if (symptom == HelpSymptom.Discord) ok("Звонки и трансляции Discord не проверялись, только чаты")
        if (facts.targetPackage == "com.whatsapp" && symptom == HelpSymptom.OtherApp) ok("Звонки WhatsApp не проверялись")
        if (symptom == HelpSymptom.TelegramApps) {
            if (facts.detail == HelpDetail.TelegramCalls) warn("Звонки и голосовые чаты Telegram не идут через прокси, проверить их не могу")
            else ok("Мини-приложения грузятся с обычных сайтов, а не через прокси Telegram")
        }
        if (symptom == HelpSymptom.Tv) {
            if (facts.smartTubeInstalled) {
                if (facts.smartTubeInBypass) ok("SmartTube идёт через NetFix") else bad("SmartTube не идёт через NetFix")
            }
        }
        return list
    }

    private fun reasons(checks: Map<String, HostCheck>): String =
        checks.values.filter { !it.isOk }.mapNotNull { it.failure?.text }.distinct().take(2)
            .takeIf { it.isNotEmpty() }?.joinToString(prefix = " (", postfix = ")").orEmpty()

    private fun appsLabel(mode: AppListMode): String = when (mode) {
        AppListMode.AllTraffic -> "все приложения"
        AppListMode.SelectedAppsOnly -> "только выбранные приложения"
        AppListMode.AllExceptSelected -> "все приложения, кроме выбранных"
    }

    val youtubeSymptoms: Set<HelpSymptom> = setOf(
        HelpSymptom.YoutubeDown,
        HelpSymptom.YoutubeSlow,
        HelpSymptom.YoutubeFromDesktop,
        HelpSymptom.YoutubeBrowser,
        HelpSymptom.Tv
    )

    fun dnsLabel(mode: TunnelDnsMode): String = when (mode) {
        TunnelDnsMode.System -> "системный"
        TunnelDnsMode.Cloudflare -> "1.1.1.1"
        TunnelDnsMode.Custom -> "свой"
    }

    val probesStrategy: Set<HelpSymptom> = setOf(
        HelpSymptom.YoutubeDown,
        HelpSymptom.YoutubeSlow,
        HelpSymptom.YoutubeBrowser,
        HelpSymptom.Discord,
        HelpSymptom.Tv,
        HelpSymptom.ScanZero,
        HelpSymptom.WorseAfterUpdate
    )

    fun appForSymptom(symptom: HelpSymptom): String? = when (symptom) {
        HelpSymptom.YoutubeDown, HelpSymptom.YoutubeSlow, HelpSymptom.YoutubeFromDesktop -> YOUTUBE_PACKAGE
        HelpSymptom.Discord -> DISCORD_PACKAGE
        else -> null
    }

    fun closesAppsItself(manufacturer: String?, isTv: Boolean): Boolean =
        !isTv && manufacturer?.lowercase() in setOf("huawei", "honor")

    fun freezesWithoutNetwork(manufacturer: String?, isTv: Boolean): Boolean =
        !isTv && manufacturer?.lowercase() in setOf("oneplus", "oppo", "realme")

    val cloudflareApps = setOf("com.openai.chatgpt", "com.discord")

    val smartDnsApps = setOf("com.openai.chatgpt", com.rupleide.netfix.core.compat.CompatibilityManager.GEMINI_PACKAGE, HelpAppHosts.GROK, HelpAppHosts.CLAUDE)

    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val DISCORD_PACKAGE = "com.discord"

    val knownAppHosts: Map<String, List<String>> get() = HelpAppHosts.apps.mapValues { it.value.all }

    val popularApps: List<String> = listOf(
        "com.instagram.android",
        "com.whatsapp",
        "com.twitter.android",
        "com.openai.chatgpt",
        com.rupleide.netfix.core.compat.CompatibilityManager.GEMINI_PACKAGE,
        com.rupleide.netfix.core.compat.CompatibilityManager.GOOGLE_APP_PACKAGE,
        HelpAppHosts.GROK,
        HelpAppHosts.CLAUDE,
        "com.spotify.music",
        "com.facebook.katana",
        "com.instagram.barcelona",
        HelpAppHosts.TWITCH,
        HelpAppHosts.SMART_TWITCH,
        "com.reddit.frontpage",
        "org.thoughtcrime.securesms",
        "com.viber.voip"
    )
}
