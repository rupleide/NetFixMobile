package com.rupleide.netfix.core.debug

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import androidx.core.content.FileProvider
import com.rupleide.netfix.BuildConfig
import com.rupleide.netfix.core.compat.CompatFeature
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.dpibypass.BypassStopLog
import com.rupleide.netfix.core.dpibypass.ByeDpiProxy
import com.rupleide.netfix.core.dpibypass.ByeDpiVpnService
import com.rupleide.netfix.core.dpibypass.NetworkKind
import com.rupleide.netfix.core.dpibypass.ProxyPortResolver
import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import com.rupleide.netfix.core.dpibypass.StreamChunkProbe
import com.rupleide.netfix.core.dpibypass.StreamProbeResult
import com.rupleide.netfix.core.dpibypass.getPreferences
import com.rupleide.netfix.core.tgproxy.NativeProxy
import com.rupleide.netfix.core.tgproxy.TgProxyController
import java.io.File
import java.net.InetSocketAddress
import java.net.Proxy

object DiagnosticReport {
    const val FILE_NAME = "NetFix_Diagnostic_Report.txt"
    private const val MAX_FREQUENT_ERRORS = 15
    private const val MAX_JOURNAL_LINES = 1_500
    private const val MAX_PREVIOUS_LINES = 800
    private const val PREVIOUS_LINES_TO_READ = 20_000
    private const val EXACT_LINES = 150
    private const val MAX_EXITS = 5
    private const val MAX_SCAN_ROWS = 5
    private const val PORT_PROBE_TIMEOUT_MS = 300
    private val extraPorts = listOf(1082)
    private val errorMarkers = listOf("Exception", "Error", "ERROR", "Ошибка", "Не удалось", "failed", "Failed", "code -")

    private const val VIDEO_PROBE_TIMEOUT_MS = 6_000
    private const val VIDEO_PROBE_BUDGET_MS = 20_000L

