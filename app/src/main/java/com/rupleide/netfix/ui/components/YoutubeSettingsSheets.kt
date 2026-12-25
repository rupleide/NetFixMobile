package com.rupleide.netfix.ui.components

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.R
import com.rupleide.netfix.core.YoutubeClient
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.dpibypass.QualityWatch
import com.rupleide.netfix.core.dpibypass.StrategyTester
import com.rupleide.netfix.core.whatsnew.WhatsNewIds

@Composable
fun DiscordCheckRow() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE) }
    var checkDiscord by remember { mutableStateOf(StrategyTester.discordCheckEnabled(prefs)) }
    NfSwitchRow(
        title = "Проверять Discord",
        newId = WhatsNewIds.DISCORD,
        subtitle = if (checkDiscord) {
            "Подбор учитывает и YouTube, и Discord"
        } else {
            "Включите, если нужен Discord"
        },
        icon = Icons.Default.Forum,
        checked = checkDiscord,
        onCheckedChange = { checked ->
            checkDiscord = checked
            prefs.edit().putBoolean(StrategyTester.KEY_SCAN_CHECK_DISCORD, checked).apply()
        }
    )
}

@Composable
fun AutoSwitchRow() {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE) }
    if (!CompatibilityManager.qualityWatchEnabled(prefs)) return
    var autoSwitch by remember { mutableStateOf(prefs.getBoolean(QualityWatch.KEY_AUTO_SWITCH, false)) }
    NfDivider()
    NfSwitchRow(
        title = "Автосмена способа",
        subtitle = if (autoSwitch) "Когда YouTube открывается хуже" else "Сейчас NetFix только предупредит о сбоях",
        icon = Icons.Default.Sync,
        newId = WhatsNewIds.WATCH_108,
        checked = autoSwitch,
        onCheckedChange = { checked ->
            autoSwitch = checked
            prefs.edit().putBoolean(QualityWatch.KEY_AUTO_SWITCH, checked).apply()
        }
    )
}

@Composable
fun YoutubeSettingsRows(clientLabel: String, modifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier, onClient: () -> Unit) {
    NfRow(
        title = "Приложение YouTube",
        subtitle = "Для кнопки на главной",
        iconPainter = painterResource(id = R.drawable.ic_youtube),
        newId = WhatsNewIds.VIDEO_FALLBACK_107,
        modifier = modifier,
        onClick = onClient,
        trailing = { NfValueTrailing(clientLabel) }
    )
    AutoSwitchRow()
    NfDivider()
    DiscordCheckRow()
}

@Composable
fun YoutubeSettingsSheet(visible: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var clientSheetVisible by remember { mutableStateOf(false) }
    var clientLabel by remember(visible) { mutableStateOf(YoutubeClient.buttonLabel(context)) }

    NfBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        icon = Icons.Default.Settings,
        title = "Настройки YouTube",
        subtitle = "Подбор способа и приложение",
        closeLabel = "Закрыть",
        maxHeightFraction = 0.75f
    ) { entry ->
        androidx.compose.foundation.layout.Column(modifier = entry(0)) {
            YoutubeSettingsRows(
                clientLabel = clientLabel,
                onClient = {
                    onDismiss()
                    clientSheetVisible = true
                }
            )
        }
    }
    YoutubeClientSheet(
        visible = clientSheetVisible,
        opensPicker = false,
        onDismiss = { clientSheetVisible = false },
        onChosen = { clientLabel = YoutubeClient.buttonLabel(context) }
    )
}

