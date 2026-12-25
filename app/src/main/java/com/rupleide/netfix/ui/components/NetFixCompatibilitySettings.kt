package com.rupleide.netfix.ui.components

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.R
import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.compat.TunnelDnsMode
import com.rupleide.netfix.data.isActionSheetVisibleGlobal
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val HOSTNAME_RESOLVE_DELAY_MS = 700L

class CompatibilitySettingsState(private val prefs: SharedPreferences, openOwnSet: Boolean = true) {
    var behaviorVersion by mutableStateOf(CompatibilityManager.behaviorVersion(prefs))
    var customized by mutableStateOf(CompatibilityManager.isCustomized(prefs))
    var dnsMode by mutableStateOf(CompatibilityManager.tunnelDnsMode(prefs))
    var customDns by mutableStateOf(CompatibilityManager.customTunnelDns(prefs))
    var customDnsName by mutableStateOf(CompatibilityManager.customTunnelDnsName(prefs))
    var resolvingDns by mutableStateOf<String?>(null)
    val features = mutableStateMapOf<CompatFeature, Boolean>().apply {
        CompatFeature.entries.forEach { put(it, CompatibilityManager.featureEnabled(prefs, it)) }
    }
    var advancedExpanded by mutableStateOf(customized && openOwnSet)
    var showVersionSheet by mutableStateOf(false)
    var showDnsSheet by mutableStateOf(false)

    val usesEverythingNew: Boolean
        get() = !customized && CompatibilityManager.isLatestBehavior(prefs)

    val anySheetVisible: Boolean
        get() = showVersionSheet || showDnsSheet

    fun applyBehaviorVersion(version: String) {
        CompatibilityManager.setBehaviorVersion(prefs, version)
        CompatibilityManager.markPromptShown(prefs, com.rupleide.netfix.BuildConfig.VERSION_CODE)
        reload()
    }

    fun applyDnsMode(mode: TunnelDnsMode) {
        CompatibilityManager.setTunnelDnsMode(prefs, mode)
        reload()
    }

    fun applyCustomDns(raw: String, name: String? = null): Boolean {
        val accepted = CompatibilityManager.setCustomTunnelDns(prefs, raw, name)
        if (accepted) reload()
        return accepted
    }

    fun applyFeature(feature: CompatFeature, enabled: Boolean) {
        CompatibilityManager.setFeature(prefs, feature, enabled)
        reload()
    }

    fun reload() {
        behaviorVersion = CompatibilityManager.behaviorVersion(prefs)
        customized = CompatibilityManager.isCustomized(prefs)
        dnsMode = CompatibilityManager.tunnelDnsMode(prefs)
        customDns = CompatibilityManager.customTunnelDns(prefs)
        customDnsName = CompatibilityManager.customTunnelDnsName(prefs)
        CompatFeature.entries.forEach { features[it] = CompatibilityManager.featureEnabled(prefs, it) }
    }
}

@Composable
fun rememberCompatibilitySettingsState(prefs: SharedPreferences): CompatibilitySettingsState {
    val tv = LocalIsTv.current
    return remember(prefs) { CompatibilitySettingsState(prefs, openOwnSet = tv) }
}

private fun behaviorLabel(version: String): String =
    if (version == CompatibilityManager.latestVersion) "Всё новое ($version)" else "Как в $version"

private fun behaviorShortLabel(version: String, customized: Boolean): String = when {
    customized -> "Своя"
    version == CompatibilityManager.latestVersion -> "Новая"
    else -> version
}

private fun featureTopic(feature: CompatFeature): String = when (feature) {
    CompatFeature.VideoFastFail,
    CompatFeature.YoutubeVideoStrategies,
    CompatFeature.VideoCascade,
    CompatFeature.VideoDeadNodeFastFail,
    CompatFeature.VideoIpv6,
    CompatFeature.VideoByteSplit,
    CompatFeature.VideoDirectFallback,
    CompatFeature.VideoNoQuic,
    CompatFeature.PlayerApiFallback,
    CompatFeature.QuicByMeasure,
    CompatFeature.VideoGroupPick,
    CompatFeature.CoverAddresses,
    CompatFeature.SponsorBlockDirect,
    CompatFeature.OwnMethodForVideo,
    CompatFeature.VideoGreeting,
    CompatFeature.VideoQueueChoice,
    CompatFeature.WarpForYoutube,
    CompatFeature.VideoSilentServers -> "Видео YouTube"
    CompatFeature.StreamProbe,
    CompatFeature.DiscordCombinedStrategy,
    CompatFeature.SmartTubeHosts,
    CompatFeature.DiscordEchCheck,
    CompatFeature.EthernetScan,
    CompatFeature.ScanQuickFallback,
    CompatFeature.DiscordOffOnTv,
    CompatFeature.ScanSecureResolve,
    CompatFeature.ScanVideoFirst,
    CompatFeature.ScanVideoFinalists,
    CompatFeature.CommunityStrategies,
    CompatFeature.StrictPageCheck,
    CompatFeature.VideoInCheck,
    CompatFeature.LiveVideoHosts,
    CompatFeature.FastScan,
    CompatFeature.StrategyPerOperator,
    CompatFeature.MoreUserStrategies,
    CompatFeature.SteadyNetwork,
    CompatFeature.ScanSize,
    CompatFeature.FreshStrategyList -> "Подбор способа"
    CompatFeature.TgProxyWatchdog,
    CompatFeature.TgProxyCfFront,
    CompatFeature.TgProxyDefaultDc,
    CompatFeature.TgProxyCfPlain,
    CompatFeature.TgProxyCfFirst,
    CompatFeature.TgProxyCfFailover,
    CompatFeature.ReconnectButton,
    CompatFeature.TgEarlyRetry,
    CompatFeature.TgFasterFallback -> "Telegram"
    CompatFeature.SecureDns,
    CompatFeature.SystemTunnelDns,
    CompatFeature.TunnelDnsForAi,
    CompatFeature.DnsCatalogRemote,
    CompatFeature.DnsAddressRefresh,
    CompatFeature.HonestAiCheck,
    CompatFeature.MoreAiSites,
    CompatFeature.DnsBackupList -> "Нейросети и DNS"
    CompatFeature.AiAppsInBypass,
    CompatFeature.GeminiWithGoogleApp,
    CompatFeature.YtdlnisInBypass,
    CompatFeature.NoDpiTubeOutsideVpn,
    CompatFeature.MoreVideoApps,
    CompatFeature.AllExceptApps,
    CompatFeature.SiteList,
    CompatFeature.MoreBypassApps -> "Приложения и сайты"
    CompatFeature.CloudflareUnfreeze,
    CompatFeature.BatterySaver,
    CompatFeature.FreeProxyPort,
    CompatFeature.AccessibilityAutostart,
    CompatFeature.CleanRestart,
    CompatFeature.RestartAfterNetworkLoss,
    CompatFeature.QualityWatch,
    CompatFeature.UdpThroughStrategy,
    CompatFeature.PlainStrategy,
    CompatFeature.RestartOnMainNetwork,
    CompatFeature.CalmCore -> "Работа обхода"
}

