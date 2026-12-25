package com.rupleide.netfix.core.compat

import android.content.SharedPreferences

enum class TunnelDnsMode(val storageValue: String) {
    System("system"),
    Cloudflare("cloudflare"),
    Custom("custom");

    companion object {
        fun fromStorage(value: String?): TunnelDnsMode =
            entries.firstOrNull { it.storageValue == value } ?: System
    }
}

enum class CompatFeature(val storageKey: String, val sinceVersion: String, val onByDefault: Boolean = true) {
    AiAppsInBypass("compat_ai_apps_bypass", "1.0.5"),
    VideoFastFail("compat_video_fast_fail", "1.0.5"),
    YoutubeVideoStrategies("compat_youtube_video_strategies", "1.0.5"),
    CloudflareUnfreeze("compat_cf_unfreeze", "1.0.5"),
    SecureDns("compat_secure_dns", "1.0.5"),
    TgProxyWatchdog("compat_tg_proxy_watchdog", "1.0.5"),
    StreamProbe("compat_stream_probe", "1.0.5"),
    DiscordCombinedStrategy("compat_discord_combined_strategy", "1.0.5"),
    BatterySaver("compat_battery_saver", "1.0.5"),
    SmartTubeHosts("compat_smarttube_hosts", "1.0.5"),
    GeminiWithGoogleApp("compat_gemini_google_app", "1.0.5"),
    FreeProxyPort("compat_free_proxy_port", "1.0.5"),
    DiscordEchCheck("compat_discord_ech_check", "1.0.5"),
    EthernetScan("compat_ethernet_scan", "1.0.5"),
    ScanQuickFallback("compat_scan_quick_fallback", "1.0.5"),
    SystemTunnelDns("compat_system_tunnel_dns", "1.0.5"),
    DiscordOffOnTv("compat_discord_off_on_tv", "1.0.5"),
    TgProxyCfFront("compat_tg_proxy_cf_front", "1.0.6"),
    TgProxyDefaultDc("compat_tg_proxy_default_dc", "1.0.6"),
    TgProxyCfPlain("compat_tg_proxy_cf_plain", "1.0.6"),
    ScanSecureResolve("compat_scan_secure_resolve", "1.0.6"),
    TgProxyCfFirst("compat_tg_proxy_cf_first", "1.0.7"),
    TgProxyCfFailover("compat_tg_proxy_cf_failover", "1.0.7"),
    TunnelDnsForAi("compat_tunnel_dns_for_ai", "1.0.7"),
    VideoCascade("compat_video_cascade", "1.0.7"),
    VideoDeadNodeFastFail("compat_video_dead_node", "1.0.7"),
    VideoIpv6("compat_video_ipv6", "1.0.7"),
    VideoByteSplit("compat_video_byte_split", "1.0.7"),
    ReconnectButton("compat_reconnect_button", "1.0.7"),
    AccessibilityAutostart("compat_accessibility_autostart", "1.0.7"),
    ScanVideoFirst("compat_scan_video_first", "1.0.7"),
    VideoDirectFallback("compat_video_direct_fallback", "1.0.7"),
    VideoNoQuic("compat_video_no_quic", "1.0.7"),
    PlayerApiFallback("compat_player_api_fallback", "1.0.7"),
    DnsCatalogRemote("compat_dns_catalog_remote", "1.0.7", onByDefault = false),
    DnsAddressRefresh("compat_dns_address_refresh", "1.0.7"),
    ScanVideoFinalists("compat_scan_video_finalists", "1.0.7"),
    HonestAiCheck("compat_honest_ai_check", "1.0.7"),
    CommunityStrategies("compat_community_strategies", "1.0.7"),
    YtdlnisInBypass("compat_ytdlnis_bypass", "1.0.7"),
    NoDpiTubeOutsideVpn("compat_nodpitube_outside_vpn", "1.0.7"),
    CleanRestart("compat_clean_restart", "1.0.8"),
    RestartAfterNetworkLoss("compat_restart_after_network_loss", "1.0.8"),
    StrictPageCheck("compat_strict_page_check", "1.0.8"),
    VideoInCheck("compat_video_in_check", "1.0.8"),
    LiveVideoHosts("compat_live_video_hosts", "1.0.8"),
    FastScan("compat_fast_scan", "1.0.8"),
    StrategyPerOperator("compat_strategy_per_operator", "1.0.8"),
    QualityWatch("compat_quality_watch", "1.0.8"),
    UdpThroughStrategy("compat_udp_through_strategy", "1.0.8"),
    PlainStrategy("compat_plain_strategy", "1.0.8"),
    QuicByMeasure("compat_quic_by_measure", "1.0.8"),
    VideoGroupPick("compat_video_group_pick", "1.0.8"),
    MoreUserStrategies("compat_more_user_strategies", "1.0.8"),
    CoverAddresses("compat_cover_addresses", "1.0.8"),
    MoreVideoApps("compat_more_video_apps", "1.0.8"),
    SponsorBlockDirect("compat_sponsorblock_direct", "1.0.8"),
    SteadyNetwork("compat_steady_network", "1.0.8"),
    RestartOnMainNetwork("compat_restart_main_network", "1.0.8"),
    ScanSize("compat_scan_size", "1.0.8"),
    OwnMethodForVideo("compat_own_method_for_video", "1.0.8"),
    CalmCore("compat_calm_core", "1.0.8"),
    FreshStrategyList("compat_fresh_strategy_list", "1.0.8"),
    TgEarlyRetry("compat_tg_early_retry", "1.0.8"),
    TgFasterFallback("compat_tg_faster_fallback", "1.0.8"),
    MoreAiSites("compat_more_ai_sites", "1.0.8"),
    DnsBackupList("compat_dns_backup_list", "1.0.8"),
    AllExceptApps("compat_all_except_apps", "1.0.8"),
    SiteList("compat_site_list", "1.0.8"),
    MoreBypassApps("compat_more_bypass_apps", "1.0.8"),
    VideoGreeting("compat_video_greeting", "1.0.8"),
    VideoQueueChoice("compat_video_queue_choice", "1.0.8"),
    VideoSilentServers("compat_video_silent_servers", "1.0.8"),
    WarpForYoutube("compat_warp_for_youtube", "1.0.8");