    fun build(context: Context, helpSection: String? = null, probeVideo: Boolean = false): String {
        val prefs = context.getPreferences()
        val sb = StringBuilder()
        val compactor = ReportCompactor()
        sb.append("=== NetFix Mobile: диагностический отчёт ===\n")
        sb.append("Версия: ${BuildConfig.VERSION_NAME} (код ${BuildConfig.VERSION_CODE})\n\n")

        if (helpSection != null) {
            sb.append("--- Помощник ---\n")
            sb.append(helpSection)
            sb.append('\n')
        }

        sb.append(AppDebugManager.generateSystemInfoDump(context, includeSelectedApps = true))
        sb.append('\n')

        sb.append("--- Сеть ---\n")
        appendNetwork(context, sb)

        sb.append("\n--- Туннель и порты ---\n")
        sb.append("VPN-туннель NetFix: ${if (ByeDpiVpnService.isConnected) "активен" else "не активен"}\n")
        val ports = listOf(ProxyPortResolver.DEFAULT_PROXY_PORT) + extraPorts + TgProxyController.getPort(context)
        ports.distinct().forEach { port ->
            val listening = TgProxyController.isPortOpen(TgProxyController.DEFAULT_BIND_IP, port, PORT_PROBE_TIMEOUT_MS)
            sb.append("Порт $port: ${if (listening) "слушает" else "свободен"}\n")
        }
        sb.append("Ядро обхода занято: ${ByeDpiProxy.currentHolder() ?: "нет"}\n")
        ByeDpiProxy.lastArgs?.let { sb.append("Последняя команда ядра: ${it.joinToString(" ")}\n") }
        if (com.rupleide.netfix.core.dpibypass.PlainStrategy.active(prefs)) sb.append("Только мой способ: включён\n")
        sb.append("QUIC в этой сети: ${com.rupleide.netfix.core.dpibypass.QuicChoice.current(context)?.text ?: "не проверялся"}\n")
        com.rupleide.netfix.core.dpibypass.VideoGroupPick.current(context)?.let { sb.append("Приём для видео: $it\n") }
        val stops = BypassStopLog.entries(context)
        sb.append("Последние остановки обхода: ${if (stops.isEmpty()) "нет записей" else ""}\n")
        stops.forEach { sb.append("  $it\n") }
        sb.append("TG-ядро: ")
        if (TgProxyController.isRunning) {
            sb.append(runCatching { NativeProxy.getStats() }.getOrNull() ?: "статистика недоступна")
        } else {
            sb.append("не запущено")
        }
        sb.append('\n')

        if (probeVideo) {
            sb.append("\n--- Видео YouTube сейчас ---\n")
            appendVideoProbe(context, sb)
        }

        sb.append("\n--- Совместимость ---\n")
        sb.append("Сеть как в: v${CompatibilityManager.behaviorVersion(prefs)}${if (CompatibilityManager.isCustomized(prefs)) " (тонкая настройка)" else ""}\n")
        sb.append("DNS в туннеле: ${CompatibilityManager.tunnelDnsMode(prefs).storageValue}\n")
        val switchedOff = CompatFeature.entries.filterNot { CompatibilityManager.featureEnabled(prefs, it) }
        sb.append("Включено функций: ${CompatFeature.entries.size - switchedOff.size} из ${CompatFeature.entries.size}\n")
        if (switchedOff.isNotEmpty()) sb.append("Выключены: ${switchedOff.joinToString { "${it.name} (с v${it.sinceVersion})" }}\n")

        com.rupleide.netfix.core.dpibypass.BreakThrough.report(context)?.let { sb.append("\n--- Пробить YouTube ---\n$it\n") }

        com.rupleide.netfix.core.dpibypass.WarpBackup.reportText(context)?.let { sb.append("\n--- YouTube через Cloudflare ---\n$it\n") }

        com.rupleide.netfix.core.dpibypass.VideoReach.lastText?.let { sb.append("\n--- Серверы видео без NetFix ---\n$it\n") }

        sb.append("\n--- Последний скан ---\n")
        appendScan(sb, compactor)

        YoutubeTrace.summary().takeIf { it.isNotEmpty() }?.let { sb.append("\n--- Соединения YouTube в этом запуске ---\n$it\n") }

        sb.append("\n--- Частые ошибки этого запуска ---\n")
        appendErrors(sb, compactor)

        sb.append("\n--- Как закрывался NetFix ---\n")
        ExitReasons.recent(context, MAX_EXITS).let { exits -> sb.append(if (exits.isEmpty()) "Нет данных\n" else exits.joinToString("\n", postfix = "\n")) }
        CrashLog.read(context).takeIf { it.isNotBlank() }?.let { sb.append("\n--- Сбои приложения ---\n$it") }
        ExitReasons.lastHang(context)?.let { sb.append("\n--- Последнее зависание ---\n$it\n") }

        val previous = compactor.compact(Journal.previousRuns(context, PREVIOUS_LINES_TO_READ))
        val current = if (AppDebugManager.isLoggingEnabled()) AppDebugManager.getLogs().reversed() else emptyList()
        val short = compactor.compact(current.dropLast(EXACT_LINES))
        val exact = current.takeLast(EXACT_LINES).map(compactor::shorten)

        val journal = StringBuilder()
        if (previous.isNotEmpty()) {
            journal.append("\n--- Прошлые запуски, повторы сжаты ---\n")
            appendTail(journal, previous, MAX_PREVIOUS_LINES)
        }
        if (short.isNotEmpty()) {
            journal.append("\n--- Этот запуск, повторы сжаты ---\n")
            appendTail(journal, short, MAX_JOURNAL_LINES)
        }
        journal.append("\n--- Последние записи без сжатия ---\n")
        when {
            !AppDebugManager.isLoggingEnabled() -> journal.append("Запись логов выключена\n")
            current.isEmpty() -> journal.append("Журнал пуст\n")
            else -> exact.forEach { journal.append(it).append('\n') }
        }
        compactor.commandList(sb.toString() + journal).takeIf { it.isNotEmpty() }?.let { list ->
            sb.append("\n--- Способы, в журнале они под номерами ---\n")
            list.forEach { sb.append(it).append('\n') }
        }
        sb.append(journal)

        sb.append("=================================\n")
        return DiagnosticMasker.mask(sb.toString())
    }