private val featureTopics = listOf("Видео YouTube", "Подбор способа", "Telegram", "Нейросети и DNS", "Приложения и сайты", "Работа обхода")

private fun featureTitle(feature: CompatFeature): String = when (feature) {
    CompatFeature.FreeProxyPort -> "Обход занятого порта"
    CompatFeature.EthernetScan -> "Подбор по кабелю"
    CompatFeature.DiscordEchCheck -> "Точная проверка Discord"
    CompatFeature.TgProxyWatchdog -> "Чинить зависший Telegram"
    CompatFeature.StreamProbe -> "Проверка видео при подборе"
    CompatFeature.SmartTubeHosts -> "Проверка для SmartTube"
    CompatFeature.DiscordCombinedStrategy -> "Способ для чата и голоса Discord"
    CompatFeature.ScanQuickFallback -> "Запасной результат подбора"
    CompatFeature.SystemTunnelDns -> "Системный DNS в туннеле"
    CompatFeature.DiscordOffOnTv -> "Без Discord на ТВ"
    CompatFeature.CloudflareUnfreeze -> "Обход заморозки Cloudflare"
    CompatFeature.GeminiWithGoogleApp -> "Gemini вместе с приложением Google"
    CompatFeature.SecureDns -> "Защищённый DNS"
    CompatFeature.AiAppsInBypass -> "ChatGPT и Gemini в обходе"
    CompatFeature.BatterySaver -> "Экономия батареи"
    CompatFeature.YoutubeVideoStrategies -> "Новые способы для видео YouTube"
    CompatFeature.VideoFastFail -> "Быстрый старт видео YouTube"
    CompatFeature.TgProxyCfFront -> "Запасной путь для Telegram"
    CompatFeature.TgProxyDefaultDc -> "Прямые адреса Telegram"
    CompatFeature.TgProxyCfPlain -> "Cloudflare без TLS для Telegram"
    CompatFeature.ScanSecureResolve -> "Подбор при подмене DNS"
    CompatFeature.TgProxyCfFirst -> "Telegram через Cloudflare"
    CompatFeature.TgProxyCfFailover -> "Запасной путь для Telegram"
    CompatFeature.TunnelDnsForAi -> "Ваш DNS для ChatGPT и Gemini"
    CompatFeature.VideoCascade -> "Свой способ для видео YouTube"
    CompatFeature.VideoDeadNodeFastFail -> "Без ожидания закрытых серверов видео"
    CompatFeature.VideoIpv6 -> "IPv6 для видео"
    CompatFeature.VideoByteSplit -> "Мелкая нарезка для видео"
    CompatFeature.ReconnectButton -> "Кнопка «Заново»"
    CompatFeature.AccessibilityAutostart -> "Быстрый автозапуск"
    CompatFeature.ScanVideoFirst -> "Подбор ставит видео выше сайтов"
    CompatFeature.VideoDirectFallback -> "Видео напрямую, если обход мешает"
    CompatFeature.VideoNoQuic -> "Режим «Видео без QUIC»"
    CompatFeature.PlayerApiFallback -> "Проверка видео через запасной адрес"
    CompatFeature.DnsCatalogRemote -> "Обновлять список DNS сам"
    CompatFeature.DnsAddressRefresh -> "Новый адрес DNS, если старый замолчал"
    CompatFeature.ScanVideoFinalists -> "Подбор проверяет видео у способов для видеосерверов"
    CompatFeature.HonestAiCheck -> "Честная проверка ChatGPT и Gemini"
    CompatFeature.CommunityStrategies -> "Способы от пользователей"
    CompatFeature.YtdlnisInBypass -> "YTDLnis в списке NetFix"
    CompatFeature.NoDpiTubeOutsideVpn -> "NoDpiTube мимо NetFix"
    CompatFeature.CleanRestart -> "Чистый перезапуск обхода"
    CompatFeature.RestartAfterNetworkLoss -> "Обход оживает после пропажи сети"
    CompatFeature.StrictPageCheck -> "Подбор замечает обрывы"
    CompatFeature.VideoInCheck -> "Видео проверяется у каждого способа"
    CompatFeature.LiveVideoHosts -> "Проверка на живых серверах видео"
    CompatFeature.FastScan -> "Быстрый отсев нерабочих способов"
    CompatFeature.StrategyPerOperator -> "Свой способ у каждого оператора"
    CompatFeature.QualityWatch -> "NetFix следит за YouTube"
    CompatFeature.UdpThroughStrategy -> "QUIC и звонки по выбранному способу"
    CompatFeature.PlainStrategy -> "Режим «Только мой способ»"
    CompatFeature.QuicByMeasure -> "QUIC по результату проверки"
    CompatFeature.VideoGroupPick -> "Отдельный приём для медленного видео"
    CompatFeature.MoreUserStrategies -> "Новые способы от пользователей"
    CompatFeature.CoverAddresses -> "Обложки YouTube с рабочих адресов"
    CompatFeature.MoreVideoApps -> "Больше приложений с YouTube"
    CompatFeature.SponsorBlockDirect -> "SponsorBlock напрямую"
    CompatFeature.SteadyNetwork -> "Проверка ждёт сеть"
    CompatFeature.RestartOnMainNetwork -> "Без лишних перезапусков"
    CompatFeature.ScanSize -> "Размер подбора"
    CompatFeature.OwnMethodForVideo -> "Мой способ и для видео"
    CompatFeature.CalmCore -> "Меньше ложных переключений"
    CompatFeature.FreshStrategyList -> "Обновлённый список способов"
    CompatFeature.TgEarlyRetry -> "Повтор при раннем обрыве Telegram"
    CompatFeature.TgFasterFallback -> "Быстрее запасной путь Telegram"
    CompatFeature.MoreAiSites -> "DNS для Grok и Claude"
    CompatFeature.DnsBackupList -> "Запасной DNS"
    CompatFeature.AllExceptApps -> "Режим «Все, кроме отмеченных»"
    CompatFeature.SiteList -> "Обход для своих сайтов"
    CompatFeature.MoreBypassApps -> "Больше приложений в обходе"
    CompatFeature.VideoGreeting -> "Проверка видео как в YouTube"
    CompatFeature.VideoQueueChoice -> "Способ сам решает, как открывать видео"
    CompatFeature.VideoSilentServers -> "Не ждать молчащий сервер видео"
    CompatFeature.WarpForYoutube -> "YouTube через Cloudflare"
}

