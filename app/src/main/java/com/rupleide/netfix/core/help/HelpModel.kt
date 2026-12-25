package com.rupleide.netfix.core.help

import com.rupleide.netfix.core.compat.TunnelDnsMode
import com.rupleide.netfix.core.dpibypass.AppListMode
import com.rupleide.netfix.core.dpibypass.NetworkKind
import com.rupleide.netfix.core.dpibypass.SiteMode

enum class HelpSymptom(val title: String, val subtitle: String, val needsAppPick: Boolean = false) {
    YoutubeDown("YouTube не открывается", "Не грузится лента или не идёт видео"),
    YoutubeSlow("YouTube тормозит", "Видео зависает, долго грузится"),
    YoutubeFromDesktop("YouTube медленный с рабочего стола", "Из NetFix быстрый, с иконки тормозит"),
    YoutubeBrowser("YouTube в браузере", "Сайт youtube.com не открывается"),
    TelegramNoConnect("Telegram не подключается", "Вечное «Соединение…» или «Подключение к прокси»"),
    TelegramDrops("Telegram отваливается", "Работает, а потом пропадает, чаще на мобильной сети"),
    TelegramSlowMedia("Telegram медленно грузит фото и видео", "Сообщения приходят, а картинки и видео долго грузятся"),
    TelegramApps("Мини-приложения или звонки Telegram", "Чаты работают, а бот с окном или звонок нет"),
    Discord("Discord не работает", "Не грузится, нет звонков или вечное подключение"),
    OtherApp("Другое приложение не работает", "Instagram, WhatsApp, Gemini, ChatGPT…", needsAppPick = true),
    BrokeApp("С NetFix сломалось приложение", "Без NetFix работает, с ним нет", needsAppPick = true),
    WontStart("NetFix не включается", "Или включается только Telegram"),
    WorseAfterUpdate("Стало хуже после обновления", "На прошлой версии всё работало"),
    Tv("YouTube на ТВ не работает", "SmartTube или YouTube не грузится на приставке"),
    ScanZero("Подбор не нашёл способов", "0 из N на всех способах"),
    StopsInBackground("NetFix сам выключается", "Через какое-то время в фоне всё перестаёт работать"),
    Other("Другое или не знаю", "Отправлю отчёт в поддержку")
}

enum class HelpDetail(val title: String) {
    Everything("Ничего не работает"),
    YoutubeFeed("Лента"),
    YoutubeCovers("Обложки"),
    YoutubeVideo("Видео"),
    YoutubeShorts("Shorts"),
    DiscordChats("Чаты"),
    DiscordCalls("Звонки"),
    DiscordStream("Трансляция"),
    TelegramMiniApps("Мини-приложения"),
    TelegramCalls("Звонки и голосовые чаты");

    companion object {
        fun optionsFor(symptom: HelpSymptom): List<HelpDetail> = when (symptom) {
            HelpSymptom.YoutubeDown, HelpSymptom.Tv -> listOf(YoutubeVideo, YoutubeFeed, YoutubeCovers, YoutubeShorts, Everything)
            HelpSymptom.Discord -> listOf(DiscordChats, DiscordCalls, DiscordStream, Everything)
            HelpSymptom.TelegramApps -> listOf(TelegramMiniApps, TelegramCalls)
            else -> emptyList()
        }
    }
}

enum class HelpFixKind { Auto, Manual, Advice }