@Composable
fun YoutubeClientSheet(visible: Boolean, opensPicker: Boolean, onDismiss: () -> Unit, onChosen: () -> Unit) {
    val context = LocalContext.current
    val sharedPrefs = remember(context) { context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE) }
    val youtubeClients = remember(visible) { com.rupleide.netfix.core.YoutubeClient.installedClients(context) }
    val chosenYoutubeClient = remember(visible) {
        com.rupleide.netfix.core.YoutubeClient.chosenPackage(context) ?: com.rupleide.netfix.core.YoutubeClient.OFFICIAL
    }
    var pickingOtherYoutubeClient by remember(visible) { mutableStateOf(opensPicker) }
    var otherYoutubeClientQuery by remember(visible) { mutableStateOf("") }
    var downloadingYoutubeClient by remember(visible) { mutableStateOf(false) }
    val otherYoutubeClients by androidx.compose.runtime.produceState<List<com.rupleide.netfix.core.YoutubeClientApp>?>(initialValue = null, pickingOtherYoutubeClient) {
        value = if (!pickingOtherYoutubeClient) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.rupleide.netfix.core.YoutubeClient.otherLaunchableApps(context)
        }
    }
    val chooseYoutubeClient: (String) -> Unit = { packageName ->
        com.rupleide.netfix.core.YoutubeClient.choose(context, packageName)
        if ((sharedPrefs.getString("youtube_mode", "official") ?: "official") != "official") {
            sharedPrefs.edit()
                .putString("youtube_mode", "official")
                .putBoolean("yt_check_done", true)
                .putBoolean("yt_check_failed", false)
                .putBoolean("yt_check_pending", false)
                .apply()
        }
        if (com.rupleide.netfix.core.YoutubeClient.includeInBypass(context, packageName)) {
            com.rupleide.netfix.core.dpibypass.ServiceManager.restart(context.applicationContext, com.rupleide.netfix.data.Mode.VPN)
        }
        onChosen()
        onDismiss()
    }
    NfBottomSheet(
        visible = visible,
        onDismiss = {
            if (downloadingYoutubeClient) {
                downloadingYoutubeClient = false
            } else if (pickingOtherYoutubeClient && !opensPicker) {
                pickingOtherYoutubeClient = false
            } else {
                onDismiss()
            }
        },
        icon = Icons.Default.Settings,
        title = "Приложение YouTube",
        subtitle = when {
            downloadingYoutubeClient -> "Откроется страница загрузки. После установки выберите приложение здесь"
            pickingOtherYoutubeClient -> "Выберите приложение. NetFix сам добавит его в список приложений"
            else -> "Что открывать кнопкой YouTube на главном экране"
        },
        closeLabel = if (downloadingYoutubeClient || (pickingOtherYoutubeClient && !opensPicker)) "Назад" else "Закрыть",
        scrollResetKey = pickingOtherYoutubeClient to downloadingYoutubeClient
    ) { entry ->
        if (downloadingYoutubeClient) {
            com.rupleide.netfix.core.YoutubeClient.downloads.forEachIndexed { index, download ->
                NfRow(
                    title = download.label,
                    subtitle = download.note,
                    iconPainter = painterResource(id = R.drawable.ic_youtube),
                    modifier = entry(index),
                    onClick = {
                        try {
                            context.startActivity(
                                android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(download.url))
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                            android.widget.Toast.makeText(context, "Не нашлось браузера", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        } else if (pickingOtherYoutubeClient) {
            NfInputField(
                value = otherYoutubeClientQuery,
                onValueChange = { otherYoutubeClientQuery = it.take(40) },
                placeholder = "Найти приложение",
                modifier = entry(0)
            )
            val loaded = otherYoutubeClients
            if (loaded == null) {
                NfProgress(fraction = 0f, indeterminate = true)
            } else {
                val needle = otherYoutubeClientQuery.trim().lowercase()
                val shown = loaded.filter { needle.isEmpty() || needle in it.label.lowercase() }
                if (shown.isEmpty()) {
                    Text(
                        text = "Ничего не нашлось",
                        color = Nf.TextSub,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = entry(1)
                    )
                }
                shown.forEachIndexed { index, app ->
                    NfButton(
                        text = app.label,
                        style = if (app.packageName == chosenYoutubeClient) NfButtonStyle.Tinted else NfButtonStyle.Secondary,
                        modifier = entry(index + 2),
                        onClick = { chooseYoutubeClient(app.packageName) }
                    )
                }
            }
        } else {
            val options = if (youtubeClients.any { it.packageName == com.rupleide.netfix.core.YoutubeClient.OFFICIAL }) {
                youtubeClients
            } else {
                listOf(com.rupleide.netfix.core.YoutubeClientApp(com.rupleide.netfix.core.YoutubeClient.OFFICIAL, "YouTube")) + youtubeClients
            }
            if (options.size == 1) {
                Text(
                    text = "Других приложений YouTube не найдено. Если ваше приложение не в списке, нажмите «Другое приложение»",
                    color = Nf.TextSub,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = entry(0)
                )
            }
            options.forEachIndexed { index, client ->
                NfButton(
                    text = client.label,
                    style = if (client.packageName == chosenYoutubeClient) NfButtonStyle.Tinted else NfButtonStyle.Secondary,
                    modifier = entry(index + 1),
                    onClick = { chooseYoutubeClient(client.packageName) }
                )
            }
            NfButton(
                text = "Другое приложение…",
                style = NfButtonStyle.Secondary,
                modifier = entry(options.size + 1),
                onClick = { pickingOtherYoutubeClient = true }
            )
            NfButton(
                text = "Скачать другое приложение…",
                style = NfButtonStyle.Secondary,
                modifier = entry(options.size + 2),
                onClick = { downloadingYoutubeClient = true }
            )
        }
    }
}