private fun featureSubtitle(feature: CompatFeature): String = when (feature) {
    CompatFeature.FreeProxyPort -> "Если порт занят другой программой, NetFix возьмёт свободный"
    CompatFeature.EthernetScan -> "Для ТВ и приставок с интернетом по кабелю"
    CompatFeature.DiscordEchCheck -> "Подбор проверяет ещё один адрес Discord, когда «Проверять Discord» включено"
    CompatFeature.TgProxyWatchdog -> "Если Telegram долго висит на «Подключение…», прокси перезапустится сам"
    CompatFeature.StreamProbe -> "Подбор загружает кусок настоящего видео и выбирает самый быстрый способ"
    CompatFeature.SmartTubeHosts -> "Если стоит SmartTube, подбор проверяет и его серверы"
    CompatFeature.DiscordCombinedStrategy -> "Ещё один способ в подборе, с которым работают и чат, и голос"
    CompatFeature.ScanQuickFallback -> "Если полная проверка не прошла, берётся лучший способ из быстрой"
    CompatFeature.SystemTunnelDns -> "DNS вашей сети вместо 1.1.1.1"
    CompatFeature.DiscordOffOnTv -> "На ТВ «Проверять Discord» по умолчанию выключено"
    CompatFeature.CloudflareUnfreeze -> "Если сеть обрывает Discord, ChatGPT и другие сайты, NetFix найдёт рабочий адрес"
    CompatFeature.GeminiWithGoogleApp -> "Если Gemini в списке, через NetFix пойдёт и приложение Google"
    CompatFeature.SecureDns -> "Оператор не подменит адреса сайтов, а ChatGPT и Gemini откроются с любым DNS"
    CompatFeature.AiAppsInBypass -> "ChatGPT и Gemini сразу в списке NetFix, убрать можно в «Обходе приложений»"
    CompatFeature.BatterySaver -> "При выключенном экране прокси Telegram не держит лишние соединения"
    CompatFeature.YoutubeVideoStrategies -> "Подбор пробует способы, которые открывают серверы видео YouTube"
    CompatFeature.VideoFastFail -> "YouTube не ждёт заблокированный сервер видео, а зависшее видео перезапускается само"
    CompatFeature.TgProxyCfFront -> "Если оператор закрыл серверы прокси Telegram, NetFix найдёт рабочий путь"
    CompatFeature.TgProxyDefaultDc -> "При автовыборе адресов DC прокси сначала подключается к Telegram напрямую, это быстрее"
    CompatFeature.TgProxyCfPlain -> "Прокси Telegram подключается к Cloudflare через порт 80, если не вышло, то как раньше"
    CompatFeature.ScanSecureResolve -> "Если сеть не отдаёт адрес YouTube, подбор и помощник узнают его сами и проверяют заново"
    CompatFeature.TgProxyCfFirst -> "Прокси сразу идёт через Cloudflare и не показывает окно «некорректные настройки»"
    CompatFeature.TgProxyCfFailover -> "Если сервер Cloudflare молчит, прокси берёт другой, а если молчат все, идёт напрямую"
    CompatFeature.TunnelDnsForAi -> "Если вы выбрали DNS внутри NetFix, ChatGPT и Gemini сначала спрашивают его"
    CompatFeature.VideoCascade -> "Для серверов видео NetFix пробует способы по очереди и запоминает рабочий"
    CompatFeature.VideoDeadNodeFastFail -> "Если сервер видео закрыт, YouTube сразу переходит на запасной, а не ждёт"
    CompatFeature.VideoIpv6 -> "Если у сети есть IPv6, видео тоже идёт через NetFix по IPv6"
    CompatFeature.VideoByteSplit -> "Если другие способы не помогли, NetFix режет начало соединения с видео на мелкие части"
    CompatFeature.ReconnectButton -> "Кнопка в уведомлении NetFix подключает обход заново, если после смены сети всё зависло"
    CompatFeature.AccessibilityAutostart -> "Через «Специальные возможности» NetFix запускается сразу после включения ТВ"
    CompatFeature.ScanVideoFirst -> "Подбор выбирает способ, на котором загрузилось видео, даже если сайтов открылось меньше"
    CompatFeature.VideoDirectFallback -> "Если ни один способ не открыл сервер видео, NetFix пробует подключиться к нему напрямую"
    CompatFeature.VideoNoQuic -> "Помощник может перевести видео на обычное соединение, где работают способы NetFix"
    CompatFeature.PlayerApiFallback -> "Если youtube.com недоступен, видео проверяется через адрес приложения YouTube"
    CompatFeature.DnsCatalogRemote -> "Раз в сутки NetFix скачивает свежий список DNS. Без этого обновляйте его кнопкой"
    CompatFeature.DnsAddressRefresh -> "Если выбранный DNS перестал отвечать, NetFix узнаёт его новый адрес"
    CompatFeature.ScanVideoFinalists -> "Подбор проверяет видео ещё у двух способов для серверов видео. Дольше на полминуты"
    CompatFeature.HonestAiCheck -> "Проверка DNS отмечает ChatGPT и Gemini рабочими, только если открываются и адреса их приложений"
    CompatFeature.CommunityStrategies -> "Подбор пробует ещё два способа для YouTube, которые прислали пользователи"
    CompatFeature.YtdlnisInBypass -> "Загрузчик видео YTDLnis сразу идёт через NetFix, убрать можно в «Обходе приложений»"
    CompatFeature.NoDpiTubeOutsideVpn -> "У NoDpiTube свой обход, поэтому NetFix его не трогает, даже в режиме «Все приложения»"
    CompatFeature.CleanRestart -> "Перед запуском и подбором NetFix закрывает всё, что осталось от прошлого раза"
    CompatFeature.RestartAfterNetworkLoss -> "Когда интернет пропал и вернулся, NetFix сам подключает обход заново"
    CompatFeature.StrictPageCheck -> "Если сайт оборвался на середине, способ для него не считается рабочим"
    CompatFeature.VideoInCheck -> "Качает кусок ролика и обложку, лучший способ проверяет дольше"
    CompatFeature.LiveVideoHosts -> "Подбор проверяет серверы, которые YouTube назначил вашей сети"
    CompatFeature.FastScan -> "Подбор не ждёт лишнего там, где ответа уже не будет"
    CompatFeature.StrategyPerOperator -> "После смены SIM-карты NetFix вспомнит способ для этого оператора"
    CompatFeature.QualityWatch -> "Раз в полчаса проверяет YouTube и предлагает другой способ"
    CompatFeature.UdpThroughStrategy -> "Способ обрабатывает и этот трафик, а не только обычные соединения"
    CompatFeature.PlainStrategy -> "Можно запустить способ без добавок NetFix, как в ByeByeDPI"
    CompatFeature.QuicByMeasure -> "После подбора NetFix сам решает, пускать ли видео через QUIC"
    CompatFeature.VideoGroupPick -> "Если видео идёт медленно или с задержкой, NetFix ищет для видеосерверов приём быстрее"
    CompatFeature.MoreUserStrategies -> "Ещё четыре способа из чата участвуют в подборе"
    CompatFeature.CoverAddresses -> "Если адрес обложек не отвечает, NetFix подставляет другой адрес Google"
    CompatFeature.MoreVideoApps -> "PipePipe, Tubular, RVX, Morphe, LibreTube и Grayjay идут через обход"
    CompatFeature.SponsorBlockDirect -> "Адрес SponsorBlock идёт без обработки, а если сеть его сбросит, по способу"
    CompatFeature.SteadyNetwork -> "Если связь прервалась, NetFix дождётся её и повторит шаг"
    CompatFeature.RestartOnMainNetwork -> "Обход на Wi-Fi не перезапускается из-за мобильной сети"
    CompatFeature.ScanSize -> "Ползунок задаёт, сколько способов проверить. Первыми идут те, что уже работали"
    CompatFeature.OwnMethodForVideo -> "Если видео YouTube не открылось, NetFix пробует ваш способ"
    CompatFeature.CalmCore -> "Если приложение само закрыло соединение, это не ошибка способа"
    CompatFeature.FreshStrategyList -> "31 новый способ, без дублей. Номера старых не меняются"
    CompatFeature.TgEarlyRetry -> "Если соединение оборвалось до первого ответа, прокси сразу пробует ещё раз"
    CompatFeature.TgFasterFallback -> "Если прямой путь молчит, прокси раньше переходит на запасной"
    CompatFeature.MoreAiSites -> "Адреса Grok и Claude тоже идут через DNS для нейросетей"
    CompatFeature.DnsBackupList -> "Если выбранный DNS замолчал, NetFix берёт следующий из сохранённых"
    CompatFeature.AllExceptApps -> "Через NetFix идут все приложения, кроме отмеченных"
    CompatFeature.SiteList -> "Свои сайты: обход их не трогает или, наоборот, включается для них"
    CompatFeature.MoreBypassApps -> "Новые приложения из списка NetFix идут через обход"
    CompatFeature.VideoGreeting -> "Подбор обращается к видеосерверам так же, как приложение, чтобы ролик начинался быстрее"
    CompatFeature.VideoSilentServers -> "YouTube быстрее переходит на запасной сервер, если основной недоступен"
    CompatFeature.WarpForYoutube -> "NetFix предложит его, если видео не идёт. Сам он не включается"
    CompatFeature.VideoQueueChoice -> "Если видео лучше идёт без добавок NetFix, подбор отключит их для этой сети"
}