enum class HelpFix(
    val kind: HelpFixKind,
    val title: String,
    val whatChanges: String,
    val howToUndo: String = "",
    val changesStrategy: Boolean = false,
    val changesTunnelDns: Boolean = false
) {
    EnableSecureDns(HelpFixKind.Auto, "Включить защищённый DNS", "Адреса сайтов будут запрашиваться по защищённому соединению, по пути их не подменить. С ним чаще открываются ChatGPT и Gemini. NetFix перезапустится.", changesTunnelDns = true),
    CheckCfServers(HelpFixKind.Auto, "Проверить серверы Cloudflare", "Проверю серверы Cloudflare, через которые работает Telegram. Если закреплённый сервер не отвечает, верну автоматический выбор."),
    TunnelDnsBest(HelpFixKind.Auto, "Подобрать DNS в NetFix", "Проверю все DNS по очереди, как в «DNS внутри туннеля», и включу лучший для вашей проблемы. Это около минуты.", changesTunnelDns = true),
    CloudflareUnfreeze(HelpFixKind.Auto, "Обойти заморозку Cloudflare", "Сеть может обрывать загрузку с серверов Cloudflare, на них работают Discord и ChatGPT. Поищу обход заново, это около минуты."),
    TunnelDnsNext(HelpFixKind.Auto, "Попробовать другой DNS", "Включу следующий DNS по результатам проверки.", changesTunnelDns = true),
    StartBypass(HelpFixKind.Auto, "Включить NetFix", "NetFix сейчас выключен. Включу его и проверю."),
    StartTgProxy(HelpFixKind.Auto, "Включить прокси Telegram", "Прокси Telegram выключен."),
    AddAppToBypass(HelpFixKind.Auto, "Пустить {app} через NetFix", "Сейчас {app} идёт мимо NetFix."),
    AllowYoutubeSites(HelpFixKind.Auto, "Разрешить YouTube в списке сайтов", "Поправлю список «Сайты» в «Обходе приложений», чтобы обход работал и для YouTube. Остальные сайты не трону."),
    AddBrowserToBypass(HelpFixKind.Auto, "Пустить {app} через NetFix", "{app} стоит браузером по умолчанию и сейчас идёт мимо NetFix. Если открываете YouTube в другом браузере, добавьте его в «Обходе приложений»."),
    RemoveAppFromBypass(HelpFixKind.Auto, "Убрать {app} из NetFix", "Некоторым приложениям NetFix мешает. {app} будет работать напрямую."),
    UseNextStrategy(HelpFixKind.Auto, "Включить лучший способ для YouTube", "Выберу по проверке на этой сети способ, где YouTube работает лучше всего. Если проверки ещё не было, сначала проверю способы, это пара минут.", changesStrategy = true),
    YoutubeUsualWay(HelpFixKind.Auto, "Вернуть обычный способ", "Включу лучший обычный способ для этой сети. Если нужно, сначала проверю, это пара минут.", "Выберите «Cloudflare» на вкладке «Ютуб».", changesStrategy = true),
    ReconnectCloudflare(HelpFixKind.Auto, "Подключить Cloudflare снова", "Cloudflare перестал отвечать. Попробую подключиться ещё раз, это до минуты."),
    UseFasterVideoStrategy(HelpFixKind.Auto, "Включить способ, где видео быстрее", "Замерю скорость видео на лучших способах этой сети и включу самый быстрый. Это минута-две.", changesStrategy = true),
    RescanNetwork(HelpFixKind.Auto, "Подобрать способ заново", "Займёт 2–5 минут, на это время NetFix выключится.", changesStrategy = true),
    DiscordNotNeeded(HelpFixKind.Auto, "Вам нужен Discord?", "Если нет, нажмите «Исправить»: подберу способ только для YouTube за 2–5 минут. Если нужен, «Пропустить».", changesStrategy = true),
    TgNewMethods(HelpFixKind.Auto, "Включить новое для Telegram", "Прокси подключится к Telegram напрямую, а если оператор закрыл серверы, найдёт другой путь. Прокси перезапустится."),
    TgCfFrontOff(HelpFixKind.Auto, "Выключить запасной путь для Telegram", "Он бывает медленнее обычного, и фото с видео грузятся долго. Выключу его. Если Telegram перестанет подключаться, нажмите «Стало хуже»."),
    TgCfPlainOff(HelpFixKind.Auto, "Выключить «Cloudflare без TLS»", "Иногда с ним Telegram работает медленнее. Прокси перезапустится."),
    TgDcAuto(HelpFixKind.Auto, "Вернуть адреса Telegram", "Вписанные вручную адреса могли устареть. Прокси перезапустится."),
    UseDiscordStrategy(HelpFixKind.Auto, "Включить лучший способ для Discord", "Выберу по проверке на этой сети способ, где Discord работает лучше всего. Если проверки ещё не было, сначала проверю способы, это пара минут.", changesStrategy = true),
    UseAnotherDiscordStrategy(HelpFixKind.Auto, "Попробовать ещё один способ для Discord", "Включу следующий по качеству способ для Discord.", changesStrategy = true),
    ResetSettings(HelpFixKind.Auto, "Сбросить настройки NetFix", "Помогает, если после обновления ничего не работает. Способы, проверки и список приложений сохранятся, способ подберу заново."),
    AdviceVpnDetected(HelpFixKind.Advice, "{app} не работает с VPN", "{app} не идёт через NetFix, но отказывается работать, когда {onDevice} включён любой VPN. Так делают многие банки и Госуслуги. Выключайте NetFix, пока пользуетесь {app}."),
    AdviceNoInternet(HelpFixKind.Advice, "Нет интернета", "Интернета нет даже без NetFix. Проверьте Wi-Fi или мобильную сеть и запустите помощник снова."),
    EnableDiscordCheck(HelpFixKind.Auto, "Учитывать Discord при подборе", "Сейчас способ подбирается только под YouTube."),
    EnableStreamProbe(HelpFixKind.Auto, "Проверять скорость видео", "При подборе NetFix будет смотреть, как быстро грузится видео."),
    EnableSmartTubeHosts(HelpFixKind.Auto, "Проверять SmartTube", "При подборе NetFix будет проверять и SmartTube."),
    DnsSystem(HelpFixKind.Auto, "DNS в NetFix: провайдерский", "Иногда сайты открываются только через DNS провайдера.", changesTunnelDns = true),
    AllAppsMode(HelpFixKind.Auto, "Пустить все приложения", "Сейчас через NetFix идут только выбранные приложения."),
    SelectedAppsMode(HelpFixKind.Auto, "Только выбранные приложения", "Сейчас через NetFix идут все приложения, а некоторым это мешает."),
    NetworkLatest(HelpFixKind.Auto, "Включить новое из этой версии", "Сейчас NetFix работает с сетью как старая версия."),
    NetworkPrevious(HelpFixKind.Auto, "Вернуть сеть как до обновления", "Выключу новое из этой версии."),
    FreePortOn(HelpFixKind.Auto, "Обходить занятый порт", "Порт NetFix может быть занят другим приложением."),
    TgWatchdogOn(HelpFixKind.Auto, "Чинить зависший Telegram", "NetFix сам перезапустит прокси, если Telegram зависнет."),
    TgCfPriorityOff(HelpFixKind.Auto, "Выключить «Приоритет Cloudflare»", "На мобильной сети это часто помогает."),
    TgStableOn(HelpFixKind.Auto, "Не усыплять прокси", "{Device} не будет усыплять прокси в фоне. Батарея будет садиться чуть быстрее."),
    TgReconnect(HelpFixKind.Auto, "Заново подключить Telegram", "Откроется Telegram, там нажмите «Подключить»."),
    RequestVpnPermission(HelpFixKind.Auto, "Дать разрешение NetFix", "Без разрешения NetFix не работает. Нажмите «ОК» в окне {ofDevice}."),
    DisableOtherVpn(HelpFixKind.Manual, "Выключить другой VPN", "Работать может только один VPN. Выключите другой в открывшихся настройках."),
    ReconnectNetwork(HelpFixKind.Manual, "Переподключить сеть", "Сеть отдаёт неправильные адреса сайтов. Выключите и включите Wi-Fi или смените сеть. Не поможет, включите «Маршрутизацию DNS» в «Настройках»."),
    DisablePrivateDns(HelpFixKind.Manual, "Выключить «Частный DNS»", "Пока он включён, DNS в NetFix не работает. В настройках выберите «Отключено» или «Автоматически»."),
    BatteryUnrestricted(HelpFixKind.Manual, "Не усыплять NetFix", "{Device} выключает NetFix в фоне. Нажмите «Разрешить»."),
    VendorAutostart(HelpFixKind.Manual, "Разрешить работу в фоне", "Включите для NetFix автозапуск и работу в фоне."),
    NetworkAssistant(HelpFixKind.Manual, "Проверить «Сетевой ассистент»", "Возможно, он пускает часть трафика мимо NetFix. Откройте Wi-Fi, «Сетевой ассистент» и выключите «Использовать мобильный интернет для ускорения». Если такого пункта нет, на время выключите мобильный интернет."),
    RestartYoutube(HelpFixKind.Manual, "Перезапустить YouTube", "Нажмите «Остановить», потом откройте YouTube заново."),
    RestartNetFix(HelpFixKind.Manual, "Перезапустить NetFix", "Нажмите «Настройки», «Полное закрытие». Потом откройте NetFix, помощник предложит подбор."),
    SmartTubeConscrypt(HelpFixKind.Manual, "Включить Conscrypt в SmartTube", "В SmartTube откройте Настройки, Общие, «Настройки сети» и включите «Включить Conscrypt». Перезапустите SmartTube. Если станет хуже, выключите обратно."),
    SmartTubeProxy(HelpFixKind.Manual, "Включить прокси в SmartTube", "Откроется SmartTube. Зайдите в Настройки, Общие, «Настройки сети» и включите «Использовать веб-прокси». Тип SOCKS, адрес 127.0.0.1, без логина и пароля."),
    TgBatterySaverOff(HelpFixKind.Auto, "Выключить «Экономию батареи»", "Из-за неё прокси может отваливаться при выключенном экране. Батарея будет садиться чуть быстрее."),
    YoutubeViaCloudflare(HelpFixKind.Manual, "YouTube через Cloudflare", "Видео пойдёт другим путём, через бесплатный сервис Cloudflare. Имя и почта не нужны.", "Выберите «Обычный способ» на вкладке «Ютуб»."),
    TelegramWithCloudflare(HelpFixKind.Manual, "Включить Cloudflare", "С ним Telegram может грузить быстрее. YouTube тоже пойдёт через Cloudflare. Имя и почта не нужны.", "Выберите «Обычный способ» на вкладке «Ютуб»."),
    InstallNoDpiTube(HelpFixKind.Manual, "Поставить NoDpiTube", "Это SmartTube со своим обходом, иногда помогает, когда видео через NetFix не идёт. NetFix его скачает. В настройках обхода NoDpiTube попробуйте режимы по очереди, начиная с третьего."),
    VideoWithoutQuic(HelpFixKind.Auto, "Видео без QUIC", "Видео пойдёт обычным соединением. Потом перезапустите YouTube, первый ролик может начаться через полминуты."),
    FrozenAfterNetworkLoss(HelpFixKind.Manual, "Если всё зависло после пропажи сети", "Без сети телефон замораживает NetFix. Нажмите «Заново» в уведомлении или откройте NetFix. Чтобы такого не было, не выключайте мобильный интернет."),
    AdviceVpn(HelpFixKind.Advice, "Помощник не справился с этой проблемой", "Шаги закончились, а точную причину назвать не могу. Напишите в поддержку, разберёмся вместе."),
    AdviceRestartDevice(HelpFixKind.Advice, "Перезагрузить устройство", "Если остальное не помогло, перезагрузите {deviceAcc}, включите NetFix и проверьте снова."),
    AdviceDiscordCalls(HelpFixKind.Advice, "Про звонки Discord", "Чаты Discord я проверил, а звонки без вашего аккаунта проверить нельзя. Если не работают только звонки, попробуйте другую сеть и напишите в поддержку."),
    AdviceTelegramCalls(HelpFixKind.Advice, "Про звонки Telegram", "Звонки не идут через прокси Telegram, поэтому NetFix их не чинит. Можно добавить Telegram в «Обход приложений», но помогает ли это, не проверено."),
    AdviceSmartTube(HelpFixKind.Advice, "Обновите SmartTube", "На старых Android он может не показывать видео. Обновите его в самом SmartTube.")
}

