package com.rupleide.netfix.ui

import com.rupleide.netfix.ui.components.nfCardGlow
import com.rupleide.netfix.core.dpibypass.launchIntentWithLeanback
import androidx.compose.foundation.layout.ColumnScope
import com.rupleide.netfix.ui.components.LocalIsTv
import com.rupleide.netfix.ui.components.NfTvSectionItem
import com.rupleide.netfix.ui.components.NfTvTwoPane
import com.rupleide.netfix.ui.components.nfTvFocus
import com.rupleide.netfix.ui.components.safeBarsWithoutKeyboard
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import com.rupleide.netfix.ui.components.NetFixSwitch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Help
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Update
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntOffset
import com.rupleide.netfix.ui.components.BypassGuard
import com.rupleide.netfix.ui.components.CompatibilitySettingsRows
import com.rupleide.netfix.ui.components.TunnelDnsRows
import com.rupleide.netfix.ui.components.DnsCatalogRow
import com.rupleide.netfix.ui.components.Nf
import com.rupleide.netfix.ui.components.NfButton
import com.rupleide.netfix.ui.components.NfCornerAura
import com.rupleide.netfix.ui.components.NfButtonStyle
import com.rupleide.netfix.ui.components.NfDivider
import com.rupleide.netfix.ui.components.NfMiniButton
import com.rupleide.netfix.ui.components.NfRow
import com.rupleide.netfix.ui.components.NfScreenTitle
import com.rupleide.netfix.ui.components.NfSection
import com.rupleide.netfix.ui.components.NfSwitchRow
import com.rupleide.netfix.ui.components.NfValueTrailing
import com.rupleide.netfix.ui.components.nfEnter
import com.rupleide.netfix.ui.components.rememberStagedLevel
import com.rupleide.netfix.ui.components.NetFixTextField
import com.rupleide.netfix.ui.components.NetFixActionSheet
import com.rupleide.netfix.ui.components.NetFixLogsSheet
import com.rupleide.netfix.ui.components.NetFixResetSheet
import com.rupleide.netfix.ui.components.ResetAction
import com.rupleide.netfix.ui.components.NetFixUnloadSheet
import com.rupleide.netfix.ui.components.UnloadOption
import com.rupleide.netfix.ui.components.NetFixSheetOption
import com.rupleide.netfix.R
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.AppBlocking
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.rupleide.netfix.core.tgproxy.TgProxyController
import com.rupleide.netfix.service.VendorAutoStartHelper
import com.rupleide.netfix.core.update.UpdateManager
import com.rupleide.netfix.core.dpibypass.ServiceManager
import com.rupleide.netfix.ui.components.NetFixHaptic
import com.rupleide.netfix.ui.components.rememberNetFixHaptics
import com.rupleide.netfix.core.dpibypass.ByeDpiVpnService
import com.rupleide.netfix.core.dpibypass.AppListMode
import com.rupleide.netfix.core.dpibypass.appListMode
import com.rupleide.netfix.core.dpibypass.excludedApps
import com.rupleide.netfix.core.dpibypass.setExcludedApps
import com.rupleide.netfix.core.dpibypass.selectedAppsWithDefaults
import com.rupleide.netfix.core.dpibypass.rememberAiAppChoice
import com.rupleide.netfix.core.dpibypass.aiAppsToAdd
import com.rupleide.netfix.core.dpibypass.setAppListMode
import com.rupleide.netfix.data.AppStatus
import com.rupleide.netfix.data.Mode
import com.rupleide.netfix.data.appStatus
import com.rupleide.netfix.data.performanceModeGlobal
import com.rupleide.netfix.ui.main.liteAnimationsEnabled
import androidx.compose.material.icons.filled.Bolt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch

private var cachedInstalledApps: List<PackageInfo>? = null
private var cachedSystemApps: List<PackageInfo> = emptyList()

private val settingsChipIcons = listOf(
    R.drawable.ic_play,
    R.drawable.ic_settings,
    R.drawable.ic_bolt,
    R.drawable.ic_phone,
    R.drawable.ic_arrow,
    R.drawable.ic_smart_tv,
    R.drawable.ic_check,
    R.drawable.ic_info,
    R.drawable.ic_delete
)

private const val STABLE_PROXY_NOTE = "Включите стабильный прокси, если Telegram-прокси отключается через 10–15 сек. Может повлиять на расход батареи."

private val settingsChips = listOf("Запуск", "Система", "Батарея", "Интерфейс", "DNS", "Совместимость", "Данные", "Отладка", "Сброс")

private enum class SettingsGroup(val chip: String, val section: Int, val stage: Int) {
    Dns("DNS", 4, 0),
    Launch("Запуск", 1, 1),
    Battery("Батарея", 2, 1),
    Compat("Совместимость", 5, 2),
    Look("Вид", 3, 2),
    Logs("Логи", 7, 3),
    Data("Экспорт", 6, 3),
    Exit("Сброс", 8, 3)
}

@Composable
private fun SettingsChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val haptics = rememberNetFixHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(10.dp)
    val background by animateColorAsState(
        targetValue = when {
            pressed -> Color(0xFF333333)
            selected -> Nf.Selected
            else -> Nf.Unselected
        },
        animationSpec = tween(280),
        label = "chipBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) Nf.SelectedLine else Nf.UnselectedLine,
        animationSpec = tween(280),
        label = "chipBorder"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) Nf.SelectedText else Color(0xFFA1A1AA),
        animationSpec = tween(280),
        label = "chipText"
    )
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .background(background)
            .border(1.dp, border, shape)
            .clickable(interactionSource = interactionSource, indication = null) {
                haptics(NetFixHaptic.Tap)
                onClick()
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun SettingsTile(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier,
    newId: String,
    onClick: () -> Unit
) {
    val haptics = rememberNetFixHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shape = RoundedCornerShape(24.dp)
    val textScale = (1.2f / androidx.compose.ui.platform.LocalDensity.current.fontScale).coerceAtMost(1f)
    Column(
        modifier = modifier
            .nfTvFocus(corner = 24.dp, inside = true)
            .clip(shape)
            .background(if (pressed) Color(0xFF2E2E2E) else Nf.Glass)
            .border(1.dp, Nf.Line, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = androidx.compose.ui.semantics.Role.Button
            ) {
                haptics(NetFixHaptic.Tap)
                onClick()
            }
            .heightIn(min = 112.dp)
            .padding(14.dp),
        verticalArrangement = Arrangement.Top
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(
                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x0FFFFFFF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Nf.Text, modifier = Modifier.size(20.dp))
            }
            com.rupleide.netfix.ui.components.NewBadge(newId, openWhatsNew = false)
        }
        Column(modifier = Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Nf.Text, fontSize = 15.sp * textScale, lineHeight = 19.sp * textScale, fontWeight = FontWeight.SemiBold)
            Text(value, color = Nf.TextSub, fontSize = 12.sp * textScale, lineHeight = 16.sp * textScale, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun SettingsChevron() {
    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Nf.TextSub, modifier = Modifier.size(20.dp))
}

@Composable
private fun BypassModeSheet(visible: Boolean, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    com.rupleide.netfix.ui.components.NfBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        icon = Icons.Default.Public,
        title = "Режим работы",
        subtitle = "После смены включите NetFix заново",
        closeLabel = "Закрыть"
    ) { entry ->
        Column(modifier = entry(0)) {
            listOf(
                Triple("both", "Telegram и YouTube", R.drawable.ic_bolt) to "Откроет всё сразу, вместе с Discord",
                Triple("telegram", "Только Telegram", R.drawable.ic_telegram) to "Без VPN, работает один прокси",
                Triple("youtube", "Только YouTube", R.drawable.ic_youtube) to "Вместе с Discord, без прокси Telegram"
            ).forEachIndexed { index, (choice, about) ->
                val (mode, title, icon) = choice
                if (index > 0) NfDivider()
                NfRow(
                    title = title,
                    subtitle = about,
                    iconPainter = painterResource(id = icon),
                    onClick = { onPick(mode) },
                    trailing = if (mode == current) {
                        { Icon(Icons.Default.Check, contentDescription = "Выбрано", tint = Nf.Green, modifier = Modifier.size(22.dp)) }
                    } else null
                )
            }
        }
    }
}

private val autoExcludePackages = listOf(
    "ru.gosuslugi.gost",
    "ru.gosuslugi.key",
    "ru.avito.app",
    "ru.mts.mymts",
    "ru.sberbankmobile",
    "ru.tinkoff.activities",
    "ru.tinkoff.investments",
    "ru.alfa.mobile.fastara",
    "ru.alfabank.investments",
    "ru.vtb24.mobilebanking",
    "ru.vtb.invest",
    "ru.gpb.mobilebank",
    "ru.sovcomcard.halva.v1",
    "ru.raiffeisennews",
    "ru.mts.money",
    "ru.openbank",
    "ru.pochtabank.mobile",
    "ru.dublgis.2gismobile",
    "com.wildberries.ru",
    "ru.ozon.app.android",
    "ru.yandex.market",
    "ru.sbermegamarket.app",
    "ru.samokat.app",
    "ru.vk.store",
    "com.vkontakte.android",
    "ru.vk.video",
    "com.boom",
    "ru.ok.android",
    "ru.rutube.video",
    "ru.kinopoisk",
    "ru.yandex.music"
)

private fun dnsHostnameFor(preset: String): String? = when (preset) {
    "Cloudflare Secure DNS" -> "one.one.one.one"
    "Google Public DNS" -> "dns.google"
    "AdGuard DNS (Блокировка рекламы)" -> "dns.adguard-dns.com"
    "Supercell Xbox DNS (supercell.xbox-dns.ru)" -> "supercell.xbox-dns.ru"
    "NullsProxy DNS (dns.nullsproxy.com)" -> "dns.nullsproxy.com"
    "Comss.one DNS (dns.comss.one)" -> "dns.comss.one"
    "Geohide DNS (dns.geohide.ru)" -> "dns.geohide.ru"
    "AstraCat DNS (dns.astracat.network)" -> "dns.astracat.network"
    "WLRus DNS (ChatGPT / Gemini)" -> "dns.wlrus.cfd"
    "Dagami DNS (ChatGPT / Gemini)" -> "dns.dagami.ru"
    else -> null
}