private fun featureIcon(feature: CompatFeature) = when (feature) {
    CompatFeature.FreeProxyPort -> Icons.Default.Hub
    CompatFeature.EthernetScan -> Icons.Default.Cable
    CompatFeature.DiscordEchCheck -> Icons.Default.Forum
    CompatFeature.TgProxyWatchdog -> Icons.Default.Sync
    CompatFeature.StreamProbe -> Icons.Default.PlayCircle
    CompatFeature.SmartTubeHosts -> Icons.Default.Tv
    CompatFeature.DiscordCombinedStrategy -> Icons.Default.Headset
    CompatFeature.ScanQuickFallback -> Icons.Default.SettingsBackupRestore
    CompatFeature.SystemTunnelDns -> Icons.Default.Dns
    CompatFeature.DiscordOffOnTv -> Icons.Default.Tv
    CompatFeature.CloudflareUnfreeze -> Icons.Default.Cloud
    CompatFeature.GeminiWithGoogleApp -> Icons.Default.AutoAwesome
    CompatFeature.SecureDns -> Icons.Default.Dns
    CompatFeature.AiAppsInBypass -> Icons.Default.AutoAwesome
    CompatFeature.BatterySaver -> Icons.Default.BatteryChargingFull
    CompatFeature.YoutubeVideoStrategies -> Icons.Default.AutoAwesome
    CompatFeature.VideoFastFail -> Icons.Default.PlayCircle
    CompatFeature.TgProxyCfFront -> Icons.Default.Cloud
    CompatFeature.TgProxyDefaultDc -> Icons.Default.Hub
    CompatFeature.TgProxyCfPlain -> Icons.Default.Cloud
    CompatFeature.ScanSecureResolve -> Icons.Default.Dns
    CompatFeature.TgProxyCfFirst -> Icons.Default.Cloud
    CompatFeature.TgProxyCfFailover -> Icons.Default.Hub
    CompatFeature.TunnelDnsForAi -> Icons.Default.Dns
    CompatFeature.VideoCascade -> Icons.Default.PlayCircle
    CompatFeature.VideoDeadNodeFastFail -> Icons.Default.Sync
    CompatFeature.VideoIpv6 -> Icons.Default.Hub
    CompatFeature.VideoByteSplit -> Icons.Default.PlayCircle
    CompatFeature.ReconnectButton -> Icons.Default.Sync
    CompatFeature.AccessibilityAutostart -> Icons.Default.Tv
    CompatFeature.ScanVideoFirst -> Icons.Default.PlayCircle
    CompatFeature.VideoDirectFallback -> Icons.Default.PlayCircle
    CompatFeature.VideoNoQuic -> Icons.Default.PlayCircle
    CompatFeature.PlayerApiFallback -> Icons.Default.PlayCircle
    CompatFeature.DnsCatalogRemote -> Icons.Default.Dns
    CompatFeature.DnsAddressRefresh -> Icons.Default.Dns
    CompatFeature.ScanVideoFinalists -> Icons.Default.PlayCircle
    CompatFeature.HonestAiCheck -> Icons.Default.Dns
    CompatFeature.CommunityStrategies -> Icons.Default.AutoAwesome
    CompatFeature.YtdlnisInBypass -> Icons.Default.PlayCircle
    CompatFeature.NoDpiTubeOutsideVpn -> Icons.Default.Tv
    CompatFeature.CleanRestart -> Icons.Default.Sync
    CompatFeature.RestartAfterNetworkLoss -> Icons.Default.Sync
    CompatFeature.StrictPageCheck -> Icons.Default.Search
    CompatFeature.VideoInCheck -> Icons.Default.PlayCircle
    CompatFeature.LiveVideoHosts -> Icons.Default.Hub
    CompatFeature.FastScan -> Icons.Default.Search
    CompatFeature.StrategyPerOperator -> Icons.Default.Tune
    CompatFeature.QualityWatch -> Icons.Default.Sync
    CompatFeature.UdpThroughStrategy -> Icons.Default.Tune
    CompatFeature.PlainStrategy -> Icons.Default.Tune
    CompatFeature.QuicByMeasure -> Icons.Default.PlayCircle
    CompatFeature.VideoGroupPick -> Icons.Default.PlayCircle
    CompatFeature.MoreUserStrategies -> Icons.Default.Search
    CompatFeature.CoverAddresses -> Icons.Default.Sync
    CompatFeature.MoreVideoApps -> Icons.Default.PlayCircle
    CompatFeature.SponsorBlockDirect -> Icons.Default.Sync
    CompatFeature.SteadyNetwork -> Icons.Default.Sync
    CompatFeature.RestartOnMainNetwork -> Icons.Default.Sync
    CompatFeature.ScanSize -> Icons.Default.Search
    CompatFeature.OwnMethodForVideo -> Icons.Default.Search
    CompatFeature.CalmCore -> Icons.Default.Sync
    CompatFeature.FreshStrategyList -> Icons.Default.Search
    CompatFeature.TgEarlyRetry -> Icons.Default.Sync
    CompatFeature.TgFasterFallback -> Icons.Default.Sync
    CompatFeature.MoreAiSites -> Icons.Default.Dns
    CompatFeature.DnsBackupList -> Icons.Default.Dns
    CompatFeature.AllExceptApps -> Icons.Default.Tune
    CompatFeature.SiteList -> Icons.Default.Tune
    CompatFeature.MoreBypassApps -> Icons.Default.PlayCircle
    CompatFeature.VideoGreeting -> Icons.Default.PlayCircle
    CompatFeature.VideoSilentServers -> Icons.Default.PlayCircle
    CompatFeature.WarpForYoutube -> Icons.Default.PlayCircle
    CompatFeature.VideoQueueChoice -> Icons.Default.PlayCircle
}

