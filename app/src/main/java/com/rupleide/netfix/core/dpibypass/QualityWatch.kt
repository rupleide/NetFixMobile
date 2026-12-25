package com.rupleide.netfix.core.dpibypass

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.rupleide.netfix.R
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.debug.AppDebugManager as Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

object QualityWatch {
    const val KEY_AUTO_SWITCH = "quality_watch_auto_switch"
    const val SWITCH_ACTION = "com.rupleide.netfix.action.SWITCH_STRATEGY"
    const val EXTRA_STRATEGY = "strategy"
    const val EXTRA_KIND = "network_kind"

    private const val TAG = "QualityWatch"
    private const val FIRST_CHECK_MS = 45_000L
    private const val PERIOD_MS = 30L * 60 * 1000
    private const val CONFIRM_MS = 60_000L
    private const val BAD_MEMORY_MS = 6L * 60 * 60 * 1000
    private const val SITE_TIMEOUT_MS = 6_000
    private const val CHANNEL_ID = "netfix_quality"
    private const val NOTIFICATION_ID = 4713
    private val sites = listOf("https://www.youtube.com/generate_204", "https://i.ytimg.com/generate_204", "https://youtubei.googleapis.com/generate_204")

    private val badSince = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun isBad(sitesOk: Int, sitesTotal: Int, video: VideoState): Boolean =
        sitesOk * 2 < sitesTotal || video == VideoState.Failed

    fun nextStrategy(results: List<StrategyTestManager.RankedConfig>, current: String?, recentlyBad: Set<String>): String? {
        val currentKey = current?.let(StrategyTester::normalizeStrategy)
        return results.firstOrNull {
            val key = StrategyTester.normalizeStrategy(it.strategy)
            it.isWorking && it.youtubeOk > 0 && key != currentKey && key !in recentlyBad
        }?.strategy
    }

    fun enabled(context: Context): Boolean {
        val prefs = context.getPreferences()
        return CompatibilityManager.qualityWatchEnabled(prefs) && !SiteList.leavesOutYoutube(prefs) && prefs.getBoolean("wants_youtube_bypass", true) && !prefs.getBoolean("econom_mode", false)
    }

    suspend fun run(context: Context, isRunning: () -> Boolean, port: () -> Int?, switchTo: (NetworkKind, String) -> Unit) {
        delay(FIRST_CHECK_MS)
        while (isRunning()) {
            if (enabled(context) && !WarpBackup.state.carriesYoutube && screenOn(context) && !scanBusy() && looksBad(context, port)) {
                delay(CONFIRM_MS)
                if (isRunning() && !WarpBackup.state.carriesYoutube && !scanBusy() && looksBad(context, port) && internetWorks()) react(context, switchTo)
            }
            delay(PERIOD_MS)
        }
    }

    private fun scanBusy() = StrategyTestManager.isTesting || StrategyTestManager.isVerifying || DeepTune.isRunning || BreakThrough.isRunning || com.rupleide.netfix.core.help.AiUnlock.isRunning

    private fun screenOn(context: Context) = context.getSystemService(PowerManager::class.java)?.isInteractive != false

    private suspend fun looksBad(context: Context, port: () -> Int?): Boolean {
        val livePort = port() ?: return false
        val kind = context.currentNetworkKind() ?: return false
        return withContext(Dispatchers.IO) {
            val proxy = Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", livePort))
            val opened = coroutineScope { sites.map { async { answers(it, proxy) } }.awaitAll().count { it } }
            val video = VideoProbe(context, VideoTargets.networkId(context, kind)).check(livePort)
            Log.i(TAG, "Проверка качества: сайты $opened из ${sites.size}, ${video.detailText}")
            isBad(opened, sites.size, video.state)
        }
    }

    private fun answers(url: String, proxy: Proxy): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            connection = URL(url).openConnection(proxy) as HttpURLConnection
            connection.connectTimeout = SITE_TIMEOUT_MS
            connection.readTimeout = SITE_TIMEOUT_MS
            connection.responseCode > 0
        } catch (e: Exception) {
            com.rupleide.netfix.core.debug.YoutubeTrace.log("проверка качества, ${url.substringAfter("://").substringBefore('/')}: ⚠ ${com.rupleide.netfix.core.debug.YoutubeTrace.reason(e)}")
            false
        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun internetWorks(): Boolean = withContext(Dispatchers.IO) { internetAnswers() }

    fun internetAnswers(): Boolean = answers("https://connectivitycheck.gstatic.com/generate_204", Proxy.NO_PROXY)

    private suspend fun react(context: Context, switchTo: (NetworkKind, String) -> Unit) {
        val kind = context.currentNetworkKind() ?: return
        val current = StrategyTestManager.selectedStrategyFor(context, kind)
        val now = System.currentTimeMillis()
        val alreadyTold = current != null && badSince[badKey(kind, current)]?.let { now - it < BAD_MEMORY_MS } == true
        if (alreadyTold) return
        current?.let { badSince[badKey(kind, it)] = now }
        withContext(Dispatchers.Main) { StrategyTestManager.ensureLoaded(context) }
        val bad = badSince.filterValues { now - it < BAD_MEMORY_MS }.keys
            .filter { it.startsWith("${kind.name}|") }.map { it.substringAfter('|') }.toSet()
        val next = nextStrategy(StrategyTestManager.verifyResults[kind].orEmpty(), current, bad)
        Log.i(TAG, "YouTube через обход стал хуже, следующий способ: ${next ?: "нет"}")
        if (next != null && context.getPreferences().getBoolean(KEY_AUTO_SWITCH, false)) {
            notify(context, "NetFix сменил способ", "YouTube стал хуже открываться, включил «${StrategyTestManager.getStrategyName(next, context)}».", null)
            withContext(Dispatchers.Main) { switchTo(kind, next) }
            return
        }
        if (next != null) {
            val intent = Intent(context, ByeDpiVpnService::class.java).setAction(SWITCH_ACTION).putExtra(EXTRA_STRATEGY, next).putExtra(EXTRA_KIND, kind.name)
            val pending = PendingIntent.getForegroundService(context, 5, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            notify(context, "YouTube стал хуже открываться", "Можно включить «${StrategyTestManager.getStrategyName(next, context)}», он был следующим по проверке.", pending)
        } else {
            notify(context, "YouTube стал хуже открываться", "Других проверенных способов нет. Подберите способ заново на вкладке «Ютуб».", null)
        }
    }

    private fun badKey(kind: NetworkKind, strategy: String) = "${kind.name}|${StrategyTester.normalizeStrategy(strategy)}"

    fun clearNotification(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)

    private fun notify(context: Context, title: String, text: String, switchIntent: PendingIntent?) {
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Качество обхода", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(
            context, 6,
            Intent(context, com.rupleide.netfix.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
        if (switchIntent != null) builder.addAction(0, "Сменить", switchIntent)
        try {
            manager.notify(NOTIFICATION_ID, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