    private fun appendNetwork(context: Context, sb: StringBuilder) {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val properties = cm.getLinkProperties(cm.activeNetwork)
            if (properties == null) {
                sb.append("Активная сеть: нет\n")
                return
            }
            sb.append("Интерфейс: ${properties.interfaceName ?: "неизвестно"}\n")
            val gateway = properties.routes.firstOrNull { it.isDefaultRoute && it.gateway != null }?.gateway?.hostAddress
            sb.append("Шлюз: ${gateway ?: "неизвестно"}\n")
            sb.append("Private DNS: ${if (properties.isPrivateDnsActive) properties.privateDnsServerName ?: "авто" else "выкл"}\n")
        } catch (e: Exception) {
            sb.append("Сеть: ошибка определения\n")
        }
    }

    private class VideoProbeRun(val result: StreamProbeResult, val hosts: List<String>, val ms: Long)

    private fun runVideoProbe(context: Context, proxy: Proxy, hosts: MutableList<String>): VideoProbeRun {
        val prefs = context.getPreferences()
        val started = System.currentTimeMillis()
        val result = try {
            StreamChunkProbe.probe(
                proxy,
                VIDEO_PROBE_TIMEOUT_MS,
                { connection -> hosts.add(connection.url.host) },
                {},
                CompatibilityManager.scanSecureResolveEnabled(prefs),
                CompatibilityManager.playerApiFallbackEnabled(prefs)
            )
        } catch (e: Exception) {
            StreamProbeResult.failed(e.javaClass.simpleName)
        }
        return VideoProbeRun(result, hosts.toList().distinct(), System.currentTimeMillis() - started)
    }

    private fun runNodeDirect(bypassProxy: Proxy, hosts: MutableList<String>): VideoProbeRun {
        val started = System.currentTimeMillis()
        var reason: String? = null
        val url = StreamChunkProbe.streamUrl(bypassProxy, VIDEO_PROBE_TIMEOUT_MS) { reason = it }
            ?: return VideoProbeRun(StreamProbeResult.failed("ссылку на видео не получить даже через обход: ${reason ?: "без причины"}"), emptyList(), System.currentTimeMillis() - started)
        hosts.add(java.net.URL(url).host)
        val result = try {
            StreamChunkProbe.download(url, Proxy.NO_PROXY, VIDEO_PROBE_TIMEOUT_MS, StreamChunkProbe.CHUNK_BYTES)
        } catch (e: Exception) {
            StreamProbeResult.failed(e.javaClass.simpleName)
        }
        return VideoProbeRun(result, hosts.toList().distinct(), System.currentTimeMillis() - started)
    }

    private fun describeVideoProbe(label: String, run: VideoProbeRun): String {
        val r = run.result
        val verdict = when {
            r.loaded && r.viaFallback -> "загрузилось с запасного сервера, ${r.speedKbps} КБ/с, первый байт ${r.firstByteMs} мс"
            r.loaded -> "загрузилось, ${r.speedKbps} КБ/с, первый байт ${r.firstByteMs} мс"
            else -> "не загрузилось: ${r.failure ?: "без причины"}, получено ${r.bytes} байт" +
                (r.fallbackBytes?.let { ", запасной сервер $it байт" } ?: "")
        }
        val nodes = run.hosts.filter { it.endsWith("googlevideo.com") }
        val nodeLine = if (nodes.isEmpty()) "до серверов видео не дошло" else "серверы: ${nodes.joinToString()}"
        return "$label: $verdict ($nodeLine, ${run.ms} мс)\n"
    }

    private fun appendVideoProbe(context: Context, sb: StringBuilder) {
        val app = context.applicationContext
        val port = com.rupleide.netfix.core.help.HelpProbes.liveProxyPort(app)
        val bypassProxy = port?.let { Proxy(Proxy.Type.SOCKS, InetSocketAddress(TgProxyController.DEFAULT_BIND_IP, it)) }
        val executor = java.util.concurrent.Executors.newFixedThreadPool(2) { runnable ->
            Thread(runnable, "diag-video").apply { isDaemon = true }
        }
        val directHosts = java.util.Collections.synchronizedList(mutableListOf<String>())
        val bypassHosts = java.util.Collections.synchronizedList(mutableListOf<String>())
        val started = System.currentTimeMillis()
        val direct = executor.submit<VideoProbeRun> {
            if (bypassProxy == null) runVideoProbe(app, Proxy.NO_PROXY, directHosts)
            else runNodeDirect(bypassProxy, directHosts)
        }
        val viaBypass = bypassProxy?.let { proxy -> executor.submit<VideoProbeRun> { runVideoProbe(app, proxy, bypassHosts) } }
        val extras = executor.submit<String> {
            com.rupleide.netfix.core.help.HelpYoutubeExtras.report(port, if (port == null) null else com.rupleide.netfix.core.help.HelpProbes.tunnelDnsServer(app))
        }
        executor.shutdown()

        fun await(future: java.util.concurrent.Future<VideoProbeRun>, hosts: List<String>): VideoProbeRun {
            val left = VIDEO_PROBE_BUDGET_MS - (System.currentTimeMillis() - started)
            return try {
                future.get(left.coerceAtLeast(1L), java.util.concurrent.TimeUnit.MILLISECONDS)
            } catch (_: java.util.concurrent.TimeoutException) {
                future.cancel(true)
                VideoProbeRun(StreamProbeResult.failed("не уложилось в ${VIDEO_PROBE_BUDGET_MS / 1000} с"), hosts.toList().distinct(), VIDEO_PROBE_BUDGET_MS)
            } catch (e: Exception) {
                VideoProbeRun(StreamProbeResult.failed(e.javaClass.simpleName), hosts.toList().distinct(), System.currentTimeMillis() - started)
            }
        }

        sb.append(describeVideoProbe(if (bypassProxy == null) "Без обхода" else "Сервер видео без обхода", await(direct, directHosts)))
        if (viaBypass == null) {
            sb.append("Через обход: обход выключен, не проверялось\n")
        } else {
            sb.append(describeVideoProbe("Через обход", await(viaBypass, bypassHosts)))
        }
        val extrasLeft = (VIDEO_PROBE_BUDGET_MS - (System.currentTimeMillis() - started)).coerceAtLeast(1L)
        sb.append(
            try {
                extras.get(extrasLeft, java.util.concurrent.TimeUnit.MILLISECONDS)
            } catch (_: Exception) {
                "Обложки и Shorts: проверить не успел\n"
            }
        )
        com.rupleide.netfix.core.help.HelpSites.youtubeLeftOut(app.getPreferences())?.let { sb.append("${com.rupleide.netfix.core.help.HelpSites.text(it)}\n") }
        executor.shutdownNow()
    }

    private fun appendScan(sb: StringBuilder, compactor: ReportCompactor) {
        var any = false
        NetworkKind.values().forEach { kind ->
            val rows = StrategyTestManager.verifyResults[kind].orEmpty()
                .sortedWith(compareByDescending<StrategyTestManager.RankedConfig> { it.totalOk }.thenBy { it.averageMs })
                .take(MAX_SCAN_ROWS)
            if (rows.isEmpty()) return@forEach
            any = true
            sb.append("${kind.displayName}:\n")
            rows.forEach { row ->
                sb.append("  ${row.totalOk}/${row.total}, ${row.averageMs} мс${row.video?.let { ", ${it.detailText}" }.orEmpty()}: ${compactor.shorten(row.strategy.let { " $it" }).trim()}\n")
            }
        }
        if (!any) sb.append("Результатов скана нет\n")
        com.rupleide.netfix.core.dpibypass.BlockStats.summary()?.let { sb.append("Как сеть мешала в последнем подборе: $it\n") }
        val failures = AppDebugManager.getLogs().filter { it.contains("[SCANNER] [ERROR]") }.take(MAX_SCAN_ROWS * 2)
        if (failures.isNotEmpty()) {
            sb.append("Причины отказов хостов:\n")
            failures.forEach { sb.append("  ${compactor.shorten(it)}\n") }
        }
    }

    private fun appendErrors(sb: StringBuilder, compactor: ReportCompactor) {
        if (!AppDebugManager.isLoggingEnabled()) {
            sb.append("Запись логов выключена. Включите её в Настройках («Логи и диагностика», «Дополнительно», на ТВ раздел «Отладка») и повторите проблему\n")
            return
        }
        val lines = compactor.frequent(
            AppDebugManager.getLogs().reversed(),
            { line -> errorMarkers.any(line::contains) },
            MAX_FREQUENT_ERRORS
        )
        if (lines.isEmpty()) sb.append("Ошибок нет\n") else lines.forEach { sb.append(it).append('\n') }
    }

    private fun appendTail(sb: StringBuilder, lines: List<String>, limit: Int) {
        if (lines.size > limit) sb.append("Более ранние строки не вошли: ${lines.size - limit}\n")
        lines.takeLast(limit).forEach { sb.append(it).append('\n') }
    }

    private fun writeReport(context: Context): File {
        val file = File(context.cacheDir, FILE_NAME)
        file.writeText(build(context, probeVideo = true))
        return file
    }

    fun save(context: Context): String {
        val saved = com.rupleide.netfix.core.help.HelpReport.saveToDownloads(context, writeReport(context))
        return if (saved != null) "Файл сохранён: $saved" else "Не получилось сохранить файл"
    }

    fun shareOrSave(context: Context): String? {
        val file = writeReport(context)
        val canShare = com.rupleide.netfix.core.help.HelpReport.canShare(context)
        if (canShare) {
            try {
                startShare(context, file)
                return null
            } catch (_: Exception) {
            }
        }
        val saved = com.rupleide.netfix.core.help.HelpReport.saveToDownloads(context, file)
        return if (saved != null) "Файл сохранён: $saved" else "Не получилось ни отправить, ни сохранить файл"
    }

    private fun startShare(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Поделиться диагностикой").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