private val featuresWithOwnControl = setOf(CompatFeature.SystemTunnelDns, CompatFeature.SecureDns, CompatFeature.TgProxyCfPlain, CompatFeature.WarpForYoutube)

private fun dnsModeLabel(mode: TunnelDnsMode, customName: String?): String = when (mode) {
    TunnelDnsMode.System -> "Системный"
    TunnelDnsMode.Cloudflare -> "1.1.1.1"
    TunnelDnsMode.Custom -> customName ?: "Свой адрес"
}

private val tunnelDnsPresets get() = com.rupleide.netfix.core.dnscheck.TunnelDnsCatalog.presets

private const val TUNNEL_DNS_SYSTEM = com.rupleide.netfix.core.dnscheck.TunnelDnsCatalog.SYSTEM
private const val TUNNEL_DNS_CLOUDFLARE = com.rupleide.netfix.core.dnscheck.TunnelDnsCatalog.CLOUDFLARE
private const val TUNNEL_DNS_CUSTOM = com.rupleide.netfix.core.dnscheck.TunnelDnsCatalog.CUSTOM

private fun restartBypassForDns(context: android.content.Context) {
    com.rupleide.netfix.core.dpibypass.ServiceManager.restart(context.applicationContext, com.rupleide.netfix.data.Mode.VPN)
}