    companion object {
        fun inVersion(version: String): List<CompatFeature> = entries.filter { it.sinceVersion == version }

        val versions: List<String> get() = entries.map { it.sinceVersion }.distinct().sortedWith(VersionOrder)
    }
}

object VersionOrder : Comparator<String> {
    override fun compare(a: String, b: String): Int {
        val left = a.split('.').map { it.toIntOrNull() ?: 0 }
        val right = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(left.size, right.size)) {
            val diff = left.getOrElse(i) { 0 }.compareTo(right.getOrElse(i) { 0 })
            if (diff != 0) return diff
        }
        return 0
    }
}

object CompatibilityManager {
    const val BASELINE_VERSION = "1.0.4"
    const val KEY_LAST_RUN_VERSION_CODE = "last_run_version_code"
    const val KEY_BEHAVIOR_VERSION = "compat_behavior_version"
    const val KEY_PROMPTED_UP_TO = "compat_prompted_up_to"
    const val KEY_TUNNEL_DNS_MODE = "compat_tunnel_dns_mode"
    const val KEY_TUNNEL_DNS_CUSTOM = "compat_tunnel_dns_custom"
    const val KEY_TUNNEL_DNS_NAME = "compat_tunnel_dns_name"
    val KEY_DISCORD_ECH_CHECK = CompatFeature.DiscordEchCheck.storageKey

    private const val KEY_LEGACY_PROFILE = "compat_profile"
    private const val LEGACY_PROFILE_OLD_BEHAVIOR = "legacy"
    private const val PROFILE_ERA_VERSION = "1.0.5"
    private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    private const val CLOUDFLARE_DNS = "1.1.1.1"
    private const val MAX_CUSTOM_DNS_SERVERS = 2
    private val dnsSeparators = Regex("[\\s,;]+")

    val latestVersion: String
        get() = CompatFeature.versions.lastOrNull() ?: BASELINE_VERSION

    val behaviorChoices: List<String>
        get() = (listOf(BASELINE_VERSION) + CompatFeature.versions).distinct().sortedWith(VersionOrder)

    fun behaviorVersion(prefs: SharedPreferences): String {
        prefs.getString(KEY_BEHAVIOR_VERSION, null)?.let { return it }
        return when (prefs.getString(KEY_LEGACY_PROFILE, null)) {
            null, LEGACY_PROFILE_OLD_BEHAVIOR -> BASELINE_VERSION
            else -> PROFILE_ERA_VERSION
        }
    }

    fun isLatestBehavior(prefs: SharedPreferences): Boolean =
        VersionOrder.compare(behaviorVersion(prefs), latestVersion) >= 0