private val privateDnsPresets = listOf(
    "WLRus DNS (ChatGPT / Gemini)",
    "Comss.one DNS (dns.comss.one)",
    "Geohide DNS (dns.geohide.ru)",
    "AstraCat DNS (dns.astracat.network)",
    "Dagami DNS (ChatGPT / Gemini)",
    "NullsProxy DNS (dns.nullsproxy.com)",
    "Supercell Xbox DNS (supercell.xbox-dns.ru)",
    "Cloudflare Secure DNS",
    "Google Public DNS",
    "AdGuard DNS (Блокировка рекламы)"
)

private fun actualPrivateDnsPreset(mode: String, specifier: String): String? = when {
    mode != "hostname" || specifier.isBlank() -> "Стандартный (Отключено)"
    else -> privateDnsPresets.firstOrNull { dnsHostnameFor(it).equals(specifier, ignoreCase = true) }
}

private fun copyDnsHostname(context: android.content.Context, hostname: String) {
    try {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Private DNS", hostname))
        android.widget.Toast.makeText(context, "Адрес скопирован", android.widget.Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {}
}

@Composable
fun SettingsTab(
    focusRequester: FocusRequester,
    navBarFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val sharedPrefs = remember(context) { context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE) }
    val isTv = remember(sharedPrefs) { sharedPrefs.getBoolean("device_type_tv", false) }
    val scope = rememberCoroutineScope()
    val performFullExit = {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE)
        val editor = prefs.edit().putBoolean("service_enabled", false)
        com.rupleide.netfix.core.help.HelpSession.saveScanContinuation(editor)
        editor.commit()
        try {
            android.service.quicksettings.TileService.requestListeningState(
                context,
                android.content.ComponentName(context, com.rupleide.netfix.service.NetFixTileService::class.java)
            )
        } catch (_: Exception) {}
        
        com.rupleide.netfix.service.WatchdogWorker.cancelPeriodicWork(context)
        
        ServiceManager.stop(context)
        context.stopService(android.content.Intent(context, com.rupleide.netfix.core.tgproxy.TgProxyService::class.java))
        com.rupleide.netfix.core.tgproxy.TgProxyController.stop()
        
        val notificationManager = context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        notificationManager.cancelAll()
        
        (context as? android.app.Activity)?.let { activity ->
            activity.finishAndRemoveTask()
        }
        
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            com.rupleide.netfix.core.debug.AppDebugManager.log("Полное закрытие по кнопке")
            com.rupleide.netfix.core.debug.Journal.flush()
            kotlin.system.exitProcess(0)
        }, 150L)
    }
    var qrCodesEnabled by remember {
        mutableStateOf(
            if (isTv) true else sharedPrefs.getBoolean("qr_codes_enabled", false)
        )
    }
    var autostart by remember { mutableStateOf(TgProxyController.isAutostartEnabled(context)) }
    var autoConnect by remember { mutableStateOf(false) }
    var openTgOnConnect by remember { mutableStateOf(false) }
    var autoUpdate by remember { mutableStateOf(UpdateManager.isAutoUpdateEnabled(context)) }
    var appsMode by remember { mutableStateOf(sharedPrefs.appListMode()) }
    val isSelectedAppsOnlyMode = appsMode == AppListMode.SelectedAppsOnly
    var outsideApps by remember { mutableStateOf(sharedPrefs.excludedApps()) }
    var rootMode by remember { mutableStateOf(ServiceManager.rootMode(context)) }
    var tgProxyWakeLock by remember {
        mutableStateOf(sharedPrefs.getBoolean("tg_proxy_wakelock_enabled", false))
    }
    val aggressiveFirmware = remember { com.rupleide.netfix.ui.components.detectAggressiveFirmware() }
    var isStableProxyHintDismissed by remember {
        mutableStateOf(sharedPrefs.getBoolean(com.rupleide.netfix.ui.components.STABLE_PROXY_HINT_DISMISSED_KEY, false))
    }
    var performanceMode by remember {
        mutableStateOf(
            sharedPrefs.getBoolean("performance_mode", false)
        )
    }
    var liteAnimations by remember {
        mutableStateOf(sharedPrefs.liteAnimationsEnabled(context))
    }
    var showDebugMenuDialog by remember { mutableStateOf(false) }
    var showBypassModeDialog by remember { mutableStateOf(false) }
    var showDnsDialog by remember { mutableStateOf(false) }
    var dnsInstructionPreset by remember { mutableStateOf<String?>(null) }
    var showYoutubePlayerSheet by remember { mutableStateOf(false) }
    var youtubePlayerMode by remember { mutableStateOf(sharedPrefs.getString("youtube_mode", "official") ?: "official") }
    var showYoutubeClientSheet by remember { mutableStateOf(false) }
    var youtubeClientSheetOpensPicker by remember { mutableStateOf(false) }
    var youtubeClientLabel by remember { mutableStateOf(com.rupleide.netfix.core.YoutubeClient.buttonLabel(context)) }
    var showAppsScreen by remember { mutableStateOf(false) }
    val tvApps = LocalIsTv.current
    var showAnimationsSheet by remember { mutableStateOf(false) }
    var showDiagnosticsSheet by remember { mutableStateOf(false) }
    var showVideoServers by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showUnloadDialog by remember { mutableStateOf(false) }
    val compatibilityState = com.rupleide.netfix.ui.components.rememberCompatibilitySettingsState(sharedPrefs)
    androidx.compose.runtime.DisposableEffect(tvApps, showAppsScreen) {
        com.rupleide.netfix.data.isTvFullScreenOverlayGlobal = tvApps && showAppsScreen
        onDispose { com.rupleide.netfix.data.isTvFullScreenOverlayGlobal = false }
    }
    com.rupleide.netfix.data.TrackActionSheetVisible(
        showBypassModeDialog || showDebugMenuDialog || showDnsDialog || showResetDialog || showUnloadDialog || dnsInstructionPreset != null || showYoutubePlayerSheet || showYoutubeClientSheet || (tvApps && showAppsScreen)
    )

    val exportAllLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val jsonString = com.rupleide.netfix.core.dpibypass.StrategyTestManager.exportAllResultsJson(context)
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(jsonString.toByteArray(Charsets.UTF_8))
                }
                android.widget.Toast.makeText(context, "Данные сохранены", android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Ошибка экспорта: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                val jsonString = context.contentResolver.openInputStream(uri)?.use { input ->
                    input.bufferedReader().readText()
                } ?: ""
                val count = com.rupleide.netfix.core.dpibypass.StrategyTestManager.importStrategiesFromJson(context, jsonString)
                if (count > 0) {
                    android.widget.Toast.makeText(context, "Импортировано способов: $count", android.widget.Toast.LENGTH_LONG).show()
                } else {
                    android.widget.Toast.makeText(context, "В файле нет способов", android.widget.Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Ошибка импорта: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    val backupFallbackFile = remember { java.io.File(context.getExternalFilesDir(null), "netfix_backup.json") }
    val runExport: () -> Unit = {
        try {
            exportAllLauncher.launch("netfix_backup.json")
        } catch (_: Exception) {
            try {
                backupFallbackFile.parentFile?.mkdirs()
                backupFallbackFile.writeText(com.rupleide.netfix.core.dpibypass.StrategyTestManager.exportAllResultsJson(context))
                android.widget.Toast.makeText(context, "Сохранено: ${backupFallbackFile.absolutePath}", android.widget.Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Ошибка экспорта: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    val runImport: () -> Unit = {
        try {
            importLauncher.launch("*/*")
        } catch (_: Exception) {
            try {
                if (!backupFallbackFile.exists()) {
                    android.widget.Toast.makeText(context, "Файл не найден: ${backupFallbackFile.absolutePath}", android.widget.Toast.LENGTH_LONG).show()
                } else {
                    val count = com.rupleide.netfix.core.dpibypass.StrategyTestManager.importStrategiesFromJson(context, backupFallbackFile.readText())
                    android.widget.Toast.makeText(context, if (count > 0) "Импортировано способов: $count" else "В файле нет способов", android.widget.Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Ошибка импорта: ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
    var bypassMode by remember {
        val wantsYt = sharedPrefs.getBoolean("wants_youtube_bypass", true)
        val wantsTg = sharedPrefs.getBoolean("telegram_proxy_enabled_by_user", true)
        val initialValue = when {
            wantsYt && wantsTg -> "both"
            wantsTg -> "telegram"
            wantsYt -> "youtube"
            else -> "both"
        }
        mutableStateOf(initialValue)
    }
    var selectedDnsPreset by remember { mutableStateOf("Стандартный (Отключено)") }
    var privateDnsMode by remember { mutableStateOf("") }

    LaunchedEffect(context) {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE)
        autoConnect = prefs.getBoolean("auto_connect_on_start", false)
        openTgOnConnect = prefs.getBoolean("open_tg_on_connect", true)
        selectedDnsPreset = prefs.getString("custom_dns_preset", "Стандартный (Отключено)") ?: "Стандартный (Отключено)"
        val wantsYt = prefs.getBoolean("wants_youtube_bypass", true)
        val wantsTg = prefs.getBoolean("telegram_proxy_enabled_by_user", true)
        bypassMode = when {
            wantsYt && wantsTg -> "both"
            wantsTg -> "telegram"
            wantsYt -> "youtube"
            else -> "both"
        }
    }
    var privateDnsSpecifier by remember { mutableStateOf("") }
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        privateDnsMode = android.provider.Settings.Global.getString(context.contentResolver, "private_dns_mode") ?: "off"
        privateDnsSpecifier = android.provider.Settings.Global.getString(context.contentResolver, "private_dns_specifier").orEmpty().trim()
        onPauseOrDispose { }
    }

    val tvSingleFocus = com.rupleide.netfix.ui.components.LocalIsTv.current
    LaunchedEffect(Unit) {
        repeat(if (tvSingleFocus) 1 else 8) { index ->
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {}
            delay(100L + index * 50L)
        }
    }

    val density = LocalDensity.current
    val safeBottomInset = with(density) { WindowInsets.safeBarsWithoutKeyboard.getBottom(density).toDp() }
    val navOverlayReserve = safeBottomInset + com.rupleide.netfix.ui.components.navBarReserve()

    var isBatteryIgnored by remember { mutableStateOf(false) }
    var accessibilityAutostartOn by remember { mutableStateOf(false) }
    val batteryCheckLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(context, batteryCheckLifecycle) {
        batteryCheckLifecycle.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                isBatteryIgnored = VendorAutoStartHelper.isBatteryOptimizationIgnored(context)
                accessibilityAutostartOn = com.rupleide.netfix.service.NetFixAccessibilityService.isEnabled(context)
                delay(2000)
            }
        }
    }

    var selectedApps by remember {
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE)
        mutableStateOf(prefs.selectedAppsWithDefaults())
    }
    var installedApps by remember { mutableStateOf<List<PackageInfo>>(emptyList()) }
    var systemApps by remember { mutableStateOf<List<PackageInfo>>(emptyList()) }
    var tvLauncherOffer by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showAppsScreen) {
        if (!showAppsScreen) return@LaunchedEffect
        appsMode = sharedPrefs.appListMode()
        outsideApps = sharedPrefs.excludedApps()
        selectedApps = sharedPrefs.selectedAppsWithDefaults()
        tvLauncherOffer = withContext(Dispatchers.IO) { com.rupleide.netfix.core.dpibypass.AppTvLauncher.toOffer(context) }
    }
    androidx.compose.runtime.DisposableEffect(showAppsScreen) {
        val excludedBefore = sharedPrefs.excludedApps()
        onDispose {
            val changed = sharedPrefs.appListMode() == AppListMode.AllExceptSelected && sharedPrefs.excludedApps() != excludedBefore
            if (changed && ServiceManager.isConnected) ServiceManager.restart(context.applicationContext, Mode.VPN)
        }
    }
    var appsLoaded by remember { mutableStateOf(false) }
    var appsFailed by remember { mutableStateOf(false) }
    var appsReloadKey by remember { mutableStateOf(0) }
    val savedInstalledSelectedCount = remember { sharedPrefs.getInt("selected_apps_installed_count", -1) }
    val actualSelectedCount = remember(selectedApps, installedApps, systemApps) {
        if (installedApps.isEmpty()) {
            if (savedInstalledSelectedCount >= 0) savedInstalledSelectedCount else selectedApps.size
        } else {
            val installedSet = (installedApps + systemApps).map { pkg -> pkg.packageName }.toSet()
            selectedApps.count { name -> name in installedSet }
        }
    }

    LaunchedEffect(actualSelectedCount, installedApps) {
        if (installedApps.isNotEmpty()) {
            sharedPrefs.edit().putInt("selected_apps_installed_count", actualSelectedCount).apply()
        }
    }

    LaunchedEffect(appsReloadKey) {
        appsFailed = false
        val cached = cachedInstalledApps
        if (cached != null && appsReloadKey == 0) {
            installedApps = cached
            systemApps = cachedSystemApps
            appsLoaded = true
            return@LaunchedEffect
        }
        if (appsReloadKey == 0) delay(900)
        try {
            val (loaded, hidden) = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val launchers = if (com.rupleide.netfix.core.dpibypass.AppTvLauncher.isTv(sharedPrefs)) {
                    com.rupleide.netfix.core.dpibypass.AppTvLauncher.installed(context)
                } else {
                    emptySet()
                }
                val (usual, system) = pm.getInstalledPackages(PackageManager.GET_META_DATA)
                    .partition { pkg ->
                        val flags = pkg.applicationInfo?.flags ?: 0
                        val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0
                        val isUpdatedSystem = (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                        isUpdatedSystem || !isSystem || pkg.packageName in launchers || pm.launchIntentWithLeanback(pkg.packageName) != null
                    }
                val sorted = usual
                    .map { pkg ->
                        val label = pkg.applicationInfo?.let { pm.getApplicationLabel(it).toString() } ?: pkg.packageName
                        label to pkg
                    }
                    .sortedBy { it.first.lowercase() }
                    .map { it.second }
                sorted to system.filter { pkg ->
                    pm.checkPermission(android.Manifest.permission.INTERNET, pkg.packageName) == PackageManager.PERMISSION_GRANTED
                }
            }
            cachedInstalledApps = loaded
            cachedSystemApps = hidden
            installedApps = loaded
            systemApps = hidden
            appsLoaded = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            appsFailed = true
        }
    }

    val settingsScroll = rememberScrollState()
    val stage = rememberStagedLevel(3)
    var debugEnabled by remember { mutableStateOf(com.rupleide.netfix.core.debug.AppDebugManager.isLoggingEnabled()) }
    var vendorIntent by remember { mutableStateOf<android.content.Intent?>(null) }
    LaunchedEffect(context) {
        vendorIntent = withContext(Dispatchers.IO) { VendorAutoStartHelper.getVendorAutoStartIntent(context) }
    }
    val bypassModeText = when (bypassMode) {
        "telegram" -> "Только Telegram"
        "youtube" -> "Только YouTube"
        else -> "Telegram и YouTube"
    }
    val actualDnsPreset = actualPrivateDnsPreset(privateDnsMode, privateDnsSpecifier)
    val shortDnsName = when {
        privateDnsMode != "hostname" -> "Нет"
        actualDnsPreset != null -> actualDnsPreset.substringBefore(" (").trim()
        else -> privateDnsSpecifier.ifBlank { "Нет" }
    }
    val isPrivateDnsBlocking = privateDnsMode == "hostname" && privateDnsSpecifier.isNotBlank()
    val isCustomDnsSelected = compatibilityState.dnsMode != com.rupleide.netfix.core.compat.TunnelDnsMode.System
    val versionName = remember(context) {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }
    val performOnboardingReset = {
        com.rupleide.netfix.core.debug.AppDebugManager.log("Выполнен сброс онбординга с перезапуском приложения")
        context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE)
            .edit()
            .putBoolean("onboarding_completed", false)
            .commit()
        val restartIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        if (restartIntent != null) {
            restartIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
            context.startActivity(restartIntent)
        }
        com.rupleide.netfix.core.debug.Journal.flush()
        java.lang.System.exit(0)
    }

    val tv = LocalIsTv.current
    var tvSection by remember { mutableIntStateOf(0) }
    val sectionListEntry = remember { FocusRequester() }
    val animationLevels = listOf(
        "Обычные" to "Все эффекты",
        "Упрощённые" to "Простой глобус на главной",
        "Выключены" to "Без анимаций и эффектов"
    )
    val animationLevel = when {
        performanceMode -> 2
        liteAnimations -> 1
        else -> 0
    }
    val groupTops = remember { mutableStateMapOf<SettingsGroup, Int>() }
    val animationsOn = com.rupleide.netfix.ui.main.rememberAnimationsEnabled()
    val currentStage by androidx.compose.runtime.rememberUpdatedState(stage)
    val chipBarPx = with(density) { 52.dp.roundToPx() }
    val pageTopPx = with(density) { 20.dp.roundToPx() }
    val chipPaddingPx = with(density) { 8.dp.roundToPx() }
    var chipBarTop by remember { mutableIntStateOf(Int.MAX_VALUE) }
    var viewportPx by remember { mutableIntStateOf(0) }
    var jumpedTo by remember { mutableStateOf<Pair<SettingsGroup, Int>?>(null) }
    val activeGroup by remember {
        derivedStateOf {
            val scrolled = settingsScroll.value
            val max = settingsScroll.maxValue
            val nearEnd = if (max > 0) ((scrolled.toFloat() / max - 0.6f) / 0.4f).coerceAtLeast(0f) else 0f
            val threshold = scrolled + (nearEnd * viewportPx * 0.8f).toInt()
            val jumped = jumpedTo
            when {
                jumped != null && jumped.second == scrolled -> jumped.first
                max > 0 && scrolled >= max - 12 -> SettingsGroup.entries.last()
                else -> SettingsGroup.entries.lastOrNull { (groupTops[it] ?: Int.MAX_VALUE) - chipBarPx - 24 <= threshold } ?: SettingsGroup.entries.first()
            }
        }
    }
    suspend fun scrollToGroup(group: SettingsGroup?) {
        val top = group?.let { (groupTops[it] ?: 0) - chipBarPx - with(density) { 8.dp.roundToPx() } } ?: 0
        if (animationsOn) settingsScroll.animateScrollTo(top.coerceAtLeast(0)) else settingsScroll.scrollTo(top.coerceAtLeast(0))
        jumpedTo = group?.let { it to settingsScroll.value }
    }
    LaunchedEffect(com.rupleide.netfix.data.settingsSectionRequestGlobal) {
        val section = com.rupleide.netfix.data.settingsSectionRequestGlobal ?: return@LaunchedEffect
        if (tv) {
            delay(500)
            tvSection = section
        } else {
            kotlinx.coroutines.withTimeoutOrNull(1_000L) {
                while (currentStage < 3) delay(30)
            }
            delay(80)
            scrollToGroup(SettingsGroup.entries.firstOrNull { it.section == section })
        }
        com.rupleide.netfix.data.settingsSectionRequestGlobal = null
    }

    val stableProxyRow: @Composable () -> Unit = {
        NfSwitchRow(
            title = "Режим стабильного прокси",
            subtitle = "Если прокси Telegram отключается",
            icon = Icons.Default.Timer,
            checked = tgProxyWakeLock,
            onCheckedChange = { checked ->
                BypassGuard.guarded {
                    tgProxyWakeLock = checked
                    sharedPrefs.edit().putBoolean("tg_proxy_wakelock_enabled", checked).apply()
                }
            }
        )
    }
    val autostartRow: @Composable () -> Unit = {
        NfSwitchRow(
            title = "Автозапуск",
            subtitle = "Запуск при загрузке устройства",
            icon = Icons.Default.PowerSettingsNew,
            checked = autostart,
            onCheckedChange = { checked ->
                autostart = checked
                TgProxyController.setAutostartEnabled(context, checked)
            }
        )
    }
    var logsOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val exitSection: @Composable () -> Unit = {
        NfSection(
            title = "Выключение",
            modifier = Modifier.nfEnter(if (tv) 9 else 1),
            note = if (tv) null else "При запуске в фоне NetFix сам не поднимется, если система его закроет."
        ) {
            if (!tv) {
                NfRow(
                    title = "Запустить в фоне и выйти",
                    subtitle = "Обход работает, приложение закрыто",
                    icon = Icons.Default.ExitToApp,
                    onClick = { showUnloadDialog = true },
                    trailing = { NfValueTrailing() }
                )
                NfDivider()
            }
            NfRow(
                title = "Полное закрытие",
                subtitle = if (tv) "Остановить все службы и выгрузить" else "Остановить всё и выйти",
                icon = if (tv) Icons.Default.ExitToApp else Icons.Default.PowerSettingsNew,
                onClick = { performFullExit() },
                trailing = { NfMiniButton("Выйти", onClick = { performFullExit() }) }
            )
        }
    }
    val autoUpdateRow: @Composable () -> Unit = {
        NfSwitchRow(
            title = "Автообновление",
            subtitle = "Автоматическая проверка обновлений в фоне",
            icon = Icons.Default.Update,
            checked = autoUpdate,
            onCheckedChange = { checked ->
                autoUpdate = checked
                UpdateManager.setAutoUpdateEnabled(context, checked)
            }
        )
    }
    val helperRow: @Composable () -> Unit = {
        NfRow(
            title = "Помощник",
            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.HELP_108,
            subtitle = "Проверит, что не так, и предложит исправления по одному",
            icon = Icons.Default.Help,
            onClick = { com.rupleide.netfix.data.helpOpenRequestGlobal = "" },
            trailing = { NfValueTrailing() }
        )
    }

    val sectionsContent: @Composable ColumnScope.((Int) -> Boolean) -> Unit = { shown ->
            if (tv && shown(0)) NfSection(
                title = "Запуск",
                modifier = Modifier.nfEnter(1),
                note = STABLE_PROXY_NOTE
            ) {
                NfRow(
                    title = "Режим работы",
                    subtitle = "Какие сервисы обходить",
                    iconPainter = painterResource(id = R.drawable.ic_bolt),
                    onClick = { BypassGuard.guarded { showBypassModeDialog = true } },
                    trailing = {
                        NfValueTrailing(
                            when (bypassMode) {
                                "telegram" -> "Telegram"
                                "youtube" -> "YouTube"
                                else -> "Telegram + YT"
                            }
                        )
                    }
                )
                NfDivider()
                NfRow(
                    title = "Обход приложений",
                    newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.SITES_108,
                    subtitle = when {
                        appsMode == AppListMode.AllExceptSelected && outsideApps.isNotEmpty() -> "Все, кроме отмеченных · ${outsideApps.size}"
                        !isSelectedAppsOnlyMode -> "Обход для всех приложений"
                        actualSelectedCount > 0 -> "Только нужные · выбрано $actualSelectedCount"
                        else -> "Выберите приложения, которые не открываются"
                    },
                    icon = Icons.Default.AppBlocking,
                    onClick = { showAppsScreen = true },
                    trailing = { NfValueTrailing() }
                )
                NfDivider()
                com.rupleide.netfix.ui.components.DiscordCheckRow()
                com.rupleide.netfix.ui.components.AutoSwitchRow()
                NfDivider()
                NfRow(
                    title = "Плеер YouTube",
                    subtitle = "Что открывает кнопка YouTube на главной",
                    iconPainter = painterResource(id = R.drawable.ic_youtube),
                    newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TV_YOUTUBE_107,
                    onClick = { showYoutubePlayerSheet = true },
                    trailing = { NfValueTrailing(if (youtubePlayerMode == "smarttube") "SmartTube" else youtubeClientLabel) }
                )
                NfDivider()
                stableProxyRow()
            }

            if (shown(1)) NfSection(
                title = if (tv) "Система" else "Запуск",
                modifier = Modifier.nfEnter(2),
                note = if (tv) null else STABLE_PROXY_NOTE
            ) {
                autostartRow()
                if (autostart && tv && com.rupleide.netfix.core.compat.CompatibilityManager.accessibilityAutostartEnabled(sharedPrefs)) {
                    NfDivider()
                    val openAccessibility = {
                        val intent = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                        Unit
                    }
                    NfRow(
                        title = "Быстрый автозапуск",
                        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TV_REMOTE_107,
                        subtitle = if (accessibilityAutostartOn) "NetFix запустится сразу после включения ТВ"
                            else "Включите «NetFix: быстрый автозапуск» в «Специальных возможностях», и NetFix будет запускаться сразу после включения ТВ",
                        icon = Icons.Default.Tv,
                        onClick = openAccessibility,
                        trailing = {
                            if (accessibilityAutostartOn) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Nf.GreenText, modifier = Modifier.size(18.dp))
                                    Text("Включено", color = Nf.GreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                NfMiniButton("Включить", onClick = openAccessibility)
                            }
                        }
                    )
                }
                NfDivider()
                NfSwitchRow(
                    title = "Автоподключение",
                    subtitle = "Подключаться при открытии приложения",
                    icon = Icons.Default.Link,
                    checked = autoConnect,
                    onCheckedChange = { checked ->
                        autoConnect = checked
                        sharedPrefs.edit().putBoolean("auto_connect_on_start", checked).apply()
                    }
                )
                NfDivider()
                NfSwitchRow(
                    title = "Открыть Telegram при подключении",
                    subtitle = "Применять настройки прокси автоматически",
                    icon = Icons.Default.Send,
                    checked = openTgOnConnect,
                    onCheckedChange = { checked ->
                        openTgOnConnect = checked
                        sharedPrefs.edit().putBoolean("open_tg_on_connect", checked).apply()
                    }
                )
                NfDivider()
                if (tv) autoUpdateRow() else stableProxyRow()
            }

            if (stage >= 1) {
                if (shown(2)) NfSection(
                    title = "Батарея и разрешения",
                    modifier = Modifier.nfEnter(3),
                    note = if (tv) "При запуске в фоне NetFix сам не поднимется, если система его закроет." else null
                ) {
                    NfRow(
                        title = "Оптимизация батареи",
                        subtitle = "Неограниченная фоновая работа",
                        icon = Icons.Default.BatteryChargingFull,
                        onClick = if (isBatteryIgnored) null else ({ VendorAutoStartHelper.requestIgnoreBatteryOptimization(context) }),
                        trailing = {
                            if (isBatteryIgnored) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = null, tint = Nf.GreenText, modifier = Modifier.size(18.dp))
                                    Text("Разрешено", color = Nf.GreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                NfMiniButton("Разрешить", onClick = { VendorAutoStartHelper.requestIgnoreBatteryOptimization(context) })
                            }
                        }
                    )
                    if (vendorIntent != null) {
                        NfDivider()
                        NfRow(
                            title = if (tv) "Автозапуск (вендор)" else "Автозапуск в настройках телефона",
                            subtitle = "Системные настройки фоновой работы",
                            icon = Icons.Default.Settings,
                            onClick = { VendorAutoStartHelper.openVendorAutoStartSettings(context) },
                            trailing = { NfMiniButton("Настроить", onClick = { VendorAutoStartHelper.openVendorAutoStartSettings(context) }) }
                        )
                    }
                    if (tv) {
                        NfDivider()
                        NfRow(
                            title = "Запустить в фоне и выйти",
                            subtitle = "Запустит обход и закроет приложение",
                            icon = Icons.Default.ExitToApp,
                            onClick = { showUnloadDialog = true },
                            trailing = { NfMiniButton("Запуск", onClick = { showUnloadDialog = true }) }
                        )
                    }
                }
            }

            if (stage >= 1) {
                if (shown(3)) NfSection(title = if (tv) "Интерфейс" else "Вид и обновления", modifier = Modifier.nfEnter(4)) {
                    if (!tv) {
                        autoUpdateRow()
                        NfDivider()
                    }
                    NfRow(
                        title = "Анимации",
                        subtitle = "Меньше анимаций, меньше нагрев",
                        icon = Icons.Default.Animation,
                        onClick = { showAnimationsSheet = true },
                        trailing = { NfValueTrailing(animationLevels[animationLevel].first) }
                    )
                    NfDivider()
                    NfSwitchRow(
                        title = "Новогодняя тема",
                        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.NEW_YEAR_108,
                        subtitle = "Снег и гирлянда на главном экране",
                        icon = Icons.Default.AcUnit,
                        checked = com.rupleide.netfix.ui.newyear.NewYear.on,
                        onCheckedChange = { com.rupleide.netfix.ui.newyear.NewYear.set(sharedPrefs, it) }
                    )
                    NfDivider()
                    NfSwitchRow(
                        title = "Показывать QR-коды",
                        subtitle = if (isTv) "Включено автоматически для Смарт ТВ" else "Вместе со ссылками",
                        icon = Icons.Default.QrCode,
                        enabled = !isTv,
                        checked = qrCodesEnabled,
                        onCheckedChange = { checked ->
                            qrCodesEnabled = checked
                            sharedPrefs.edit().putBoolean("qr_codes_enabled", checked).apply()
                        }
                    )
                    if (isTv) {
                        NfDivider()
                        val railPinned = com.rupleide.netfix.ui.components.rememberTvRailPinned()
                        NfSwitchRow(
                            title = "Меню слева всегда открыто",
                            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TV_REMOTE_107,
                            subtitle = if (railPinned) "Меню не прячется" else "Меню прячется, если 15 секунд им не пользоваться",
                            icon = Icons.Default.Menu,
                            checked = railPinned,
                            onCheckedChange = { checked ->
                                sharedPrefs.edit().putBoolean(com.rupleide.netfix.ui.components.TV_RAIL_PINNED_KEY, checked).apply()
                            }
                        )
                    }
                }
            }

            if (!tv || stage >= 2) {
                if (shown(4)) NfSection(
                    title = "DNS",
                    modifier = Modifier.nfEnter(5),
                    note = "DNS внутри туннеля работает только в NetFix. Маршрутизация DNS действует на ${if (tvSingleFocus) "всю приставку" else "весь телефон"} и отключает DNS внутри туннеля."
                ) {
                    TunnelDnsRows(compatibilityState, showSecure = tv)
                    NfDivider()
                    NfRow(
                        title = "Маршрутизация DNS",
                        subtitle = if (tvSingleFocus) "Частный DNS на всю приставку" else "Частный DNS на весь телефон",
                        icon = if (tv) Icons.Default.Dns else Icons.Default.AltRoute,
                        onClick = {
                            BypassGuard.guarded {
                                com.rupleide.netfix.core.debug.AppDebugManager.log("Открыт диалог выбора DNS-серверов")
                                showDnsDialog = true
                            }
                        },
                        trailing = { NfValueTrailing(shortDnsName) }
                    )
                    if (tv) DnsCatalogRow()
                    if (isPrivateDnsBlocking && isCustomDnsSelected) {
                        val warnShape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .fillMaxWidth()
                                .height(88.dp)
                                .nfTvFocus(corner = 16.dp, grow = 1.03f)
                                .clip(warnShape)
                                .background(Nf.Yellow.copy(alpha = 0.10f))
                                .border(1.dp, Nf.Yellow.copy(alpha = 0.35f), warnShape)
                                .clickable {
                                    com.rupleide.netfix.core.PrivateDnsSettings.open(context)
                                }
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Nf.Yellow, modifier = Modifier.size(22.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Частный DNS Android включён",
                                    color = Nf.Yellow,
                                    fontSize = 14.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Он важнее DNS внутри туннеля. Чтобы работал DNS туннеля, выберите в настройках «Отключено».",
                                    color = Nf.TextSub,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            NfValueTrailing()
                        }
                    }
                }
            }

            if (stage >= 2) {
                if (shown(5)) NfSection(
                    title = "Совместимость",
                    modifier = Modifier.nfEnter(6),
                    note = if (compatibilityState.usesEverythingNew) "Всё новое из этой версии уже включено. Обычно здесь ничего менять не нужно." else null
                ) {
                    CompatibilitySettingsRows(compatibilityState, onVideoServers = { showVideoServers = true }) {
                        NfDivider()
                        NfSwitchRow(
                            title = "Обход через root",
                            subtitle = "Нужен root. Работает без VPN, только для выбранных приложений и IPv4. DNS для нейросетей с ним не работает",
                            icon = Icons.Default.Settings,
                            checked = rootMode,
                            onCheckedChange = { checked ->
                                if (ServiceManager.isAlive) {
                                    android.widget.Toast.makeText(context,
                                        "Сначала остановите обход кнопкой в приложении или уведомлении",
                                        android.widget.Toast.LENGTH_LONG).show()
                                    return@NfSwitchRow
                                }
                                BypassGuard.guarded {
                                    rootMode = checked
                                    sharedPrefs.edit().putBoolean("byedpi_root_mode", checked).apply()
                                    if (checked) {
                                        appsMode = AppListMode.SelectedAppsOnly
                                        sharedPrefs.setAppListMode(AppListMode.SelectedAppsOnly)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            if (!tv && shown(8)) exitSection()

            if (stage >= 2) {
                if (shown(6)) NfSection(
                    title = "Экспорт и импорт",
                    modifier = Modifier.nfEnter(7),
                    note = if (tv) "В файле все способы, их названия, выбор и результаты проверки для Wi-Fi и мобильной сети. Его можно загрузить на другом телефоне." else null
                ) {
                    NfRow(
                        title = "Экспорт всех данных",
                        subtitle = if (tv) "Способы, названия и результаты для Wi-Fi и мобильной сети" else "Способы, их названия и результаты",
                        icon = Icons.Default.Upload,
                        onClick = { runExport() },
                        trailing = { if (tv) NfMiniButton("Экспорт", onClick = { runExport() }) else NfValueTrailing() }
                    )
                    NfDivider()
                    NfRow(
                        title = "Импорт данных",
                        subtitle = if (tv) "Файл экспорта NetFix" else "Из файла NetFix, в том числе с другого телефона",
                        icon = Icons.Default.Download,
                        onClick = { runImport() },
                        trailing = { if (tv) NfMiniButton("Импорт", onClick = { runImport() }) else NfValueTrailing() }
                    )
                }
            }

            if (stage >= 3) {
                if (shown(7)) {
                    val journalRows: @Composable () -> Unit = {
                    if (com.rupleide.netfix.core.debug.AppDebugManager.alwaysOn) {
                        NfRow(
                            title = "Запись логов",
                            subtitle = "Всегда включена в этой сборке. Логи хранятся на устройстве",
                            icon = Icons.Default.BugReport
                        )
                    } else {
                        NfSwitchRow(
                            title = "Запись логов",
                            subtitle = "Поможет понять, почему что-то не работает",
                            icon = Icons.Default.BugReport,
                            checked = debugEnabled,
                            onCheckedChange = { checked ->
                                debugEnabled = checked
                                com.rupleide.netfix.core.debug.AppDebugManager.setEnabled(context, checked)
                            }
                        )
                    }
                    NfDivider()
                    NfRow(
                        title = "Просмотр логов",
                        subtitle = "История событий и логов приложения",
                        icon = Icons.Default.Description,
                        onClick = { showDebugMenuDialog = true },
                        trailing = { NfValueTrailing() }
                    )
                    }
                    val supportRow: @Composable () -> Unit = {
                    NfRow(
                        title = "Диагностика для поддержки",
                        subtitle = "Файл с настройками сети и ошибками. Адреса и ключи скрыты",
                        icon = Icons.Default.Share,
                        onClick = { showDiagnosticsSheet = true },
                        trailing = { NfValueTrailing() }
                    )
                    }
                    val testingRows: @Composable () -> Unit = {
                    if (tv || com.rupleide.netfix.BuildConfig.BUILD_TYPE != "release") NfDivider()
                    if (com.rupleide.netfix.BuildConfig.BUILD_TYPE != "release") {
                    NfRow(
                        title = "Проверка видео YouTube",
                        subtitle = "Проверит сервер видео напрямую и через NetFix, сам включит NetFix, если он выключен. Результат попадёт в диагностику",
                        icon = Icons.Default.PlayCircle,
                        onClick = {
                            val appContext = context.applicationContext
                            if (com.rupleide.netfix.core.debug.VideoCheck.isRunning) return@NfRow
                            if (!com.rupleide.netfix.core.debug.AppDebugManager.isLoggingEnabled()) {
                                debugEnabled = true
                                com.rupleide.netfix.core.debug.AppDebugManager.setEnabled(appContext, true)
                            }
                            android.widget.Toast.makeText(appContext, "Проверяю видео, это займёт до минуты", android.widget.Toast.LENGTH_SHORT).show()
                            Thread {
                                com.rupleide.netfix.core.debug.VideoCheck.run(appContext)
                                android.os.Handler(android.os.Looper.getMainLooper()).post {
                                    android.widget.Toast.makeText(appContext, "Готово. Теперь нажмите «Диагностика для поддержки»", android.widget.Toast.LENGTH_LONG).show()
                                }
                            }.start()
                        },
                        trailing = { NfValueTrailing() }
                    )
                    NfDivider()
                    NfRow(
                        title = "Глубокий подбор способа",
                        subtitle = if (com.rupleide.netfix.core.dpibypass.DeepTune.isRunning) com.rupleide.netfix.core.dpibypass.DeepTune.progress + ". Нажмите, чтобы остановить\n" + com.rupleide.netfix.core.dpibypass.DeepTune.reportText else if (com.rupleide.netfix.core.dpibypass.DeepTune.progress.isNotBlank()) com.rupleide.netfix.core.dpibypass.DeepTune.progress + "\n" + com.rupleide.netfix.core.dpibypass.DeepTune.reportText else "Ищет способ лучше текущего, 5–10 минут. Если не найдёт, оставит ваш",
                        icon = Icons.Default.PlayCircle,
                        onClick = {
                            if (com.rupleide.netfix.core.dpibypass.DeepTune.isRunning) {
                                com.rupleide.netfix.core.dpibypass.DeepTune.stop()
                            } else {
                                if (!com.rupleide.netfix.core.debug.AppDebugManager.isLoggingEnabled()) {
                                    debugEnabled = true
                                    com.rupleide.netfix.core.debug.AppDebugManager.setEnabled(context.applicationContext, true)
                                }
                                com.rupleide.netfix.core.dpibypass.DeepTune.start(context)
                            }
                        },
                        trailing = { NfValueTrailing() }
                    )
                    val canRevertTune = com.rupleide.netfix.core.dpibypass.DeepTune.hasPrevious(context)
                    if (tv || canRevertTune) NfDivider()
                    if (canRevertTune) {
                        NfRow(
                            title = "Вернуть способ до глубокого подбора",
                            subtitle = "Вернёт тот, что стоял раньше",
                            icon = Icons.Default.PlayCircle,
                            onClick = { com.rupleide.netfix.core.dpibypass.DeepTune.revert(context) },
                            trailing = { NfValueTrailing() }
                        )
                        if (tv) NfDivider()
                    }
                    }
                    }
                    NfSection(title = if (tv) "Отладка" else "Логи и диагностика", modifier = Modifier.nfEnter(8)) {
                        if (tv) {
                            journalRows()
                            NfDivider()
                            supportRow()
                            NfDivider()
                            NfRow(
                                title = "Проверить серверы видео",
                                newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.FIXES_108,
                                subtitle = "Какие серверы YouTube назначил вашей сети и открываются ли они",
                                icon = Icons.Default.PlayCircle,
                                onClick = { showVideoServers = true },
                                trailing = { NfValueTrailing() }
                            )
                            testingRows()
                            helperRow()
                        } else {
                            val logsShown = logsOpen || com.rupleide.netfix.core.dpibypass.DeepTune.isRunning
                            supportRow()
                            NfDivider()
                            com.rupleide.netfix.ui.components.NfFoldRow(
                                title = "Дополнительно",
                                subtitle = "Запись и просмотр логов",
                                open = logsShown,
                                onToggle = { logsOpen = !logsOpen }
                            )
                            com.rupleide.netfix.ui.components.NfFold(logsShown) {
                                Column {
                                    NfDivider()
                                    journalRows()
                                    testingRows()
                                }
                            }
                        }
                    }
                }
            }

            if (tv && shown(8)) exitSection()

            if (stage >= 3) {
                if (shown(8)) NfSection(
                    title = "Сброс",
                    titleColor = Nf.RedText,
                    borderColor = Nf.Red.copy(alpha = 0.25f),
                    modifier = Modifier.nfEnter(10)
                ) {
                    NfRow(
                        title = "Сброс приложения",
                        subtitle = "Полная очистка или с сохранением тестов",
                        icon = Icons.Default.Refresh,
                        iconTint = Nf.RedText,
                        iconBackground = Nf.Red.copy(alpha = 0.12f),
                        modifier = Modifier.focusProperties { down = navBarFocusRequester },
                        onClick = {
                            com.rupleide.netfix.core.debug.AppDebugManager.log("Открыт диалог сброса приложения")
                            showResetDialog = true
                        },
                        trailing = {
                            NfMiniButton("Сбросить", style = NfButtonStyle.Danger, onClick = {
                                com.rupleide.netfix.core.debug.AppDebugManager.log("Открыт диалог сброса приложения")
                                showResetDialog = true
                            })
                        }
                    )
                }
            }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Nf.Bg),
        contentAlignment = Alignment.TopCenter
    ) {
        if (tv) {
            NfTvTwoPane(
                modifier = Modifier.focusProperties { canFocus = !showAppsScreen },
                title = "Настройки",
                rightTitle = settingsChips[tvSection],
                hideSectionTitles = true,
                leftEntry = sectionListEntry,
                rightScroll = settingsScroll,
                left = {
                    settingsChips.forEachIndexed { index, label ->
                        NfTvSectionItem(
                            label = label,
                            iconRes = settingsChipIcons[index],
                            selected = tvSection == index,
                            onFocus = { tvSection = index },
                            modifier = if (index == tvSection) {
                                Modifier.focusRequester(focusRequester).focusRequester(sectionListEntry)
                            } else {
                                Modifier
                            },
                            danger = index == settingsChips.lastIndex
                        )
                    }
                    Text(
                        text = "NetFix $versionName · сохраняется сразу",
                        color = Nf.TextSub,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                right = { sectionsContent { it == tvSection } }
            )
        } else {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = if (isLandscape) 820.dp else 500.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .onSizeChanged { viewportPx = it.height }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(settingsScroll)
                    .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = navOverlayReserve + 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                NfScreenTitle("Настройки", Modifier.nfEnter(0))
                Spacer(
                    modifier = Modifier
                        .height(36.dp)
                        .onGloballyPositioned { chipBarTop = it.positionInParent().y.toInt() + pageTopPx - chipPaddingPx }
                )
                val tiles = listOf<@Composable (Modifier) -> Unit>(
                    { m ->
                        SettingsTile(
                            title = "Нейросети",
                            value = "Разблокировать ChatGPT и Gemini",
                            icon = Icons.Default.AutoAwesome,
                            modifier = m,
                            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.AI_108,
                            onClick = { com.rupleide.netfix.core.help.AiUnlock.start(context) }
                        )
                    },
                    { m ->
                        SettingsTile(
                            title = "Помощник",
                            value = "Найдёт, что не так, и починит",
                            icon = Icons.Default.Help,
                            modifier = m,
                            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.HELP_108,
                            onClick = { com.rupleide.netfix.data.helpOpenRequestGlobal = "" }
                        )
                    }
                )
                aggressiveFirmware?.let { firmware ->
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !tgProxyWakeLock && !isStableProxyHintDismissed,
                        enter = androidx.compose.animation.EnterTransition.None,
                        exit = if (animationsOn) {
                            androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(280)) +
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180))
                        } else {
                            androidx.compose.animation.ExitTransition.None
                        },
                        modifier = Modifier.nfEnter(2)
                    ) {
                            com.rupleide.netfix.ui.components.StableProxyHintCard(
                                firmware = firmware,
                                onEnable = {
                                    BypassGuard.guarded {
                                        tgProxyWakeLock = true
                                        sharedPrefs.edit().putBoolean("tg_proxy_wakelock_enabled", true).apply()
                                    }
                                },
                                onDismiss = {
                                    isStableProxyHintDismissed = true
                                    sharedPrefs.edit().putBoolean(com.rupleide.netfix.ui.components.STABLE_PROXY_HINT_DISMISSED_KEY, true).apply()
                                }
                            )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val mainShape = RoundedCornerShape(24.dp)
                    Column(
                        modifier = Modifier
                            .nfEnter(2)
                            .fillMaxWidth()
                            .clip(mainShape)
                            .nfCardGlow(reach = 280.dp)
                            .border(1.dp, Nf.Line, mainShape)
                            .padding(6.dp)
                    ) {
                        NfRow(
                            title = "Режим работы",
                            subtitle = when (bypassMode) {
                                "telegram" -> "Открывает только Telegram"
                                "youtube" -> "Открывает только YouTube и Discord"
                                else -> "Открывает YouTube, Discord и Telegram"
                            },
                            icon = Icons.Default.Public,
                            modifier = Modifier.focusRequester(focusRequester),
                            onClick = { BypassGuard.guarded { showBypassModeDialog = true } },
                            trailing = { SettingsChevron() }
                        )
                        NfDivider()
                        if (bypassMode != "telegram" && com.rupleide.netfix.core.dpibypass.WarpBackup.supportedHere()) {
                            com.rupleide.netfix.ui.components.CloudflareSwitchRow()
                            NfDivider()
                        }
                        NfRow(
                            title = "Обход приложений",
                            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.SITES_108,
                            subtitle = when {
                                appsMode == AppListMode.AllExceptSelected && outsideApps.isNotEmpty() -> "Все, кроме ${outsideApps.size}"
                                !isSelectedAppsOnlyMode -> "Для всех приложений"
                                actualSelectedCount > 0 -> "Выбрано $actualSelectedCount"
                                else -> "Ничего не выбрано"
                            },
                            icon = Icons.Default.AppBlocking,
                            onClick = { showAppsScreen = true },
                            trailing = { SettingsChevron() }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        tiles.forEachIndexed { column, tile -> tile(Modifier.weight(1f).fillMaxHeight().nfEnter(3 + column)) }
                    }
                }
                androidx.compose.runtime.CompositionLocalProvider(
                    com.rupleide.netfix.ui.components.LocalNfScrollToHighlight provides true
                ) {
                    SettingsGroup.entries.forEach { group ->
                        Column(
                            modifier = Modifier.onGloballyPositioned { groupTops[group] = it.positionInParent().y.toInt() + pageTopPx },
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (stage >= group.stage) sectionsContent { it == group.section }
                        }
                    }
                }
                if (stage >= 3) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("NetFix $versionName", color = Nf.Muted, fontSize = 12.sp, lineHeight = 16.sp)
                        Text("Настройки сохраняются сразу", color = Nf.Muted, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }
            if (chipBarTop != Int.MAX_VALUE) {
                val chipsScroll = rememberScrollState()
                val chipLefts = remember { mutableStateMapOf<SettingsGroup, Int>() }
                val chipMargin = with(density) { 40.dp.roundToPx() }
                LaunchedEffect(activeGroup) {
                    val left = activeGroup?.let { chipLefts[it] } ?: 0
                    val target = (left - chipMargin).coerceAtLeast(0)
                    if (animationsOn) chipsScroll.animateScrollTo(target) else chipsScroll.scrollTo(target)
                }
                Row(
                    modifier = Modifier
                        .offset { IntOffset(0, maxOf(chipBarTop - settingsScroll.value, 0)) }
                        .nfEnter(1)
                        .fillMaxWidth()
                        .background(Nf.Bg)
                        .horizontalScroll(chipsScroll)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingsGroup.entries.forEach { group ->
                        SettingsChip(
                            label = group.chip,
                            selected = group == activeGroup,
                            modifier = Modifier.onGloballyPositioned { chipLefts[group] = it.positionInParent().x.toInt() },
                            onClick = { scope.launch { scrollToGroup(group) } }
                        )
                    }
                }
            }
        }
        }

        NfCornerAura(Nf.Bright.copy(alpha = 0.056f))

        val appsScreenContent: @Composable () -> Unit = {
            AppBypassScreen(
                mode = appsMode,
                exceptAvailable = com.rupleide.netfix.core.compat.CompatibilityManager.allExceptAppsEnabled(sharedPrefs),
                sitesAvailable = com.rupleide.netfix.core.compat.CompatibilityManager.siteListEnabled(sharedPrefs),
                onModeChange = { chosen ->
                    if (chosen == appsMode) return@AppBypassScreen
                    if (rootMode && chosen != AppListMode.SelectedAppsOnly) {
                        android.widget.Toast.makeText(context, "Root: выберите приложения для обхода", android.widget.Toast.LENGTH_LONG).show()
                        return@AppBypassScreen
                    }
                    appsMode = chosen
                    sharedPrefs.setAppListMode(chosen)
                    if (ServiceManager.isConnected) {
                        ServiceManager.restart(context, Mode.VPN)
                    }
                },
                installedApps = installedApps,
                systemApps = systemApps,
                loaded = appsLoaded,
                failed = appsFailed,
                selectedApps = if (appsMode == AppListMode.AllExceptSelected) outsideApps else selectedApps,
                promotedApps = when {
                    appsMode == AppListMode.AllExceptSelected -> com.rupleide.netfix.core.dpibypass.suggestedExcludedApps
                    com.rupleide.netfix.core.compat.CompatibilityManager.moreBypassAppsEnabled(sharedPrefs) ->
                        com.rupleide.netfix.core.dpibypass.optionalBypassApps
                    else -> emptySet()
                },
                onExclude = { packages ->
                    outsideApps = outsideApps + packages
                    sharedPrefs.setExcludedApps(outsideApps)
                },
                tvLauncher = tvLauncherOffer,
                onTvLauncherAnswer = { launcher, add ->
                    com.rupleide.netfix.core.dpibypass.AppTvLauncher.rememberOffered(sharedPrefs)
                    tvLauncherOffer = null
                    if (add) {
                        selectedApps = selectedApps + launcher
                        sharedPrefs.edit().putStringSet("selected_apps", selectedApps.toMutableSet()).apply()
                        if (ServiceManager.isConnected) ServiceManager.restart(context, Mode.VPN)
                    }
                },
                onSitesChanged = {
                    if (ServiceManager.isConnected) ServiceManager.restart(context, Mode.VPN)
                },
                onToggle = { pkg ->
                    if (appsMode == AppListMode.AllExceptSelected) {
                        outsideApps = if (pkg in outsideApps) outsideApps - pkg else outsideApps + pkg
                        sharedPrefs.setExcludedApps(outsideApps)
                        return@AppBypassScreen
                    }
                    val newSet = selectedApps.toMutableSet()
                    val nowSelected = newSet.add(pkg)
                    if (!nowSelected) newSet.remove(pkg)
                    selectedApps = newSet
                    sharedPrefs.edit().putStringSet("selected_apps", newSet).apply()
                    sharedPrefs.rememberAiAppChoice(pkg, nowSelected)
                },
                onPickPopular = {
                    val newSet = selectedApps + com.rupleide.netfix.core.dpibypass.defaultYoutubeApps + com.rupleide.netfix.core.dpibypass.extraBypassApps + sharedPrefs.aiAppsToAdd()
                    selectedApps = newSet
                    sharedPrefs.edit().putStringSet("selected_apps", newSet).apply()
                },
                onRetry = { appsReloadKey += 1 },
                onBack = { showAppsScreen = false },
                modifier = Modifier.fillMaxSize()
            )
        }
        AnimatedVisibility(
            visible = showAppsScreen,
            enter = slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(260)),
            exit = slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 3 } + fadeOut(tween(200))
        ) {
            appsScreenContent()
        }
    }

    val systemInfo = remember(showDebugMenuDialog) { if (showDebugMenuDialog) com.rupleide.netfix.core.debug.AppDebugManager.generateSystemInfoDump(context) else "" }
    val logsList = remember(showDebugMenuDialog) { if (showDebugMenuDialog) com.rupleide.netfix.core.debug.AppDebugManager.getLogs() else emptyList() }
    val clipboardManager = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager

    com.rupleide.netfix.ui.components.NfBottomSheet(
        visible = showYoutubePlayerSheet,
        onDismiss = { showYoutubePlayerSheet = false },
        icon = Icons.Default.Settings,
        title = "Плеер YouTube",
        subtitle = "Что открывать на главном экране",
        closeLabel = "Закрыть"
    ) { entry ->
        val customPlayerChosen = youtubePlayerMode == "official" && com.rupleide.netfix.core.YoutubeClient.chosenPackage(context) != null
        Text(
            text = "Сейчас выбран: " + when {
                youtubePlayerMode == "smarttube" -> "SmartTube"
                customPlayerChosen -> youtubeClientLabel
                else -> "официальный YouTube"
            },
            color = Nf.TextSub,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = entry(0)
        )
        NfButton(
            text = "Официальный YouTube",
            style = if (youtubePlayerMode == "official" && !customPlayerChosen) NfButtonStyle.Tinted else NfButtonStyle.Secondary,
            modifier = entry(1),
            onClick = {
                sharedPrefs.edit()
                    .putString("youtube_mode", "official")
                    .putBoolean("yt_check_done", true)
                    .putBoolean("yt_check_failed", false)
                    .putBoolean("yt_check_pending", false)
                    .apply()
                com.rupleide.netfix.core.YoutubeClient.choose(context, null)
                youtubeClientLabel = com.rupleide.netfix.core.YoutubeClient.buttonLabel(context)
                youtubePlayerMode = "official"
                showYoutubePlayerSheet = false
            }
        )
        if (customPlayerChosen) {
            NfButton(
                text = youtubeClientLabel,
                style = NfButtonStyle.Tinted,
                modifier = entry(4),
                onClick = { showYoutubePlayerSheet = false }
            )
        }
        NfButton(
            text = "SmartTube",
            style = if (youtubePlayerMode == "smarttube") NfButtonStyle.Tinted else NfButtonStyle.Secondary,
            modifier = entry(2),
            onClick = {
                sharedPrefs.edit()
                    .putString("youtube_mode", "smarttube")
                    .putBoolean("yt_check_done", true)
                    .putBoolean("yt_check_pending", false)
                    .apply()
                youtubePlayerMode = "smarttube"
                showYoutubePlayerSheet = false
            }
        )
        NfButton(
            text = "Другое приложение…",
            style = NfButtonStyle.Secondary,
            modifier = entry(5),
            onClick = {
                showYoutubePlayerSheet = false
                youtubeClientSheetOpensPicker = true
                showYoutubeClientSheet = true
            }
        )
        NfButton(
            text = "Проверить YouTube заново",
            style = NfButtonStyle.Secondary,
            modifier = entry(3),
            onClick = {
                sharedPrefs.edit()
                    .putString("youtube_mode", "smarttube")
                    .putBoolean("yt_check_done", false)
                    .putBoolean("yt_check_failed", false)
                    .putBoolean("yt_check_pending", false)
                    .putBoolean("yt_check_open_now", true)
                    .apply()
                youtubePlayerMode = "smarttube"
                showYoutubePlayerSheet = false
                com.rupleide.netfix.data.onNavigateToTab?.invoke(0)
            }
        )
    }

    if (!tv) com.rupleide.netfix.ui.components.AiUnlockSheet(
        onChanged = {
            selectedApps = sharedPrefs.selectedAppsWithDefaults()
            compatibilityState.reload()
        },
        onOpenModes = { showBypassModeDialog = true },
        onPhoneDns = { dnsInstructionPreset = it }
    )

    com.rupleide.netfix.ui.components.YoutubeClientSheet(
        visible = showYoutubeClientSheet,
        opensPicker = youtubeClientSheetOpensPicker,
        onDismiss = {
            showYoutubeClientSheet = false
            youtubeClientSheetOpensPicker = false
        },
        onChosen = {
            youtubePlayerMode = "official"
            selectedApps = sharedPrefs.selectedAppsWithDefaults()
            youtubeClientLabel = com.rupleide.netfix.core.YoutubeClient.buttonLabel(context)
        }
    )

    com.rupleide.netfix.ui.components.NfBottomSheet(
        visible = showAnimationsSheet,
        onDismiss = { showAnimationsSheet = false },
        icon = Icons.Default.Animation,
        title = "Анимации",
        subtitle = animationLevels[animationLevel].second,
        closeLabel = "Закрыть"
    ) { entry ->
        animationLevels.forEachIndexed { index, level ->
            NfButton(
                text = level.first,
                style = if (index == animationLevel) NfButtonStyle.Tinted else NfButtonStyle.Secondary,
                modifier = entry(index),
                onClick = {
                    performanceMode = index == 2
                    performanceModeGlobal = index == 2
                    val edit = sharedPrefs.edit().putBoolean("performance_mode", index == 2)
                    if (index != 2) {
                        liteAnimations = index == 1
                        edit.putBoolean(com.rupleide.netfix.ui.main.LITE_ANIMATIONS_KEY, index == 1)
                    }
                    edit.apply()
                    showAnimationsSheet = false
                }
            )
        }
    }

    val makeDiagnostics: (Boolean) -> Unit = { share ->
        showDiagnosticsSheet = false
        val appContext = context.applicationContext
        android.widget.Toast.makeText(appContext, "Проверяю видео YouTube, это займёт до 20 секунд", android.widget.Toast.LENGTH_LONG).show()
        Thread {
            val message = if (share) {
                com.rupleide.netfix.core.debug.DiagnosticReport.shareOrSave(appContext)
            } else {
                com.rupleide.netfix.core.debug.DiagnosticReport.save(appContext)
            }
            if (message != null) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    android.widget.Toast.makeText(appContext, message, android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }
    com.rupleide.netfix.ui.components.NfBottomSheet(
        visible = showDiagnosticsSheet,
        onDismiss = { showDiagnosticsSheet = false },
        icon = Icons.Default.Share,
        title = "Диагностика",
        subtitle = "Файл для поддержки. Адреса и ключи скрыты",
        closeLabel = "Закрыть"
    ) { entry ->
        NfButton("Отправить", style = NfButtonStyle.Secondary, modifier = entry(0), onClick = { makeDiagnostics(true) })
        NfButton("Сохранить в «Загрузки»", style = NfButtonStyle.Secondary, modifier = entry(1), onClick = { makeDiagnostics(false) })
    }

    com.rupleide.netfix.ui.components.VideoServersSheet(visible = showVideoServers, onDismiss = { showVideoServers = false })
    NetFixLogsSheet(
        visible = showDebugMenuDialog,
        onDismissRequest = { showDebugMenuDialog = false },
        icon = R.drawable.ic_info,
        title = "Логи отладки",
        subtitle = "Что происходило с последнего запуска. Прошлые запуски и сбои есть в «Диагностике для поддержки».",
        systemInfo = systemInfo,
        logsList = logsList,
        onCopy = {
            val text = com.rupleide.netfix.core.debug.DiagnosticMasker.mask(systemInfo + "\n" + logsList.joinToString("\n"))
            val clip = android.content.ClipData.newPlainText("NetFix Logs", text)
            clipboardManager.setPrimaryClip(clip)
            android.widget.Toast.makeText(context, "Логи скопированы", android.widget.Toast.LENGTH_SHORT).show()
        },
        onClear = {
            com.rupleide.netfix.core.debug.AppDebugManager.clear(context)
            showDebugMenuDialog = false
            android.widget.Toast.makeText(context, "Логи очищены", android.widget.Toast.LENGTH_SHORT).show()
        }
    )

    val dnsList = listOf(
        "Стандартный (Отключено)",
        "WLRus DNS (ChatGPT / Gemini)",
        "Comss.one DNS (dns.comss.one)",
        "Geohide DNS (dns.geohide.ru)",
        "AstraCat DNS (dns.astracat.network)",
        "Dagami DNS (ChatGPT / Gemini)",
        "NullsProxy DNS (dns.nullsproxy.com)",
        "Supercell Xbox DNS (supercell.xbox-dns.ru)",
        "Cloudflare Secure DNS",
        "Google Public DNS",
        "AdGuard DNS (Блокировка рекламы)"
    )

    val privateDnsChoices = dnsList.map { preset ->
        val hostname = dnsHostnameFor(preset)
        TunnelDnsChoice(
            key = "private:$preset",
            label = preset.substringBefore(" (").trim(),
            address = hostname ?: "Частный DNS выключен",
            selected = preset == actualDnsPreset.orEmpty(),
            systemDns = hostname == null,
            encrypted = hostname != null,
            server = { listOfNotNull(hostname) }
        )
    }
    TunnelDnsSheet(
        visible = showDnsDialog,
        choices = privateDnsChoices,
        title = "Маршрутизация DNS",
        sortPrefKey = "private_dns_sort_keys",
        checkWithoutNetFix = true,
        onClose = { showDnsDialog = false },
        onSelect = { picked ->
            val preset = dnsList.first { "private:$it" == picked.key }
            selectedDnsPreset = preset
            context.getSharedPreferences(
                context.packageName + "_preferences",
                android.content.Context.MODE_PRIVATE
            ).edit().putString("custom_dns_preset", preset).apply()
            showDnsDialog = false
            dnsInstructionPreset = preset
        }
    )

    val dnsInstructionHostname = dnsInstructionPreset?.let {
        dnsHostnameFor(it) ?: com.rupleide.netfix.core.dnscheck.TunnelDnsCatalog.preset(it)?.address
    }
    com.rupleide.netfix.ui.components.NfBottomSheet(
        visible = dnsInstructionPreset != null,
        onDismiss = {
            dnsInstructionPreset = null
            com.rupleide.netfix.core.help.AiUnlock.forgetPhoneDns()
        },
        icon = Icons.Default.Dns,
        title = if (dnsInstructionHostname != null) "Как включить DNS" else "Как отключить DNS",
        subtitle = dnsInstructionPreset?.substringBefore(" (")?.trim().orEmpty(),
        closeLabel = "Позже",
        maxHeightFraction = 0.9f,
        footer = { entry ->
            Spacer(modifier = Modifier.height(12.dp))
            NfButton(
                text = "Открыть настройки",
                style = NfButtonStyle.Secondary,
                modifier = entry(2),
                onClick = {
                    dnsInstructionHostname?.let { copyDnsHostname(context, it) }
                    dnsInstructionPreset = null
                    com.rupleide.netfix.core.help.AiUnlock.phoneSettingsOpened()
                    com.rupleide.netfix.core.PrivateDnsSettings.open(context)
                }
            )
        }
    ) { entry ->
        if (dnsInstructionHostname != null) {
            Row(
                modifier = entry(0)
                    .fillMaxWidth()
                    .nfTvFocus(corner = 14.dp, grow = 1.03f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF242424))
                    .border(1.dp, Nf.Line, RoundedCornerShape(14.dp))
                    .clickable {
                        copyDnsHostname(context, dnsInstructionHostname)
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dnsInstructionHostname,
                    color = Nf.Text,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Копировать",
                    color = Nf.TextSub,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
            }
        }
        val steps = if (dnsInstructionHostname != null) {
            listOf(
                "Нажмите «Открыть настройки», адрес скопируется сам.",
                "Найдите пункт «Частный DNS» (на некоторых телефонах «Приватный DNS»).",
                "Выберите «Имя хоста поставщика частного DNS» или «Заданный DNS-сервер».",
                "Вставьте адрес выше и нажмите «Сохранить»."
            )
        } else {
            listOf(
                "Нажмите «Открыть настройки».",
                "Найдите пункт «Частный DNS» (на некоторых телефонах «Приватный DNS»).",
                "Выберите «Отключено» и сохраните."
            )
        }
        Column(
            modifier = entry(1).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            steps.forEachIndexed { index, text ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(Color(0xFF242424)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = Nf.Text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        text = text,
                        color = Nf.TextSub,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 2.dp)
                    )
                }
            }
            if (dnsInstructionPreset?.startsWith("AstraCat") == true) {
                Text(
                    text = "Другие адреса AstraCat: обычный DNS 135.106.217.200 и 135.106.197.22, DoH https://dns.astracat.network/dns-query.",
                    color = Nf.TextSub,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            if (dnsInstructionHostname != null) {
                Text(
                    text = "Через этот DNS пойдут все приложения, даже банки. Если пропадёт интернет, выберите там же «Отключено».",
                    color = Nf.Yellow,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Text(
                text = "Если откроются общие настройки сети: Настройки, Сеть и интернет, Дополнительно, Частный DNS.",
                color = Nf.TextOff,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
    }

    com.rupleide.netfix.ui.components.CompatibilitySettingsSheets(compatibilityState)

    BypassModeSheet(
        visible = showBypassModeDialog,
        current = bypassMode,
        onDismiss = { showBypassModeDialog = false },
        onPick = { mode ->
            showBypassModeDialog = false
            if (mode != bypassMode) {
                bypassMode = mode
                val youtube = mode != "telegram"
                val telegram = mode != "youtube"
                sharedPrefs.edit()
                    .putBoolean("wants_youtube_bypass", youtube)
                    .putBoolean("telegram_proxy_enabled_by_user", telegram)
                    .putBoolean("ui_show_youtube", youtube)
                    .putBoolean("ui_show_telegram", telegram)
                    .putBoolean("service_enabled", false)
                    .apply()
                ServiceManager.stop(context)
                context.startService(
                    android.content.Intent(context, com.rupleide.netfix.core.tgproxy.TgProxyService::class.java)
                        .setAction(com.rupleide.netfix.data.STOP_ACTION)
                )
                TgProxyController.stop()
            }
        }
    )

    NetFixResetSheet(
        visible = showResetDialog,
        onDismissRequest = { showResetDialog = false },
        actions = listOf(
            ResetAction(
                label = "Сбросить всё",
                subtitle = "Настройки, способы и результаты проверок"
            ) {
                com.rupleide.netfix.core.AppReset.resetEverything(context)
            },
            ResetAction(
                label = "Сбросить всё, кроме результатов тестов",
                subtitle = "Настройки удаляются, результаты тестов сохраняются"
            ) {
                com.rupleide.netfix.core.AppReset.resetSettingsKeepingResults(context, "из настроек")
            },
            ResetAction(
                label = "Показать приветствие заново",
                subtitle = "Настройки останутся, NetFix перезапустится"
            ) {
                performOnboardingReset()
            }
        )
    )

    val unloadWantsYt = sharedPrefs.getBoolean("wants_youtube_bypass", true)
    val unloadWantsTg = sharedPrefs.getBoolean("telegram_proxy_enabled_by_user", true)
    val unloadCurrentMode = when {
        unloadWantsYt && unloadWantsTg -> "both"
        unloadWantsTg -> "telegram"
        unloadWantsYt -> "youtube"
        else -> "both"
    }

    NetFixUnloadSheet(
        visible = showUnloadDialog,
        onDismissRequest = { showUnloadDialog = false },
        selectedKey = unloadCurrentMode,
        options = listOf(
            UnloadOption(key = "both", label = "Telegram и YouTube", subtitle = "Откроет всё сразу, вместе с Discord"),
            UnloadOption(key = "telegram", label = "Только Telegram", subtitle = "Без VPN, работает один прокси"),
            UnloadOption(key = "youtube", label = "Только YouTube", subtitle = "Вместе с Discord, без прокси Telegram")
        ),
        onOptionSelected = { key ->
            showUnloadDialog = false
            val edit = sharedPrefs.edit()
            when (key) {
                "both" -> {
                    edit.putBoolean("wants_youtube_bypass", true)
                    edit.putBoolean("telegram_proxy_enabled_by_user", true)
                }
                "telegram" -> {
                    edit.putBoolean("wants_youtube_bypass", false)
                    edit.putBoolean("telegram_proxy_enabled_by_user", true)
                }
                "youtube" -> {
                    edit.putBoolean("wants_youtube_bypass", true)
                    edit.putBoolean("telegram_proxy_enabled_by_user", false)
                }
            }
            edit.putBoolean("service_enabled", true)
            edit.putBoolean("econom_mode", true)
            edit.apply()

            ServiceManager.stop(context)
            val stopIntent = android.content.Intent(context, com.rupleide.netfix.core.tgproxy.TgProxyService::class.java).apply {
                action = com.rupleide.netfix.data.STOP_ACTION
            }
            context.startService(stopIntent)
            TgProxyController.stop()

            com.rupleide.netfix.service.WatchdogWorker.cancelPeriodicWork(context)

            scope.launch {
                kotlinx.coroutines.delay(800)
                val wantsYoutube = sharedPrefs.getBoolean("wants_youtube_bypass", true)
                val wantsTelegram = sharedPrefs.getBoolean("telegram_proxy_enabled_by_user", true)

                if (wantsYoutube) {
                    ServiceManager.start(context, Mode.VPN)
                }

                if (wantsTelegram) {
                    val openTg = sharedPrefs.getBoolean("open_tg_on_connect", true)
                    if (wantsYoutube) {
                        TgProxyController.startAsync(
                            context = context,
                            onSuccess = {
                                val port = TgProxyController.getPort(context)
                                val secret = TgProxyController.getOrGenerateSecret(context)
                                val url = TgProxyController.getTgProxyUrl(
                                    TgProxyController.DEFAULT_BIND_IP,
                                    port,
                                    secret
                                )
                                val alreadyConfigured = sharedPrefs.getBoolean("tg_proxy_configured", false)
                                if (openTg && !alreadyConfigured) {
                                    val tgIntent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).apply {
                                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    try {
                                        context.startActivity(tgIntent)
                                        sharedPrefs.edit().putBoolean("tg_proxy_configured", true).apply()
                                    } catch (_: Exception) {}
                                }
                            },
                            onError = {}
                        )
                    } else {
                        val startIntent = android.content.Intent(context, com.rupleide.netfix.core.tgproxy.TgProxyService::class.java).apply {
                            action = com.rupleide.netfix.data.START_ACTION
                            putExtra("open_tg", openTg)
                        }
                        androidx.core.content.ContextCompat.startForegroundService(context, startIntent)
                    }
                }

                val activity = context as? android.app.Activity
                activity?.finishAndRemoveTask()
            }
        }
    )
}