enum class HelpFixRole { Precondition, Change, Manual, Advice }

val HelpFix.role: HelpFixRole
    get() = when {
        kind == HelpFixKind.Advice -> HelpFixRole.Advice
        kind == HelpFixKind.Manual -> HelpFixRole.Manual
        this in setOf(
            HelpFix.StartBypass,
            HelpFix.StartTgProxy,
            HelpFix.RequestVpnPermission,
            HelpFix.AddAppToBypass,
            HelpFix.AddBrowserToBypass,
            HelpFix.AllowYoutubeSites,
            HelpFix.TgReconnect
        ) -> HelpFixRole.Precondition
        else -> HelpFixRole.Change
    }

fun HelpFix.titleFor(appLabel: String?): String = title.replace("{app}", appLabel ?: "приложение")

private const val RECONNECT_ON_TV = "Сеть отдаёт неправильные адреса сайтов. Выключите и включите Wi-Fi или переткните кабель. Не поможет, выберите другой DNS внутри NetFix: Настройки, DNS."

private const val NO_INTERNET_ON_TV = "Интернета нет даже без NetFix. Проверьте Wi-Fi или кабель приставки и запустите помощник снова."

private fun HelpFix.textOnTv(): String? = when (this) {
    HelpFix.RestartNetFix -> "Нажмите ${HelpPlanner.fullExitPath(isTv = true)}. Потом откройте NetFix, помощник предложит подбор."
    HelpFix.ReconnectNetwork -> RECONNECT_ON_TV
    HelpFix.AdviceNoInternet -> NO_INTERNET_ON_TV
    else -> null
}