    fun isCustomized(prefs: SharedPreferences): Boolean =
        CompatFeature.entries.any { prefs.contains(it.storageKey) && !(it == CompatFeature.WarpForYoutube && prefs.getBoolean(it.storageKey, false)) }

    fun setBehaviorVersion(prefs: SharedPreferences, version: String) {
        val tunnelDnsChoiceExists = VersionOrder.compare(CompatFeature.SystemTunnelDns.sinceVersion, version) <= 0
        val editor = prefs.edit()
            .putString(KEY_BEHAVIOR_VERSION, version)
            .remove(KEY_LEGACY_PROFILE)
        if (!tunnelDnsChoiceExists) editor.remove(KEY_TUNNEL_DNS_MODE)
        CompatFeature.entries.forEach { editor.remove(it.storageKey) }
        editor.apply()
    }

    fun enableEverythingNew(prefs: SharedPreferences) = setBehaviorVersion(prefs, latestVersion)

    fun featureEnabled(prefs: SharedPreferences, feature: CompatFeature): Boolean =
        if (prefs.contains(feature.storageKey)) {
            prefs.getBoolean(feature.storageKey, false)
        } else {
            enabledByVersion(prefs, feature)
        }

    fun availableInBehavior(prefs: SharedPreferences, feature: CompatFeature): Boolean =
        VersionOrder.compare(feature.sinceVersion, behaviorVersion(prefs)) <= 0

    private fun enabledByVersion(prefs: SharedPreferences, feature: CompatFeature): Boolean =
        feature.onByDefault && availableInBehavior(prefs, feature)

    fun setFeature(prefs: SharedPreferences, feature: CompatFeature, enabled: Boolean) {
        pinBehaviorVersion(prefs)
        if (enabled == enabledByVersion(prefs, feature)) {
            prefs.edit().remove(feature.storageKey).apply()
        } else {
            prefs.edit().putBoolean(feature.storageKey, enabled).apply()
        }
    }