private val dnsHostname = Regex("""^(?=.{4,253}$)([a-zA-Z0-9-]{1,63}\.)+[a-zA-Z]{2,63}$""")

private suspend fun resolveDnsAddress(address: String): List<String> = withContext(Dispatchers.IO) {
    val trimmed = address.trim()
    if (CompatibilityManager.isIpLiteral(trimmed)) return@withContext listOf(trimmed)
    if (!dnsHostname.matches(trimmed)) return@withContext emptyList()
    try {
        java.net.InetAddress.getAllByName(trimmed)
            .filterIsInstance<java.net.Inet4Address>()
            .mapNotNull { it.hostAddress }
            .distinct()
            .take(2)
    } catch (_: Exception) {
        emptyList()
    }
}

@Composable
fun ColumnScope.CompatibilitySettingsRows(
    state: CompatibilitySettingsState,
    onVideoServers: () -> Unit = {},
    extraAdvancedRows: @Composable ColumnScope.() -> Unit = {}
) {
    val highlighted = com.rupleide.netfix.data.settingHighlightGlobal
    val tv = LocalIsTv.current
    LaunchedEffect(highlighted) {
        if (!tv && highlighted == com.rupleide.netfix.core.whatsnew.WhatsNewIds.SECURE_DNS) state.advancedExpanded = true
    }
    NfRow(
        title = "Работа сети",
        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.COMPAT,
        subtitle = if (state.customized) {
            "Свой набор в тонкой настройке. Выберите версию, чтобы вернуть как было"
        } else {
            "Если после обновления что-то сломалось, выберите прошлую версию"
        },
        icon = Icons.Default.History,
        onClick = { state.showVersionSheet = true },
        trailing = { NfValueTrailing(behaviorShortLabel(state.behaviorVersion, state.customized)) }
    )
    NfDivider()
    val chevronRotation by animateFloatAsState(
        targetValue = if (state.advancedExpanded) 90f else 0f,
        animationSpec = tween(220),
        label = "compatChevron"
    )
    NfRow(
        title = "Тонкая настройка",
        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TELEGRAM,
        subtitle = "Отдельные функции и обход через root",
        icon = Icons.Default.Tune,
        onClick = { state.advancedExpanded = !state.advancedExpanded },
        trailing = {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Nf.TextSub,
                modifier = Modifier.size(18.dp).rotate(chevronRotation)
            )
        }
    )
    AnimatedVisibility(
        visible = state.advancedExpanded,
        enter = expandVertically(tween(260)) + fadeIn(tween(220)),
        exit = shrinkVertically(tween(220)) + fadeOut(tween(150))
    ) {
        Column {
            CompatibilityAdvancedRows(state, onVideoServers)
            extraAdvancedRows()
        }
    }
    if (tv) Text(
        text = "Не помогло? Откройте «Информация», «Помощник».",
        color = Nf.TextSub,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp)
    )
}

private fun topicIcon(topic: String) = when (topic) {
    "Видео YouTube" -> Icons.Default.PlayCircle
    "Подбор способа" -> Icons.Default.Search
    "Telegram" -> Icons.Default.Forum
    "Нейросети и DNS" -> Icons.Default.AutoAwesome
    "Приложения и сайты" -> Icons.Default.Tune
    else -> Icons.Default.Sync
}

@Composable
private fun ColumnScope.CompatibilityAdvancedRows(state: CompatibilitySettingsState, onVideoServers: () -> Unit) {
    var openTopic by remember { mutableStateOf<String?>(null) }
    NfDivider()
    if (!LocalIsTv.current) {
        SecureDnsRow(state)
        DnsCatalogRow()
        NfDivider()
        NfRow(
            title = "Проверить серверы видео",
            subtitle = "Отвечают ли они в вашей сети",
            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.FIXES_108,
            icon = Icons.Default.PlayCircle,
            onClick = onVideoServers,
            trailing = { NfValueTrailing() }
        )
        NfDivider()
    }
    featureTopics.forEach { topic ->
        val features = CompatFeature.entries.filter { featureTopic(it) == topic && it !in featuresWithOwnControl }.reversed()
        if (features.isEmpty()) return@forEach
        val open = openTopic == topic
        val rotation by animateFloatAsState(if (open) 90f else 0f, tween(220), label = "topicChevron")
        NfRow(
            title = topic,
            icon = topicIcon(topic),
            subtitle = "Включено ${features.count { state.features[it] == true }} из ${features.size}",
            onClick = { openTopic = if (open) null else topic },
            trailing = {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = Nf.TextSub,
                    modifier = Modifier.size(18.dp).rotate(rotation)
                )
            }
        )
        NfDivider()
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(260)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(220)) + fadeOut(tween(150))
        ) {
            Column {
                features.forEach { feature ->
                    NfSwitchRow(
                        title = featureTitle(feature),
                        subtitle = "${featureSubtitle(feature)} · ${feature.sinceVersion}",
                        icon = featureIcon(feature),
                        checked = state.features[feature] == true,
                        onCheckedChange = { state.applyFeature(feature, it) }
                    )
                    NfDivider()
                    if (feature == CompatFeature.VideoNoQuic && state.features[feature] == true) VideoNoQuicRow()
                    if (feature == CompatFeature.PlainStrategy && state.features[feature] == true) PlainStrategyRow()
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PlainStrategyRow() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE) }
    var on by remember { mutableStateOf(com.rupleide.netfix.core.dpibypass.PlainStrategy.userOn(prefs)) }
    NfSwitchRow(
        title = "Только мой способ",
        subtitle = "Включите, если способ работает в ByeByeDPI, а здесь нет",
        icon = Icons.Default.Tune,
        checked = on,
        onCheckedChange = { checked ->
            on = checked
            com.rupleide.netfix.core.dpibypass.PlainStrategy.setUserOn(prefs, checked)
            if (com.rupleide.netfix.core.dpibypass.ServiceManager.isAlive) restartBypassForDns(context)
        }
    )
    NfDivider()
}