fun HelpFix.textFor(appLabel: String?, isTv: Boolean = false): String =
    (if (isTv) textOnTv() ?: whatChanges else whatChanges).replace("{app}", appLabel ?: "приложение")
        .replace("{Device}", if (isTv) "Приставка" else "Телефон")
        .replace("{deviceAcc}", if (isTv) "приставку" else "телефон")
        .replace("{onDevice}", if (isTv) "на приставке" else "на телефоне")
        .replace("{ofDevice}", if (isTv) "приставки" else "телефона")

enum class HelpAnswer(val label: String) {
    Worked("Заработало"),
    Same("Ничего не изменилось"),
    Applied("Сделано"),
    Worse("Стало хуже"),
    Skipped("Пропущено"),
    Manual("Сделано вручную")
}

data class HelpProbe(val youtubeOk: Int, val youtubeTotal: Int, val discordOk: Int, val discordTotal: Int, val averageMs: Long) {
    val describe: String
        get() = buildString {
            append("YouTube $youtubeOk/$youtubeTotal")
            if (discordTotal > 0) append(", Discord $discordOk/$discordTotal")
            if (averageMs >= 0) append(", $averageMs мс")
        }
}

data class HelpFacts(
    val bypassWanted: Boolean = true,
    val bypassRunning: Boolean = true,
    val tgWanted: Boolean = true,
    val tgProxyRunning: Boolean = true,
    val tgPortOpen: Boolean = true,
    val tgTrafficFlowing: Boolean? = null,
    val tgStaleKey: Boolean = false,
    val tgPortMovedFrom: Int? = null,
    val tgCfPriority: Boolean = true,
    val tgStable: Boolean = false,
    val vpnPermissionMissing: Boolean = false,
    val otherVpnActive: Boolean = false,
    val privateDnsActive: Boolean = false,
    val privateDnsHost: String? = null,
    val networkDnsSpoofed: Boolean = false,
    val internetDirect: Boolean = true,
    val networkKind: NetworkKind? = NetworkKind.Wifi,
    val onEthernet: Boolean = false,
    val isTv: Boolean = false,
    val hasScanForNetwork: Boolean = true,
    val nextWorkingStrategy: String? = null,
    val fasterStrategy: String? = null,
    val currentProbe: HelpProbe? = null,
    val appListMode: AppListMode = AppListMode.SelectedAppsOnly,
    val youtubeInBypass: Boolean = true,
    val targetPackage: String? = null,
    val targetLabel: String? = null,
    val targetInBypass: Boolean = false,
    val targetHostsViaBypass: Map<String, Boolean> = emptyMap(),
    val targetHostsDirect: Map<String, Boolean> = emptyMap(),
    val browserPackage: String? = null,
    val browserInBypass: Boolean = false,
    val smartTubeInstalled: Boolean = false,
    val smartTubeInBypass: Boolean = false,
    val oldAndroid: Boolean = false,
    val tunnelDns: TunnelDnsMode = TunnelDnsMode.System,
    val tunnelDnsName: String? = null,
    val behaviorVersion: String = "1.0.5",
    val behaviorLatest: Boolean = true,
    val previousVersion: String? = "1.0.4",
    val freePortOn: Boolean = true,
    val watchdogOn: Boolean = true,
    val streamProbeOn: Boolean = true,
    val smartTubeHostsOn: Boolean = true,
    val discordCheckOn: Boolean = true,
    val batteryRestricted: Boolean = false,
    val networkAssistantRisk: Boolean = false,
    val dpiPortBusy: Boolean = false,
    val dpiPortHeldByNetFix: Boolean = false,
    val betaExpired: Boolean = false,
    val discordBestStrategy: String? = null,
    val discordBestLabel: String? = null,
    val discordCurrentLabel: String? = null,
    val targetRegionBlocked: Boolean = false,
    val systemDnsWorks: Boolean = true,
    val secureDnsOn: Boolean = true,
    val tgCfEnabled: Boolean = true,
    val tgCfPinned: String? = null,
    val cloudflareFreezeRuledOut: Boolean = false,
    val tgNewMethodsOff: Boolean = false,
    val tgCustomDc: Boolean = false,
    val tgCfFrontOn: Boolean = false,
    val tgCfPlainOn: Boolean = false,
    val tgBatterySaverOn: Boolean = false,
    val noDpiTubeInstalled: Boolean = false,
    val freezesWithoutNetwork: Boolean = false,
    val closesAppsItself: Boolean = false,
    val videoNoQuicOffer: Boolean = false,
    val cloudflareOffer: Boolean = false,
    val cloudflareOn: Boolean = false,
    val cloudflareSilent: Boolean = false,
    val detail: HelpDetail? = null,
    val browserLabel: String? = null,
    val proxyPort: Int? = null,
    val targetFailuresViaBypass: Map<String, HostCheck> = emptyMap(),
    val targetFailuresDirect: Map<String, HostCheck> = emptyMap(),
    val youtubeSites: SiteMode? = null
) {
    val appLabel: String? get() = targetLabel ?: browserLabel
    val currentProbeAllFailed: Boolean get() = currentProbe != null && currentProbe.youtubeOk == 0 && currentProbe.discordOk == 0
    val currentProbeYoutubeWeak: Boolean get() = currentProbe != null && currentProbe.youtubeOk * 4 < currentProbe.youtubeTotal * 3
    val currentProbeDiscordWeak: Boolean get() = currentProbe != null && currentProbe.discordTotal > 0 && currentProbe.discordOk * 4 < currentProbe.discordTotal * 3
    val targetBlockedDirect: Boolean get() = targetHostsDirect.isNotEmpty() && targetHostsDirect.values.any { !it }
    val targetWorksDirect: Boolean get() = targetHostsDirect.isNotEmpty() && targetHostsDirect.values.all { it }
    val targetBrokenViaBypass: Boolean get() = targetHostsViaBypass.isNotEmpty() && targetHostsViaBypass.values.any { !it }
}

enum class HelpLevel { Ok, Warn, Bad }

data class HelpFinding(val level: HelpLevel, val text: String)
