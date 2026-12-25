package com.rupleide.netfix.core.debug

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.rupleide.netfix.BuildConfig
import com.rupleide.netfix.core.dpibypass.appListMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppDebugManager {
    private const val MAX_LOGS = 20_000
    private val logs = ArrayDeque<String>()
    private val dateFormat = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    private val fileDateFormat = SimpleDateFormat("dd.MM HH:mm:ss.SSS", Locale.US)
    @Volatile
    private var isEnabled = false
    private var settingsListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null
    private var screensWatched = false
    private const val MAX_SETTING_LENGTH = 200
    private var networkCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private var statsSampler: Thread? = null
    private const val STATS_INTERVAL_MS = 10_000L
    const val CORE_LOG_PREFIX = "Ядро TG:"
    const val CORE_PROBLEM_MARK = "Ядро TG: ⚠"
    private const val CORE_LOG_POLL_MS = 1_000L
    private const val POWER_POLL_MS = 60_000L
    private val coreProblemPrefixes = listOf("[WARN] ", "[ERROR] ")
    private const val CORE_DEBUG_PREFIX = "[DEBUG] "
    private var coreLogPoller: Thread? = null
    private var powerReceiver: android.content.BroadcastReceiver? = null

    private const val EMPTY_CONNECT_REPORT_MS = 60_000L
    private val sessionNumber = Regex("Сеанс #(\\d+) ")
    private var emptyConnects = 0
    private var emptyConnectsReportedAt = 0L

    fun withoutEmptyConnects(lines: List<String>): Pair<List<String>, Int> {
        val empty = lines.filter { it.contains("закрыл до рукопожатия: early eof") }
            .mapNotNull { sessionNumber.find(it)?.groupValues?.get(1) }
            .toSet()
        if (empty.isEmpty()) return lines to 0
        return lines.filterNot { sessionNumber.find(it)?.groupValues?.get(1) in empty } to empty.size
    }

    private fun recordCoreLines() {
        val (lines, skipped) = withoutEmptyConnects(coreLogLines())
        lines.forEach { log(it) }
        emptyConnects += skipped
        val now = System.currentTimeMillis()
        if (emptyConnects > 0 && now - emptyConnectsReportedAt >= EMPTY_CONNECT_REPORT_MS) {
            log("$CORE_LOG_PREFIX пустых подключений: $emptyConnects. Так выглядит и проверка порта самим NetFix")
            emptyConnects = 0
            emptyConnectsReportedAt = now
        }
    }

    private fun coreLogLines(): List<String> {
        val raw = try {
            com.rupleide.netfix.core.tgproxy.NativeProxy.takeLogs()
        } catch (_: Throwable) {
            null
        } ?: return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .map { line ->
                val problemPrefix = coreProblemPrefixes.firstOrNull { line.startsWith(it) }
                when {
                    problemPrefix != null -> "$CORE_PROBLEM_MARK ${line.removePrefix(problemPrefix).trim()}"
                    else -> "$CORE_LOG_PREFIX ${line.removePrefix(CORE_DEBUG_PREFIX).trim()}"
                }
            }
            .toList()
    }

    private fun describePower(appContext: Context): String {
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
        val parts = mutableListOf<String>()
        parts += "без оптимизации батареи=${powerManager.isIgnoringBatteryOptimizations(appContext.packageName)}"
        parts += "экономия заряда=${powerManager.isPowerSaveMode}"
        parts += "сон Doze=${powerManager.isDeviceIdleMode}"
        parts += "экран=${if (powerManager.isInteractive) "включён" else "выключен"}"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            parts += "фон ограничен=${activityManager.isBackgroundRestricted}"
            val usageStats = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
            parts += "группа ожидания=${usageStats.appStandbyBucket}"
        }
        return parts.joinToString(", ")
    }

    private fun describeTelegramClients(appContext: Context): String {
        return describeInstalled(appContext, com.rupleide.netfix.core.help.HelpReport.telegramPackages)
    }

    private fun describeInstalled(appContext: Context, packages: Collection<String>): String {
        val installed = packages.mapNotNull { packageName ->
            try {
                val info = appContext.packageManager.getPackageInfo(packageName, 0)
                "$packageName ${info.versionName}"
            } catch (_: Exception) {
                null
            }
        }
        return if (installed.isEmpty()) "не найдены" else installed.joinToString(", ")
    }

    private fun startPowerRecording(appContext: Context) {
        log("Питание: ${describePower(appContext)}")
        log("Клиенты Telegram: ${describeTelegramClients(appContext)}")
        log("${YoutubeTrace.PREFIX} установлены ${describeInstalled(appContext, com.rupleide.netfix.core.YoutubeClient.knownClients)}")
        if (powerReceiver != null) return
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                log("Питание изменилось (${intent.action?.substringAfterLast('.')}): ${describePower(appContext)}")
            }
        }
        val filter = IntentFilter().apply {
            addAction(android.os.PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(android.os.PowerManager.ACTION_DEVICE_IDLE_MODE_CHANGED)
        }
        try {
            appContext.registerReceiver(receiver, filter)
            powerReceiver = receiver
        } catch (_: Exception) {
        }
    }

    fun i(tag: String, msg: String) {
        log("$tag: $msg")
        android.util.Log.i(tag, msg)
    }

    fun d(tag: String, msg: String) {
        log("$tag: $msg")
        android.util.Log.d(tag, msg)
    }

    fun w(tag: String, msg: String) {
        log("$tag: $msg")
        android.util.Log.w(tag, msg)
    }

    fun w(tag: String, msg: String, tr: Throwable) {
        log("$tag: $msg\n${android.util.Log.getStackTraceString(tr)}")
        android.util.Log.w(tag, msg, tr)
    }

    fun e(tag: String, msg: String) {
        log("$tag: $msg")
        android.util.Log.e(tag, msg)
    }

    fun e(tag: String, msg: String, tr: Throwable) {
        log("$tag: $msg\n${android.util.Log.getStackTraceString(tr)}")
        android.util.Log.e(tag, msg, tr)
    }

    fun init(context: Context) {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        isEnabled = alwaysOn || prefs.getBoolean("debug_log_enabled", false)
        if (!isEnabled) return
        startBackgroundRecording(context.applicationContext)
        ExitReasons.last(context)?.let { log("Прошлый раз NetFix закрылся: $it") }
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        if (alwaysOn) return
        isEnabled = enabled
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("debug_log_enabled", enabled).apply()
        if (!enabled) {
            stopBackgroundRecording(context.applicationContext)
            synchronized(logs) {
                logs.clear()
            }
            Journal.clear(context)
        } else {
            log("Отладка включена")
            startBackgroundRecording(context.applicationContext)
        }
    }

    private fun describeNetwork(capabilities: android.net.NetworkCapabilities?): String {
        if (capabilities == null) return "нет сети"
        val transport = when {
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "мобильная"
            capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "другая"
        }
        val validated = capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val internet = capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        return "$transport, интернет=$internet, проверена=$validated"
    }

    private fun describeSetting(key: String, value: Any?): String = when {
        key.contains("secret", ignoreCase = true) -> "(скрыто)"
        value is Set<*> -> "${value.size} шт."
        else -> value.toString().replace('\n', ' ').take(MAX_SETTING_LENGTH)
    }

    private fun startSettingsRecording(appContext: Context) {
        if (settingsListener != null) return
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { prefs, key ->
            log(if (key == null) "Настройки очищены" else "Настройка $key: ${if (prefs.contains(key)) describeSetting(key, prefs.all[key]) else "удалена"}")
        }
        appContext.getSharedPreferences(appContext.packageName + "_preferences", Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(listener)
        settingsListener = listener
    }

    private fun startScreenRecording(appContext: Context) {
        if (screensWatched) return
        val application = appContext as? android.app.Application ?: return
        screensWatched = true
        application.registerActivityLifecycleCallbacks(object : android.app.Application.ActivityLifecycleCallbacks {
            private var shown = 0

            override fun onActivityStarted(activity: android.app.Activity) {
                shown += 1
                if (shown == 1) log("NetFix открыт на экране")
            }

            override fun onActivityStopped(activity: android.app.Activity) {
                shown -= 1
                if (shown == 0) log("NetFix свёрнут")
            }

            override fun onActivityCreated(activity: android.app.Activity, state: android.os.Bundle?) = Unit
            override fun onActivityResumed(activity: android.app.Activity) = Unit
            override fun onActivityPaused(activity: android.app.Activity) = Unit
            override fun onActivitySaveInstanceState(activity: android.app.Activity, state: android.os.Bundle) = Unit
            override fun onActivityDestroyed(activity: android.app.Activity) = Unit
        })
        application.registerComponentCallbacks(object : android.content.ComponentCallbacks2 {
            override fun onTrimMemory(level: Int) = log("Android просит освободить память, уровень $level")
            override fun onConfigurationChanged(config: android.content.res.Configuration) = Unit
            override fun onLowMemory() = log("На телефоне заканчивается память")
        })
    }

    private fun describeDns(properties: android.net.LinkProperties): String {
        val servers = properties.dnsServers.joinToString { it.hostAddress.orEmpty() }.ifEmpty { "нет" }
        val privateDns = when {
            android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.P -> "неизвестно"
            !properties.isPrivateDnsActive -> "выключен"
            else -> properties.privateDnsServerName ?: "автоматически"
        }
        return "${properties.interfaceName}, DNS $servers, частный DNS $privateDns"
    }

    private fun startBackgroundRecording(appContext: Context) {
        Journal.start(appContext)
        startSettingsRecording(appContext)
        startScreenRecording(appContext)
        if (networkCallback == null) {
            val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val callback = object : android.net.ConnectivityManager.NetworkCallback() {
                private var lastSummary = ""
                private var lastDns = ""

                override fun onCapabilitiesChanged(network: android.net.Network, capabilities: android.net.NetworkCapabilities) {
                    val summary = describeNetwork(capabilities)
                    if (summary == lastSummary) return
                    lastSummary = summary
                    log("Сеть по умолчанию: $summary")
                }

                override fun onLinkPropertiesChanged(network: android.net.Network, properties: android.net.LinkProperties) {
                    val summary = describeDns(properties)
                    if (summary == lastDns) return
                    lastDns = summary
                    log("Подключение: $summary")
                }

                override fun onLost(network: android.net.Network) {
                    lastSummary = ""
                    lastDns = ""
                    log("Сеть по умолчанию потеряна")
                }
            }
            try {
                connectivityManager.registerDefaultNetworkCallback(callback)
                networkCallback = callback
            } catch (_: Exception) {
            }
        }
        if (statsSampler == null) {
            val sampler = Thread {
                var lastStats = ""
                while (!Thread.currentThread().isInterrupted) {
                    try {
                        Thread.sleep(STATS_INTERVAL_MS)
                    } catch (_: InterruptedException) {
                        break
                    }
                    if (!com.rupleide.netfix.core.tgproxy.TgProxyController.isRunning) continue
                    val stats = try {
                        com.rupleide.netfix.core.tgproxy.NativeProxy.getStats() ?: continue
                    } catch (_: Throwable) {
                        continue
                    }
                    if (stats != lastStats) {
                        lastStats = stats
                        log("Статистика ядра TG: $stats")
                    }
                }
            }
            sampler.isDaemon = true
            sampler.name = "netfix-debug-sampler"
            sampler.start()
            statsSampler = sampler
        }
        if (coreLogPoller == null) {
            val poller = Thread {
                var lastPower = ""
                var lastPowerCheck = 0L
                while (!Thread.currentThread().isInterrupted) {
                    try {
                        Thread.sleep(CORE_LOG_POLL_MS)
                    } catch (_: InterruptedException) {
                        break
                    }
                    recordCoreLines()
                    val now = System.currentTimeMillis()
                    if (now - lastPowerCheck >= POWER_POLL_MS) {
                        lastPowerCheck = now
                        val power = try {
                            describePower(appContext)
                        } catch (_: Throwable) {
                            ""
                        }
                        if (power.isNotEmpty() && power != lastPower) {
                            if (lastPower.isNotEmpty()) log("Питание: $power")
                            lastPower = power
                        }
                    }
                }
            }
            poller.isDaemon = true
            poller.name = "netfix-core-log"
            poller.start()
            coreLogPoller = poller
        }
        startPowerRecording(appContext)
        YoutubeTrace.recordingStarted()
    }

    private fun stopBackgroundRecording(appContext: Context) {
        YoutubeTrace.recordingStopped()
        settingsListener?.let {
            appContext.getSharedPreferences(appContext.packageName + "_preferences", Context.MODE_PRIVATE)
                .unregisterOnSharedPreferenceChangeListener(it)
        }
        settingsListener = null
        networkCallback?.let {
            val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            try {
                connectivityManager.unregisterNetworkCallback(it)
            } catch (_: Exception) {
            }
        }
        networkCallback = null
        statsSampler?.interrupt()
        statsSampler = null
        coreLogPoller?.interrupt()
        coreLogPoller = null
        powerReceiver?.let {
            try {
                appContext.unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        powerReceiver = null
    }

    val alwaysOn: Boolean get() = BuildConfig.DEBUG || com.rupleide.netfix.core.beta.BetaExpiry.isBetaBuild

    fun isLoggingEnabled(): Boolean = isEnabled

    fun log(message: String) {
        if (!isEnabled) return
        val now = Date()
        synchronized(logs) {
            if (logs.size >= MAX_LOGS) {
                logs.removeFirst()
            }
            logs.addLast("[${dateFormat.format(now)}] $message")
            Journal.add("[${fileDateFormat.format(now)}] $message")
            loggedTotal += 1
        }
    }

    @Volatile
    var loggedTotal = 0L
        private set

    fun logsSince(mark: Long): List<String> = synchronized(logs) {
        val count = (loggedTotal - mark).coerceIn(0L, logs.size.toLong()).toInt()
        logs.takeLast(count)
    }

    fun getLogs(): List<String> {
        return synchronized(logs) {
            logs.toList().reversed()
        }
    }

    fun clear(context: Context) {
        synchronized(logs) {
            logs.clear()
        }
        Journal.clear(context)
        CrashLog.clear(context)
    }

    fun generateSystemInfoDump(context: Context, includeSelectedApps: Boolean = true): String {
        val sb = java.lang.StringBuilder()
        sb.append("=== NetFix Mobile System Info ===\n")
        sb.append("Устройство: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (API ${android.os.Build.VERSION.SDK_INT})\n")
        try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            val versionName = packageInfo.versionName
            val versionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            sb.append("Версия приложения: $versionName (код $versionCode)\n")
        } catch (_: Exception) {
            sb.append("Версия приложения: ошибка\n")
        }
        try {
            val memoryInfo = android.app.ActivityManager.MemoryInfo()
            val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            activityManager.getMemoryInfo(memoryInfo)
            val freeMem = memoryInfo.availMem / 1048576L
            val totalMem = memoryInfo.totalMem / 1048576L
            sb.append("Память: $freeMem МБ свободно из $totalMem МБ\n")
        } catch (_: Exception) {
            sb.append("Память: ошибка\n")
        }
        try {
            val batteryStatus: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = batteryStatus?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            val pct = if (level >= 0 && scale > 0) (level * 100 / scale) else -1
            val status = batteryStatus?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || 
                             status == android.os.BatteryManager.BATTERY_STATUS_FULL
            sb.append("Батарея: $pct% (${if (isCharging) "заряжается" else "разряжается"})\n")
        } catch (e: Exception) {
            sb.append("Батарея: неизвестно\n")
        }
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val activeNetwork = cm.activeNetwork
            val capabilities = cm.getNetworkCapabilities(activeNetwork)
            val networkType = when {
                capabilities == null -> "Нет сети"
                capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Мобильная сеть"
                capabilities.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Другая"
            }
            sb.append("Тип сети: $networkType\n")
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as android.telephony.TelephonyManager
            val operatorName = tm.networkOperatorName
            if (!operatorName.isNullOrEmpty()) {
                sb.append("Оператор сотовой связи: $operatorName\n")
            }
            val linkProperties = cm.getLinkProperties(activeNetwork)
            val dnsList = linkProperties?.dnsServers?.map { it.hostAddress } ?: emptyList()
            if (dnsList.isNotEmpty()) {
                sb.append("Системные DNS: ${dnsList.joinToString(", ")}\n")
            }
        } catch (e: Exception) {
            sb.append("Сеть: ошибка определения\n")
        }
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val vpnNetworkCount = cm.allNetworks.count { network ->
                cm.getNetworkCapabilities(network)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
            }
            val ownVpnNetworkCount = if (com.rupleide.netfix.core.dpibypass.ByeDpiVpnService.isConnected) 1 else 0
            val otherVpnActive = vpnNetworkCount > ownVpnNetworkCount
            sb.append("Активен другой VPN в системе: ${if (otherVpnActive) "Да" else "Нет"}\n")
        } catch (e: Exception) {
            sb.append("Проверка других VPN: ошибка\n")
        }
        try {
            val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
            val serviceEnabled = prefs.getBoolean("service_enabled", false)
            val wantsYoutube = prefs.getBoolean("wants_youtube_bypass", true)
            val wantsTelegram = prefs.getBoolean("telegram_proxy_enabled_by_user", true)
            sb.append("Служба NetFix включена: ${if (serviceEnabled) "Да" else "Нет"}\n")
            sb.append("Обход YouTube включен: ${if (wantsYoutube) "Да" else "Нет"}\n")
            sb.append("Фикс Telegram включен: ${if (wantsTelegram) "Да" else "Нет"}\n")
            if (wantsYoutube) {
                val manualMode = prefs.getBoolean("strategy_manual_mode", false)
                val byedpiArgs = prefs.getString("byedpi_cmd_args", "")
                sb.append("Режим YouTube: ${if (manualMode) "Вручную" else "Авто"}\n")
                sb.append("Аргументы ByeDpi: \"$byedpiArgs\"\n")
                val appListMode = prefs.appListMode()
                val modeText = when (appListMode) {
                    com.rupleide.netfix.core.dpibypass.AppListMode.AllTraffic -> "все приложения"
                    com.rupleide.netfix.core.dpibypass.AppListMode.AllExceptSelected -> "все, кроме выбранных"
                    com.rupleide.netfix.core.dpibypass.AppListMode.SelectedAppsOnly -> "только выбранные"
                }
                sb.append("Обход приложений: $modeText\n")
                val allowedApps = prefs.getStringSet("selected_apps", null)
                if (allowedApps != null && appListMode == com.rupleide.netfix.core.dpibypass.AppListMode.SelectedAppsOnly) {
                    sb.append("Выбранные приложения для VPN (${allowedApps.size})")
                    if (includeSelectedApps) sb.append(": ${allowedApps.joinToString(", ")}")
                    sb.append('\n')
                }
            }
            val compatEnabled = com.rupleide.netfix.core.compat.CompatFeature.entries
                .filter { com.rupleide.netfix.core.compat.CompatibilityManager.featureEnabled(prefs, it) }
            sb.append("Работа сети: как в v${com.rupleide.netfix.core.compat.CompatibilityManager.behaviorVersion(prefs)}")
            if (com.rupleide.netfix.core.compat.CompatibilityManager.isCustomized(prefs)) sb.append(" (тонкая настройка)")
            sb.append(", новые функции: ${if (compatEnabled.isEmpty()) "выключены" else "${compatEnabled.size} из ${com.rupleide.netfix.core.compat.CompatFeature.entries.size}"}\n")
            if (wantsTelegram) {
                val port = com.rupleide.netfix.core.tgproxy.TgProxyController.getPort(context)
                val cfEnabled = com.rupleide.netfix.core.tgproxy.TgProxyController.isCfEnabled(context)
                val cfPriority = com.rupleide.netfix.core.tgproxy.TgProxyController.isCfPriority(context)
                var isPortOpen = false
                val portCheck = Thread {
                    isPortOpen = com.rupleide.netfix.core.tgproxy.TgProxyController.isPortOpen(
                        com.rupleide.netfix.core.tgproxy.TgProxyController.DEFAULT_BIND_IP,
                        port,
                        300
                    )
                }
                portCheck.start()
                portCheck.join(600)
                val proxyRunning = com.rupleide.netfix.core.tgproxy.TgProxyController.isRunning
                sb.append("Порт TG-прокси: $port (CF туннелирование: $cfEnabled, Приоритет CF: $cfPriority, Прокси запущен: $proxyRunning, Открыт: $isPortOpen)\n")
            }
        } catch (e: Exception) {
            sb.append("Настройки: ошибка чтения\n")
        }
        sb.append("=================================\n")
        return sb.toString()
    }
}