@Composable
private fun ColumnScope.VideoNoQuicRow() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE) }
    var on by remember { mutableStateOf(com.rupleide.netfix.core.dpibypass.VideoNoQuic.userOn(prefs)) }
    NfSwitchRow(
        title = "Видео без QUIC",
        subtitle = "Включите, если лента YouTube грузится, а видео нет. Видео пойдёт через обычное соединение",
        icon = Icons.Default.PlayCircle,
        checked = on,
        onCheckedChange = { checked ->
            on = checked
            com.rupleide.netfix.core.dpibypass.VideoNoQuic.setUserOn(prefs, checked)
            if (com.rupleide.netfix.core.dpibypass.ServiceManager.isAlive) restartBypassForDns(context)
        }
    )
    NfDivider()
}

@Composable
fun ColumnScope.DnsCatalogRow() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE) }
    if (!CompatibilityManager.availableInBehavior(prefs, CompatFeature.DnsCatalogRemote)) return
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var updating by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(com.rupleide.netfix.core.dnscheck.DnsCatalog.revision) }
    var updatedAt by remember { mutableStateOf(com.rupleide.netfix.core.dnscheck.DnsCatalog.updatedAt(context)) }
    val subtitle = when {
        updating -> "Обновляю…"
        revision == 0 -> "Встроенный в приложение"
        updatedAt > 0 -> "Версия $revision от ${java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(java.util.Date(updatedAt))}"
        else -> "Версия $revision"
    }
    val refresh: () -> Unit = {
        if (!updating) {
            updating = true
            scope.launch {
                val result = withContext(Dispatchers.IO) { com.rupleide.netfix.core.dnscheck.DnsCatalog.refreshNow(context) }
                revision = com.rupleide.netfix.core.dnscheck.DnsCatalog.revision
                updatedAt = com.rupleide.netfix.core.dnscheck.DnsCatalog.updatedAt(context)
                updating = false
                val text = when (result) {
                    com.rupleide.netfix.core.dnscheck.DnsCatalog.RefreshResult.Updated -> "Список DNS обновлён"
                    com.rupleide.netfix.core.dnscheck.DnsCatalog.RefreshResult.Same -> "У вас уже последний список DNS"
                    com.rupleide.netfix.core.dnscheck.DnsCatalog.RefreshResult.Failed -> "Не получилось скачать список, проверьте интернет"
                }
                android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    NfDivider()
    NfRow(
        title = "Список готовых DNS",
        subtitle = subtitle,
        icon = Icons.Default.Dns,
        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.FIXES_107,
        onClick = refresh,
        trailing = { NfMiniButton("Обновить", onClick = refresh) }
    )
}

@Composable
private fun SecureDnsRow(state: CompatibilitySettingsState) {
    val context = androidx.compose.ui.platform.LocalContext.current
    NfSwitchRow(
        title = featureTitle(CompatFeature.SecureDns),
        subtitle = featureSubtitle(CompatFeature.SecureDns),
        icon = featureIcon(CompatFeature.SecureDns),
        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.SECURE_DNS,
        checked = state.features[CompatFeature.SecureDns] == true,
        onCheckedChange = {
            state.applyFeature(CompatFeature.SecureDns, it)
            restartBypassForDns(context)
        }
    )
}

@Composable
fun ColumnScope.TunnelDnsRows(state: CompatibilitySettingsState, showSecure: Boolean = true) {
    val context = androidx.compose.ui.platform.LocalContext.current
    if (showSecure) {
        SecureDnsRow(state)
        NfDivider()
    }
    NfRow(
        title = "DNS внутри туннеля",
        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.DNS_108,
        subtitle = "Только когда NetFix включён",
        icon = Icons.Default.Dns,
        onClick = { state.showDnsSheet = true },
        trailing = { NfValueTrailing(dnsModeLabel(state.dnsMode, state.customDnsName)) }
    )
    if (state.dnsMode == TunnelDnsMode.Custom) {
        var draft by remember(state.customDnsName) {
            mutableStateOf(
                state.customDnsName?.let { name -> tunnelDnsPresets.firstOrNull { it.name == name }?.address ?: name.takeIf { dnsHostname.matches(it) } }
                    ?: state.customDns
            )
        }
        var edited by remember(state.customDnsName) { mutableStateOf(false) }
        var resolveFailed by remember { mutableStateOf(false) }
        var resolvedHost by remember { mutableStateOf<String?>(null) }
        val isHostname = dnsHostname.matches(draft.trim())
        val draftIsInvalid = draft.isNotBlank() && !isHostname && CompatibilityManager.parseDnsServers(draft).isEmpty()
        var appliedServers by remember { mutableStateOf(state.customDns) }
        LaunchedEffect(draft) {
            resolveFailed = false
            delay(HOSTNAME_RESOLVE_DELAY_MS)
            if (isHostname && edited) {
                val host = draft.trim()
                val servers = resolveDnsAddress(host)
                if (servers.isEmpty()) {
                    resolveFailed = true
                    return@LaunchedEffect
                }
                val name = tunnelDnsPresets.firstOrNull { it.address.equals(host, ignoreCase = true) }?.name ?: host
                state.applyCustomDns(servers.joinToString(", "), name)
                resolvedHost = host
            }
            if (!draftIsInvalid && state.customDns.isNotBlank() && state.customDns != appliedServers) {
                appliedServers = state.customDns
                restartBypassForDns(context)
            }
        }
        val unfinishedHost by androidx.compose.runtime.rememberUpdatedState(
            draft.trim().takeIf { isHostname && edited && it != resolvedHost }
        )
        val needsRestart by androidx.compose.runtime.rememberUpdatedState(
            !draftIsInvalid && state.customDns.isNotBlank() && state.customDns != appliedServers
        )
        androidx.compose.runtime.DisposableEffect(Unit) {
            onDispose {
                val host = unfinishedHost
                if (state.dnsMode != TunnelDnsMode.Custom) return@onDispose
                if (host != null) {
                    kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                        val servers = resolveDnsAddress(host)
                        if (servers.isNotEmpty() && state.dnsMode == TunnelDnsMode.Custom) {
                            val name = tunnelDnsPresets.firstOrNull { it.address.equals(host, ignoreCase = true) }?.name ?: host
                            state.applyCustomDns(servers.joinToString(", "), name)
                            restartBypassForDns(context)
                        }
                    }
                } else if (needsRestart) {
                    restartBypassForDns(context)
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 8.dp)) {
            NetFixTextField(
                value = draft,
                onValueChange = {
                    draft = it
                    edited = true
                    if (!dnsHostname.matches(it.trim())) state.applyCustomDns(it)
                },
                label = "Адрес DNS",
                placeholder = "Например 8.8.8.8 или dns.geohide.ru",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth()
            )
        }
        val hint = when {
            draftIsInvalid -> "Нужен IP-адрес вроде 8.8.8.8 или имя вроде dns.geohide.ru"
            resolveFailed -> "Не получилось узнать адрес ${draft.trim()}. Проверьте имя или интернет"
            isHostname && resolvedHost == draft.trim() -> "${draft.trim()}: ${state.customDns}"
            isHostname -> "Узнаю адрес…"
            else -> "IP-адрес или имя DNS. Пока адрес не задан, используется системный DNS."
        }
        Text(
            text = hint,
            color = if (draftIsInvalid || resolveFailed) Nf.RedText else Nf.TextSub,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 8.dp)
        )
    }
}

@Composable
fun CompatibilitySettingsSheets(state: CompatibilitySettingsState) {
    com.rupleide.netfix.data.TrackActionSheetVisible(state.anySheetVisible)
    val context = androidx.compose.ui.platform.LocalContext.current
    val dnsScope = androidx.compose.runtime.rememberCoroutineScope()

    NetFixActionSheet(
        visible = state.showVersionSheet,
        onDismissRequest = { state.showVersionSheet = false },
        icon = Icons.Default.History,
        title = "Работа сети",
        subtitle = "Выберите, как NetFix работает с сетью. Если на прошлой версии всё работало, а сейчас нет, выберите её.",
        options = CompatibilityManager.behaviorChoices.reversed().map { version ->
            NetFixSheetOption(
                label = behaviorLabel(version),
                selected = !state.customized && state.behaviorVersion == version
            ) {
                state.applyBehaviorVersion(version)
                state.showVersionSheet = false
            }
        },
        footnote = "Изменения применятся при следующем запуске обхода"
    )

    val customIsPreset = tunnelDnsPresets.any { it.name == state.customDnsName }
    val customServers = CompatibilityManager.parseDnsServers(state.customDns).filter { !it.contains(':') }
    val customServer = customServers.firstOrNull()
    val tunnelDnsChoices = listOf(
        com.rupleide.netfix.ui.TunnelDnsChoice(
            key = TUNNEL_DNS_SYSTEM,
            label = TUNNEL_DNS_SYSTEM,
            address = "DNS вашей сети",
            selected = state.dnsMode == TunnelDnsMode.System,
            systemDns = true,
            server = { emptyList() }
        ),
        com.rupleide.netfix.ui.TunnelDnsChoice(
            key = TUNNEL_DNS_CLOUDFLARE,
            label = TUNNEL_DNS_CLOUDFLARE,
            address = "1.1.1.1",
            selected = state.dnsMode == TunnelDnsMode.Cloudflare,
            server = { listOf("1.1.1.1") }
        )
    ) + tunnelDnsPresets.map { preset ->
        com.rupleide.netfix.ui.TunnelDnsChoice(
            key = preset.name,
            label = preset.name,
            address = preset.address,
            selected = state.dnsMode == TunnelDnsMode.Custom && state.customDnsName == preset.name,
            server = { com.rupleide.netfix.core.dnscheck.TunnelDnsCheck.resolveServers(preset.address) }
        )
    } + com.rupleide.netfix.ui.TunnelDnsChoice(
        key = TUNNEL_DNS_CUSTOM,
        label = TUNNEL_DNS_CUSTOM,
        address = if (customIsPreset) "" else customServer.orEmpty(),
        selected = state.dnsMode == TunnelDnsMode.Custom && !customIsPreset,
        server = { customServers }
    )
    com.rupleide.netfix.ui.TunnelDnsSheet(
        visible = state.showDnsSheet,
        choices = tunnelDnsChoices,
        onClose = { state.showDnsSheet = false },
        onSelect = { picked ->
            val choice = picked.key
            val preset = tunnelDnsPresets.firstOrNull { it.name == choice }
            when {
                choice == TUNNEL_DNS_SYSTEM -> {
                    state.applyDnsMode(TunnelDnsMode.System)
                    state.showDnsSheet = false
                    restartBypassForDns(context)
                }
                choice == TUNNEL_DNS_CLOUDFLARE -> {
                    state.applyDnsMode(TunnelDnsMode.Cloudflare)
                    state.showDnsSheet = false
                    restartBypassForDns(context)
                }
                preset != null -> {
                    if (state.resolvingDns == null) {
                        state.resolvingDns = preset.name
                        dnsScope.launch {
                            val servers = resolveDnsAddress(preset.address)
                            state.resolvingDns = null
                            if (servers.isEmpty()) {
                                Toast.makeText(context, "Не получилось узнать адрес ${preset.name}, проверьте интернет", Toast.LENGTH_SHORT).show()
                            } else {
                                state.applyCustomDns(servers.joinToString(", "), preset.name)
                                state.showDnsSheet = false
                                restartBypassForDns(context)
                            }
                        }
                    }
                }
                else -> {
                    state.applyDnsMode(TunnelDnsMode.Custom)
                    state.showDnsSheet = false
                    if (customServer != null) restartBypassForDns(context)
                }
            }
        }
    )
}