    fun discordEchCheckEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.DiscordEchCheck)

    fun setDiscordEchCheck(prefs: SharedPreferences, enabled: Boolean) =
        setFeature(prefs, CompatFeature.DiscordEchCheck, enabled)

    fun cloudflareUnfreezeEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.CloudflareUnfreeze)

    fun freeProxyPortEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.FreeProxyPort)

    fun tgProxyWatchdogEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgProxyWatchdog)

    fun tgProxyCfFrontEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgProxyCfFront)

    fun tgProxyDefaultDcEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgProxyDefaultDc)

    fun tgProxyCfPlainEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgProxyCfPlain)

    fun tgProxyCfFirstEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgProxyCfFirst)

    fun tgProxyCfFailoverEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgProxyCfFailover)

    fun tunnelDnsForAiEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TunnelDnsForAi)

    fun videoCascadeEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoCascade)

    fun videoByteSplitEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoByteSplit)

    fun reconnectButtonEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.ReconnectButton)

    fun accessibilityAutostartEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.AccessibilityAutostart)

    fun scanVideoFirstEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.ScanVideoFirst)

    fun videoDirectFallbackEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoDirectFallback)

    fun videoNoQuicEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoNoQuic)

    fun playerApiFallbackEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.PlayerApiFallback)

    fun dnsCatalogRemoteEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.DnsCatalogRemote)

    fun dnsAddressRefreshEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.DnsAddressRefresh)

    fun scanVideoFinalistsEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.ScanVideoFinalists)

    fun honestAiCheckEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.HonestAiCheck)

    fun ytdlnisInBypassEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.YtdlnisInBypass)

    fun communityStrategiesEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.CommunityStrategies)

    fun videoDeadNodeFastFailEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoDeadNodeFastFail)

    fun videoIpv6Enabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoIpv6)

    fun scanSecureResolveEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.ScanSecureResolve)

    fun ethernetScanEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.EthernetScan)

    fun streamProbeEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.StreamProbe)

    fun smartTubeHostsEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.SmartTubeHosts)

    fun discordCombinedStrategyEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.DiscordCombinedStrategy)

    fun scanQuickFallbackEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.ScanQuickFallback)

    fun discordOffOnTvEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.DiscordOffOnTv)

    fun secureDnsEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.SecureDns)

    fun aiAppsInBypassEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.AiAppsInBypass)

    fun batterySaverEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.BatterySaver)

    fun youtubeVideoStrategiesEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.YoutubeVideoStrategies)

    fun videoFastFailEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoFastFail)

    fun cleanRestartEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.CleanRestart)

    fun restartAfterNetworkLossEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.RestartAfterNetworkLoss)

    fun strictPageCheckEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.StrictPageCheck)

    fun videoInCheckEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoInCheck)

    fun liveVideoHostsEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.LiveVideoHosts)

    fun fastScanEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.FastScan)

    fun strategyPerOperatorEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.StrategyPerOperator)

    fun qualityWatchEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.QualityWatch)

    fun udpThroughStrategyEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.UdpThroughStrategy)

    fun plainStrategyEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.PlainStrategy)

    fun quicByMeasureEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.QuicByMeasure)

    fun videoGroupPickEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoGroupPick)

    fun moreUserStrategiesEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.MoreUserStrategies)

    fun coverAddressesEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.CoverAddresses)

    fun moreVideoAppsEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.MoreVideoApps)

    fun sponsorBlockDirectEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.SponsorBlockDirect)

    fun steadyNetworkEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.SteadyNetwork)

    fun restartOnMainNetworkEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.RestartOnMainNetwork)

    fun scanSizeEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.ScanSize)

    fun ownMethodForVideoEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.OwnMethodForVideo)

    fun videoSilentServersEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoSilentServers)

    fun warpForYoutubeEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.WarpForYoutube)

    fun calmCoreEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.CalmCore)

    fun freshStrategyListEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.FreshStrategyList)

    fun tgEarlyRetryEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgEarlyRetry)

    fun tgFasterFallbackEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.TgFasterFallback)

    fun moreAiSitesEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.MoreAiSites)

    fun dnsBackupListEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.DnsBackupList)

    fun allExceptAppsEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.AllExceptApps)

    fun siteListEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.SiteList)

    fun moreBypassAppsEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.MoreBypassApps)

    fun videoGreetingEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoGreeting)

    fun videoQueueChoiceEnabled(prefs: SharedPreferences): Boolean =
        featureEnabled(prefs, CompatFeature.VideoQueueChoice)

    const val GEMINI_PACKAGE = "com.google.android.apps.bard"
    const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"

    fun vpnAppsFor(prefs: SharedPreferences, selected: Set<String>): Set<String> {
        val withGoogle = if (GEMINI_PACKAGE in selected && featureEnabled(prefs, CompatFeature.GeminiWithGoogleApp)) selected + GOOGLE_APP_PACKAGE else selected
        return withGoogle - vpnExcludedApps(prefs)
    }

    fun vpnExcludedApps(prefs: SharedPreferences): Set<String> =
        if (featureEnabled(prefs, CompatFeature.NoDpiTubeOutsideVpn)) NODPITUBE_PACKAGES else emptySet()

    val NODPITUBE_PACKAGES = setOf("com.youtube.commensal", "com.youtube.commensal.beta")

    fun adoptLatestForFreshInstall(prefs: SharedPreferences) {
        if (prefs.contains(KEY_BEHAVIOR_VERSION) || prefs.contains(KEY_LEGACY_PROFILE)) return
        prefs.edit()
            .putString(KEY_BEHAVIOR_VERSION, latestVersion)
            .putString(KEY_PROMPTED_UP_TO, latestVersion)
            .apply()
    }

    fun shouldPromptAfterUpdate(prefs: SharedPreferences, currentVersionCode: Int): Boolean {
        if (prefs.getInt(KEY_LAST_RUN_VERSION_CODE, 0) >= currentVersionCode) return false
        if (!prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)) return false
        val alreadyAsked = prefs.getString(KEY_PROMPTED_UP_TO, null) ?: legacyPromptedUpTo(prefs)
        val newestKnown = listOfNotNull(behaviorVersion(prefs), alreadyAsked).maxWith(VersionOrder)
        return VersionOrder.compare(latestVersion, newestKnown) > 0
    }

    fun markPromptShown(prefs: SharedPreferences, versionCode: Int) {
        pinBehaviorVersion(prefs)
        prefs.edit()
            .putInt(KEY_LAST_RUN_VERSION_CODE, versionCode)
            .putString(KEY_PROMPTED_UP_TO, latestVersion)
            .apply()
    }

    fun markVersionSeen(prefs: SharedPreferences, versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_RUN_VERSION_CODE, versionCode).apply()
    }

    private fun legacyPromptedUpTo(prefs: SharedPreferences): String? =
        if (prefs.contains(KEY_LEGACY_PROFILE)) PROFILE_ERA_VERSION else null

    private fun pinBehaviorVersion(prefs: SharedPreferences) {
        if (prefs.contains(KEY_BEHAVIOR_VERSION)) return
        prefs.edit()
            .putString(KEY_BEHAVIOR_VERSION, behaviorVersion(prefs))
            .remove(KEY_LEGACY_PROFILE)
            .apply()
    }

    fun tunnelDnsMode(prefs: SharedPreferences): TunnelDnsMode {
        prefs.getString(KEY_TUNNEL_DNS_MODE, null)?.let { return TunnelDnsMode.fromStorage(it) }
        return if (featureEnabled(prefs, CompatFeature.SystemTunnelDns)) TunnelDnsMode.System else TunnelDnsMode.Cloudflare
    }

    fun customTunnelDns(prefs: SharedPreferences): String =
        prefs.getString(KEY_TUNNEL_DNS_CUSTOM, "").orEmpty()

    private fun tunnelDnsModeByVersion(prefs: SharedPreferences): TunnelDnsMode =
        if (featureEnabled(prefs, CompatFeature.SystemTunnelDns)) TunnelDnsMode.System else TunnelDnsMode.Cloudflare

    fun setTunnelDnsMode(prefs: SharedPreferences, mode: TunnelDnsMode) {
        pinBehaviorVersion(prefs)
        if (mode != TunnelDnsMode.Custom && mode == tunnelDnsModeByVersion(prefs)) {
            prefs.edit().remove(KEY_TUNNEL_DNS_MODE).apply()
        } else {
            prefs.edit().putString(KEY_TUNNEL_DNS_MODE, mode.storageValue).apply()
        }
    }

    fun setCustomTunnelDns(prefs: SharedPreferences, raw: String, name: String? = null): Boolean {
        val servers = parseDnsServers(raw)
        if (servers.isEmpty()) return false
        pinBehaviorVersion(prefs)
        val editor = prefs.edit()
            .putString(KEY_TUNNEL_DNS_CUSTOM, servers.joinToString(", "))
            .putString(KEY_TUNNEL_DNS_MODE, TunnelDnsMode.Custom.storageValue)
        if (name != null) editor.putString(KEY_TUNNEL_DNS_NAME, name) else editor.remove(KEY_TUNNEL_DNS_NAME)
        editor.apply()
        return true
    }

    fun customTunnelDnsName(prefs: SharedPreferences): String? =
        prefs.getString(KEY_TUNNEL_DNS_NAME, null)?.takeIf { it.isNotBlank() }

    fun tunnelDnsServers(prefs: SharedPreferences, privateDnsConfigured: Boolean): List<String> {
        if (privateDnsConfigured) return emptyList()
        return when (tunnelDnsMode(prefs)) {
            TunnelDnsMode.System -> emptyList()
            TunnelDnsMode.Cloudflare -> listOf(CLOUDFLARE_DNS)
            TunnelDnsMode.Custom -> parseDnsServers(customTunnelDns(prefs))
        }
    }

    fun parseDnsServers(raw: String): List<String> =
        raw.split(dnsSeparators)
            .filter { it.isNotEmpty() && isIpLiteral(it) }
            .distinct()
            .take(MAX_CUSTOM_DNS_SERVERS)

    fun isIpLiteral(value: String): Boolean =
        if (value.contains(':')) isIpv6Literal(value) else isIpv4Literal(value)

    private fun isIpv4Literal(value: String): Boolean {
        val octets = value.split('.')
        if (octets.size != 4) return false
        return octets.all { octet ->
            octet.isNotEmpty() && octet.length <= 3 && octet.all { it.isDigit() } && octet.toInt() in 0..255
        }
    }

    private fun isIpv6Literal(value: String): Boolean {
        if (value.count { it == ':' } < 2 || value.contains(":::")) return false
        val compressedParts = value.split("::")
        if (compressedParts.size > 2) return false
        val isCompressed = compressedParts.size == 2
        val groups = compressedParts
            .flatMap { part -> if (part.isEmpty()) emptyList() else part.split(':') }
            .toMutableList()
        var groupCount = groups.size
        val lastGroup = groups.lastOrNull()
        if (lastGroup != null && lastGroup.contains('.')) {
            if (!isIpv4Literal(lastGroup)) return false
            groups.removeAt(groups.lastIndex)
            groupCount += 1
        }
        val groupsAreHex = groups.all { group ->
            group.isNotEmpty() && group.length <= 4 && group.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' }
        }
        if (!groupsAreHex) return false
        return if (isCompressed) groupCount < 8 else groupCount == 8
    }
}
