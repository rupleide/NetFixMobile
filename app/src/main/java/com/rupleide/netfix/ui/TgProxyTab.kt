package com.rupleide.netfix.ui

import androidx.compose.material3.Text
import com.rupleide.netfix.ui.components.LocalIsTv
import com.rupleide.netfix.ui.components.NfTvButton
import com.rupleide.netfix.ui.components.NfTvTwoPane
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.rupleide.netfix.ui.components.nfTvFocus
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rupleide.netfix.ui.components.NfHeroTone
import com.rupleide.netfix.ui.components.NfHeroFact
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.tgproxy.TgLogReport
import com.rupleide.netfix.core.tgproxy.TgProxyAddresses
import com.rupleide.netfix.core.tgproxy.TgProxyController
import com.rupleide.netfix.ui.components.BypassGuard
import com.rupleide.netfix.ui.components.Nf
import com.rupleide.netfix.ui.components.NfSoftButton
import com.rupleide.netfix.ui.components.NfButtonStyle
import com.rupleide.netfix.ui.components.NfDivider
import com.rupleide.netfix.ui.components.NfCornerAura
import com.rupleide.netfix.ui.components.NfFieldBlock
import com.rupleide.netfix.ui.components.NfInputField
import com.rupleide.netfix.ui.components.NfProgress
import com.rupleide.netfix.ui.components.NfScreenTitle
import com.rupleide.netfix.ui.components.NfSection
import com.rupleide.netfix.ui.components.NfSegmented
import com.rupleide.netfix.ui.components.NfSlotText
import com.rupleide.netfix.ui.components.NfStatusCard
import com.rupleide.netfix.ui.components.NfSwitchRow
import com.rupleide.netfix.ui.components.nfAura
import com.rupleide.netfix.ui.components.nfEnter
import com.rupleide.netfix.ui.components.rememberStagedLevel
import com.rupleide.netfix.ui.components.safeBarsWithoutKeyboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val MIN_PORT = 1024
private const val MAX_PORT = 65535

@Composable
fun TgProxyTab(
    focusRequester: FocusRequester,
    navBarFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val compactButtons = configuration.screenWidthDp < 380
    val scrollState = rememberScrollState()
    val stage = rememberStagedLevel(1)
    val density = LocalDensity.current
    val safeBottomInset = with(density) { WindowInsets.safeBarsWithoutKeyboard.getBottom(density).toDp() }
    val navOverlayReserve = safeBottomInset + com.rupleide.netfix.ui.components.navBarReserve()

    var port by remember { mutableStateOf(TgProxyController.getPort(context).toString()) }
    var dcIps by remember { mutableStateOf(TgProxyController.getDcIps(context)) }
    var isDcAuto by remember { mutableStateOf(dcIps.isEmpty()) }
    var poolSize by remember { mutableIntStateOf(TgProxyController.getPoolSize(context)) }
    var secretKey by remember { mutableStateOf(TgProxyController.getOrGenerateSecret(context)) }
    var showSecret by remember { mutableStateOf(false) }
    var confirmRegenerate by remember { mutableStateOf(false) }
    var cfEnabled by remember { mutableStateOf(TgProxyController.isCfEnabled(context)) }
    var cfPriority by remember { mutableStateOf(TgProxyController.isCfPriority(context)) }
    var cfPlain by remember {
        mutableStateOf(
            com.rupleide.netfix.core.compat.CompatibilityManager.tgProxyCfPlainEnabled(
                context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE)
            )
        )
    }
    var cfPinned by remember { mutableStateOf(TgProxyController.pinnedCfDomain(context)) }
    var showCfServers by remember { mutableStateOf(false) }
    var latency by remember { mutableStateOf<Int?>(null) }
    var staleProxySuspected by remember { mutableStateOf(false) }
    var staleProxyDismissed by remember { mutableStateOf(false) }
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val dcAddressesFeature = remember {
        com.rupleide.netfix.core.compat.CompatibilityManager.tgProxyDefaultDcEnabled(
            context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        )
    }
    var reconnecting by remember { mutableStateOf(false) }
    var loggingEnabled by remember { mutableStateOf(AppDebugManager.isLoggingEnabled()) }
    var savingLog by remember { mutableStateOf(false) }
    var socksAddress by remember { mutableStateOf(TgProxyAddresses.socksAddress(context)) }
    var dcAddressesBusy by remember { mutableStateOf(false) }
    var dcAddressesStatus by remember { mutableStateOf(dcAddressesLine(context, null)) }

    val tgPrefs = remember(context) { context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE) }
    var portMovedFrom by remember { mutableIntStateOf(tgPrefs.getInt(TgProxyController.KEY_PORT_MOVED_FROM, 0)) }
    androidx.compose.runtime.DisposableEffect(tgPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { changedPrefs, key ->
            if (key == "tgproxy_port") port = TgProxyController.getPort(context).toString()
            if (key == TgProxyController.KEY_PORT_MOVED_FROM) portMovedFrom = changedPrefs.getInt(key, 0)
        }
        tgPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { tgPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val portNumber = port.toIntOrNull()
    val portValid = portNumber != null && portNumber in MIN_PORT..MAX_PORT
    val portError = port.isNotEmpty() && !portValid

    LaunchedEffect(confirmRegenerate) {
        if (confirmRegenerate) {
            delay(4000L)
            confirmRegenerate = false
        }
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(port, lifecycleOwner) {
        val currentPort = port.toIntOrNull() ?: TgProxyController.DEFAULT_PORT
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val badSamples = ArrayDeque<Long>()
            while (true) {
                loggingEnabled = AppDebugManager.isLoggingEnabled()
                socksAddress = TgProxyAddresses.socksAddress(context)
                latency = withContext(Dispatchers.IO) {
                    TgProxyController.measureLatency(TgProxyController.DEFAULT_BIND_IP, currentPort)
                }
                val bad = if (TgProxyController.isRunning) {
                    withContext(Dispatchers.IO) {
                        com.rupleide.netfix.core.tgproxy.StaleProxyDetector.counter(runCatching { com.rupleide.netfix.core.tgproxy.NativeProxy.getStats() }.getOrNull(), "bad")
                    }
                } else null
                if (bad == null) {
                    badSamples.clear()
                } else {
                    badSamples.addLast(bad)
                    while (badSamples.size > com.rupleide.netfix.core.tgproxy.StaleProxyDetector.WINDOW_SAMPLES) badSamples.removeFirst()
                }
                staleProxySuspected = com.rupleide.netfix.core.tgproxy.StaleProxyDetector.suspected(badSamples.toList())
                delay(5000)
            }
        }
    }

    val proxyUrl = TgProxyController.getTgProxyUrl(
        TgProxyController.DEFAULT_BIND_IP,
        portNumber ?: TgProxyController.DEFAULT_PORT,
        secretKey
    )
    val shownLatency = latency
    val isChecking = portValid && shownLatency == null
    val isWorking = portValid && shownLatency != null && shownLatency >= 0

    val dotColor = when {
        !portValid -> Nf.Muted
        isChecking -> Nf.Bright
        isWorking -> Nf.Green
        else -> Nf.Muted
    }
    val auraColor = when {
        !portValid -> Color(0x0EF4F4F5)
        isChecking -> Color(0x1AF4F4F5)
        isWorking -> Color(0x2922C55E)
        else -> Color(0x0EF4F4F5)
    }
    val statusTitle = when {
        isChecking -> "Подключаемся…"
        isWorking -> "Прокси работает"
        else -> "Прокси выключен"
    }
    val rightText = when {
        isChecking -> "… мс"
        isWorking -> "$shownLatency мс"
        else -> "- мс"
    }
    val rightColor = when {
        isWorking -> Nf.GreenText
        isChecking -> Nf.Text
        else -> Nf.Muted
    }
    val borderColor = when {
        isWorking -> Nf.Green.copy(alpha = 0.45f)
        isChecking -> Nf.Bright.copy(alpha = 0.35f)
        else -> Nf.Line
    }

    fun copyLink() {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cb.setPrimaryClip(ClipData.newPlainText("Proxy", proxyUrl))
        Toast.makeText(context, "Ссылка скопирована", Toast.LENGTH_SHORT).show()
    }

    fun openInTelegram() {
        if (portMovedFrom > 0) {
            TgProxyController.dismissPortMovedHint(context)
        }
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(proxyUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            Toast.makeText(context, "Telegram не найден", Toast.LENGTH_SHORT).show()
        }
    }

    val statusCardContent: @Composable () -> Unit = {
        if (!LocalIsTv.current) com.rupleide.netfix.ui.components.NfHeroCard(
            icon = androidx.compose.ui.res.painterResource(com.rupleide.netfix.R.drawable.ic_telegram),
            tone = if (isWorking) NfHeroTone.Good else if (isChecking) NfHeroTone.Busy else NfHeroTone.Calm,
            title = statusTitle,
            subtitle = when {
                !portValid -> "Исправьте порт в «Подключении»"
                isChecking -> "Запускаем прокси"
                isWorking && portMovedFrom > 0 -> "Порт $portMovedFrom занят. Откройте Telegram, чтобы обновить адрес"
                isWorking -> "Telegram не подключился? Откройте его кнопкой ниже"
                else -> "Включите NetFix на главном экране"
            },
            modifier = Modifier.nfEnter(1)
        ) {
            val roomy = androidx.compose.ui.platform.LocalDensity.current.fontScale <= 1f || !compactButtons
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NfSoftButton(
                    text = if (roomy) "Открыть в Telegram" else "Открыть",
                    enabled = isWorking,
                    modifier = Modifier.weight(if (roomy) 1.72f else 1f),
                    onClick = { openInTelegram() }
                )
                NfSoftButton(text = "Ссылка", enabled = portValid, modifier = Modifier.weight(1f), onClick = { copyLink() })
            }
        } else NfStatusCard(
            dotColor = dotColor,
            title = statusTitle,
            rightText = rightText,
            rightColor = rightColor,
            line = "${TgProxyController.DEFAULT_BIND_IP}:${port.ifEmpty { "-" }}",
            borderColor = borderColor,
            modifier = Modifier.nfEnter(1),
            slot = {
                when {
                    !portValid -> NfSlotText("Исправьте порт, чтобы включить", Nf.Muted)
                    isChecking -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            NfProgress(fraction = 0f, indeterminate = true)
                        }
                        NfSlotText("Запускаем прокси", Nf.Text)
                    }
                    isWorking && portMovedFrom > 0 -> NfSlotText(
                        "Порт $portMovedFrom занят, нажмите «Открыть в Telegram»",
                        Nf.Text
                    )
                    isWorking -> NfSlotText(
                        "${latencyQuality(shownLatency ?: 0)} · пул: ${poolLabel(poolSize)}",
                        Nf.GreenText
                    )
                    else -> NfSlotText("Включите обход на главном экране", Nf.Muted)
                }
            },
            buttons = {
                if (LocalIsTv.current) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        NfTvButton(text = "Открыть в Telegram", enabled = isWorking, onClick = { openInTelegram() })
                        NfTvButton(text = "Копировать ссылку", enabled = portValid, onClick = { copyLink() })
                    }
                } else Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NfSoftButton(
                        text = if (compactButtons) "Открыть" else "Открыть в Telegram",
                        enabled = isWorking,
                        modifier = Modifier.weight(1f),
                        onClick = { openInTelegram() }
                    )
                    NfSoftButton(
                        text = if (compactButtons) "Ссылка" else "Копировать ссылку",
                        enabled = portValid,
                        modifier = Modifier.weight(1f),
                        onClick = { copyLink() }
                    )
                }
            }
        )
    }

    val staleProxyContent: @Composable () -> Unit = {
        if (staleProxySuspected && !staleProxyDismissed && isWorking) {
            com.rupleide.netfix.ui.components.StaleProxyCard(
                onOpenTelegram = { openInTelegram() },
                onDismiss = { staleProxyDismissed = true }
            )
        }
    }

    val onTv = LocalIsTv.current
    val portField: @Composable (Modifier) -> Unit = { fieldModifier ->
        NfInputField(
            value = port,
            modifier = fieldModifier,
            trailing = if (onTv) null else {
                { Icon(Icons.Default.Edit, contentDescription = null, tint = Nf.TextSub, modifier = Modifier.padding(end = 4.dp).size(14.dp)) }
            },
            onValueChange = { value ->
                if (BypassGuard.isActive()) {
                    BypassGuard.askToStop()
                    return@NfInputField
                }
                val filtered = value.filter { it.isDigit() }
                if (filtered.length <= 5) {
                    port = filtered
                    val newPort = filtered.toIntOrNull()
                    if (newPort != null && newPort in MIN_PORT..MAX_PORT) {
                        TgProxyController.setPort(context, newPort)
                        com.rupleide.netfix.core.debug.AppDebugManager.log("Изменен порт TG прокси: $newPort")
                    }
                }
            },
            placeholder = "Порт",
            isError = portError,
            keyboardType = KeyboardType.Number
        )
    }
    val poolSelector: @Composable (Modifier) -> Unit = { selectorModifier ->
        NfSegmented(
            options = listOf("2", "4", "6"),
            selectedIndex = listOf(2, 4, 6).indexOf(poolSize).coerceAtLeast(0),
            modifier = selectorModifier,
            onSelect = { index ->
                BypassGuard.guarded {
                    val size = listOf(2, 4, 6)[index]
                    poolSize = size
                    TgProxyController.setPoolSize(context, size)
                }
            }
        )
    }
    val poolField: @Composable () -> Unit = {
        NfFieldBlock(label = "Пул WebSocket-соединений", modifier = Modifier.padding(10.dp)) { poolSelector(Modifier) }
    }

    val reconnectRow: @Composable () -> Unit = {
        com.rupleide.netfix.ui.components.NfRow(
            title = "Переподключить прокси",
            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TG_RECONNECT_107,
            subtitle = if (isWorking) "Если Telegram завис на «Подключении»" else "Доступно, когда прокси работает",
            icon = Icons.Default.Refresh,
            enabled = isWorking && !reconnecting,
            onClick = {
                if (reconnecting) return@NfRow
                reconnecting = true
                com.rupleide.netfix.core.debug.AppDebugManager.log("Прокси Telegram: переподключение по кнопке")
                TgProxyController.reconnectFresh(context) { ok ->
                    mainHandler.post {
                        reconnecting = false
                        Toast.makeText(
                            context,
                            if (ok) "Прокси переподключён" else "Не получилось переподключить",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            trailing = { com.rupleide.netfix.ui.components.NfValueTrailing(if (reconnecting) "…" else "Заново") }
        )
    }

    val logsRow: @Composable () -> Unit = {
        com.rupleide.netfix.ui.components.NfRow(
            title = "Логи Telegram",
            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.FIXES_108,
            subtitle = if (loggingEnabled) "Файл .txt в «Загрузки». Ключ и адреса скрыты" else "Запись логов выключена. Включите и повторите проблему",
            icon = Icons.Default.Description,
            onClick = {
                if (savingLog) return@NfRow
                val appContext = context.applicationContext
                if (!AppDebugManager.isLoggingEnabled()) {
                    AppDebugManager.setEnabled(appContext, true)
                    loggingEnabled = true
                    Toast.makeText(appContext, "Запись включена", Toast.LENGTH_SHORT).show()
                    return@NfRow
                }
                savingLog = true
                Thread {
                    val message = TgLogReport.save(appContext)
                    mainHandler.post {
                        savingLog = false
                        Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
                    }
                }.start()
            },
            trailing = {
                com.rupleide.netfix.ui.components.NfValueTrailing(
                    when {
                        savingLog -> "…"
                        loggingEnabled -> "Сохранить"
                        else -> "Включить"
                    }
                )
            }
        )
    }

    val plainTlsRow: @Composable () -> Unit = {
        NfSwitchRow(
            title = "Cloudflare без TLS",
            icon = if (onTv) null else Icons.Default.Lock,
            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TG_BLOCKS,
            subtitle = if (onTv) "Подключаться через порт 80, если не вышло, то как обычно. Помогает, когда оператор режет Cloudflare" else "Если оператор режет Cloudflare",
            checked = cfPlain,
            onCheckedChange = { checked ->
                BypassGuard.guarded {
                    cfPlain = checked
                    val prefs = context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE)
                    com.rupleide.netfix.core.compat.CompatibilityManager.setFeature(prefs, com.rupleide.netfix.core.compat.CompatFeature.TgProxyCfPlain, checked)
                    TgProxyController.restartAsync(context)
                }
            }
        )
    }

    val connectionSection: @Composable () -> Unit = {
        ProxyPart(title = "Подключение", order = 2) {
            if (onTv) {
                reconnectRow()
                NfDivider()
            }

            if (onTv) {
                NfFieldBlock(
                    label = "Порт подключения",
                    modifier = Modifier.padding(10.dp),
                    isError = portError,
                    help = if (portError) "Порт должен быть от $MIN_PORT до $MAX_PORT" else TgProxyAddresses.note(
                        "${TgProxyController.DEFAULT_BIND_IP}:${portNumber ?: TgProxyController.DEFAULT_PORT}",
                        socksAddress
                    )
                ) {
                    portField(Modifier)
                }
            } else {
                com.rupleide.netfix.ui.components.NfRow(
                    title = "Порт подключения",
                    titleColor = if (portError) Nf.RedText else Nf.Text,
                    subtitle = if (portError) "Порт должен быть от $MIN_PORT до $MAX_PORT" else "Адрес для Telegram: ${TgProxyController.DEFAULT_BIND_IP}:${portNumber ?: TgProxyController.DEFAULT_PORT}",
                    icon = Icons.Default.Link,
                    trailing = { portField(Modifier.width(96.dp)) }
                )
                NfDivider()
                com.rupleide.netfix.ui.components.NfRow(
                    title = "Запас соединений",
                    subtitle = "Сколько держать наготове",
                    icon = Icons.Default.Tune,
                    modifier = Modifier.heightIn(min = 82.dp)
                )
                poolSelector(Modifier.padding(start = 10.dp, end = 10.dp, bottom = 16.dp))
            }

            NfDivider()

            NfSwitchRow(
                title = "Автовыбор адресов DC",
                icon = Icons.Default.Dns,
                subtitle = if (onTv) "Использовать встроенные адреса Telegram" else "Выключите, чтобы вписать свои",
                checked = isDcAuto,
                onCheckedChange = { checked ->
                    BypassGuard.guarded {
                        isDcAuto = checked
                        if (checked) {
                            dcIps = ""
                            TgProxyController.setDcIps(context, "")
                        }
                    }
                }
            )

            if (isDcAuto && dcAddressesFeature) {
                NfDivider()
                com.rupleide.netfix.ui.components.NfRow(
                    title = "Адреса Telegram",
                    newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TG_DC_ADDRESSES,
                    subtitle = dcAddressesStatus,
                    icon = Icons.Default.Refresh,
                    onClick = {
                        if (dcAddressesBusy) return@NfRow
                        dcAddressesBusy = true
                        dcAddressesStatus = "Проверяю на GitHub…"
                        TgProxyController.refreshDcAddressesInBackground(context, force = true) { result ->
                            mainHandler.post {
                                dcAddressesBusy = false
                                dcAddressesStatus = dcAddressesLine(context, result)
                            }
                        }
                    },
                    trailing = { com.rupleide.netfix.ui.components.NfValueTrailing(if (dcAddressesBusy) "…" else "Обновить") }
                )
            }

            if (!isDcAuto) {
                NfFieldBlock(label = "IP-адреса DC", modifier = Modifier.padding(10.dp), help = "Формат: номер DC и адрес, через запятую") {
                    NfInputField(
                        value = dcIps,
                        onValueChange = { value ->
                            if (BypassGuard.isActive()) {
                                BypassGuard.askToStop()
                                return@NfInputField
                            }
                            dcIps = value
                            TgProxyController.setDcIps(context, value)
                        },
                        placeholder = "2:ip,4:ip",
                        monospace = true
                    )
                }
            }

            if (onTv) {
                NfDivider()
                poolField()
                NfDivider()
                logsRow()
            } else {
                NfDivider()
                plainTlsRow()
                TgProxyAddresses.socksNote(socksAddress)?.let { note ->
                    Text(
                        text = note,
                        color = Nf.TextSub,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 12.dp)
                    )
                }
            }
        }
    }

    val keySection: @Composable () -> Unit = {
        ProxyPart(
            title = "Безопасность",
            order = 3,
            cardPadding = 16.dp,
            note = if (confirmRegenerate) "Старые ссылки на прокси перестанут работать." else null
        ) {
            Column(modifier = if (onTv) Modifier else Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NfFieldBlock(label = "Секретный ключ") {
                    NfInputField(
                        value = secretKey,
                        onValueChange = {},
                        placeholder = "Ключ",
                        readOnly = true,
                        monospace = true,
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        trailing = {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .nfTvFocus(corner = 10.dp, grow = 1.03f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { showSecret = !showSecret },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showSecret) "Скрыть ключ" else "Показать ключ",
                                    tint = Nf.TextSub,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onTv) NfSoftButton(
                        text = "Копировать",
                        modifier = Modifier.weight(1f),
                        onClick = { copyLink() }
                    )
                    NfSoftButton(
                        text = if (confirmRegenerate) "Точно пересоздать?" else if (onTv) "Пересоздать" else "Пересоздать ключ",
                        style = if (confirmRegenerate) NfButtonStyle.DangerSolid else NfButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (BypassGuard.isActive()) {
                                BypassGuard.askToStop()
                                confirmRegenerate = false
                                return@NfSoftButton
                            }
                            if (confirmRegenerate) {
                                secretKey = TgProxyController.regenerateSecret(context)
                                confirmRegenerate = false
                                Toast.makeText(context, "Ключ обновлен", Toast.LENGTH_SHORT).show()
                            } else {
                                confirmRegenerate = true
                            }
                        }
                    )
                }
            }
            if (!onTv) {
                NfDivider()
                logsRow()
            }
        }
    }

    val cloudflareSection: @Composable () -> Unit = {
        NfSection(
            title = if (onTv) "Cloudflare CDN Proxy" else "Cloudflare для Telegram",
            modifier = Modifier.nfEnter(if (onTv) 4 else 2),
            note = if (onTv) "Задержка и состояние прокси показаны в карточке вверху экрана." else null
        ) {
            NfSwitchRow(
                title = if (onTv) "Использовать Cloudflare CDN" else "Telegram через Cloudflare",
                icon = if (onTv) null else Icons.Default.Cloud,
                subtitle = if (onTv) "Туннелирование трафика через Cloudflare" else "Когда прямой путь закрыт",
                checked = cfEnabled,
                onCheckedChange = { checked ->
                    BypassGuard.guarded {
                        cfEnabled = checked
                        TgProxyController.setCfEnabled(context, checked)
                    }
                }
            )
            NfDivider()
            NfSwitchRow(
                title = "Приоритет Cloudflare",
                icon = if (onTv) null else Icons.Default.Bolt,
                newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.TG_FAILOVER,
                subtitle = "Сначала через него, потом напрямую",
                checked = cfPriority,
                onCheckedChange = { checked ->
                    BypassGuard.guarded {
                        cfPriority = checked
                        TgProxyController.setCfPriority(context, checked)
                    }
                }
            )
            NfDivider()
            if (onTv) {
                plainTlsRow()
                NfDivider()
            }
            com.rupleide.netfix.ui.components.NfRow(
                title = "Серверы Cloudflare",
                newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.CF_SERVERS,
                subtitle = cfPinned?.let { "Закреплён $it" } ?: if (onTv) "Проверить, какие работают, и выбрать" else "Проверить и выбрать",
                icon = Icons.Default.Refresh,
                onClick = { showCfServers = true },
                trailing = { com.rupleide.netfix.ui.components.NfValueTrailing(if (cfPinned == null) "Авто" else "Свой") },
                modifier = if (onTv) Modifier.focusProperties { down = navBarFocusRequester } else Modifier
            )
        }
    }

    var openPart by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    val connectionOpen = openPart == PART_CONNECTION || portError
    val keyOpen = openPart == PART_KEY
    val highlighted = com.rupleide.netfix.data.settingHighlightGlobal
    LaunchedEffect(highlighted) {
        if (!onTv && highlighted in connectionIds) openPart = PART_CONNECTION
    }
    val revealPx = with(density) { 280.dp.toPx() }
    var tappedOpen by remember { mutableStateOf(false) }
    LaunchedEffect(openPart) {
        if (openPart == null || !tappedOpen) return@LaunchedEffect
        tappedOpen = false
        delay(280L)
        scrollState.animateScrollBy(revealPx)
    }
    val toggle: (String) -> Unit = { part ->
        tappedOpen = openPart != part
        openPart = if (openPart == part) null else part
    }

    val sectionsContent: @Composable ColumnScope.() -> Unit = {
        if (onTv) {
            connectionSection()
            if (stage >= 1) {
                keySection()
                cloudflareSection()
            }
        } else {
            androidx.compose.runtime.CompositionLocalProvider(com.rupleide.netfix.ui.components.LocalNfScrollToHighlight provides true) {
                cloudflareSection()
                NfSection(title = null, modifier = Modifier.nfEnter(3)) {
                    reconnectRow()
                    NfDivider()
                    com.rupleide.netfix.ui.components.NfFoldRow(
                        title = "Подключение",
                        subtitle = "Порт, запас соединений, адреса",
                        open = connectionOpen,
                        onToggle = { toggle(PART_CONNECTION) }
                    )
                    com.rupleide.netfix.ui.components.NfFold(connectionOpen) {
                        Column {
                            NfDivider()
                            connectionSection()
                        }
                    }
                    NfDivider()
                    com.rupleide.netfix.ui.components.NfFoldRow(
                        title = "Ключ и логи",
                        subtitle = "Секретный ключ и файл для поддержки",
                        open = keyOpen,
                        icon = Icons.Default.Lock,
                        onToggle = { toggle(PART_KEY) },
                        modifier = if (keyOpen) Modifier else Modifier.focusProperties { down = navBarFocusRequester }
                    )
                    com.rupleide.netfix.ui.components.NfFold(keyOpen) {
                        Column {
                            NfDivider()
                            keySection()
                        }
                    }
                }
            }
        }
    }

    val tv = LocalIsTv.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Nf.Bg),
        contentAlignment = Alignment.TopCenter
    ) {
        NfCornerAura(auraColor)
        if (tv) {
            NfTvTwoPane(
                title = "Прокси Telegram",
                rightTitle = "Настройки",
                left = {
                    statusCardContent()
                    staleProxyContent()
                    Text(
                        text = "Порт, ключ и Cloudflare настраиваются справа. Изменения применяются сразу.",
                        color = Nf.TextSub,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Medium
                    )
                },
                right = { sectionsContent() }
            )
        } else {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = if (isLandscape) 820.dp else 500.dp)
                .fillMaxWidth()
                .statusBarsPadding()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = navOverlayReserve + 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            NfScreenTitle("Прокси Telegram", Modifier.nfEnter(0))
            statusCardContent()
            staleProxyContent()
            sectionsContent()
        }
        }
        CfServersSheet(
            visible = showCfServers,
            onDismiss = { showCfServers = false },
            onPinnedChange = { cfPinned = it }
        )
    }
}

private const val PART_CONNECTION = "connection"
private const val PART_KEY = "key"

private val connectionIds = setOf(
    com.rupleide.netfix.core.whatsnew.WhatsNewIds.TG_DC_ADDRESSES,
    com.rupleide.netfix.core.whatsnew.WhatsNewIds.TG_BLOCKS
)

@Composable
private fun ProxyPart(
    title: String,
    order: Int,
    cardPadding: androidx.compose.ui.unit.Dp = 6.dp,
    note: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (LocalIsTv.current) {
        NfSection(title = title, modifier = Modifier.nfEnter(order), cardPadding = cardPadding, note = note, content = content)
        return
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        content()
        if (note != null) {
            Text(
                text = note,
                color = Nf.TextSub,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 12.dp)
            )
        }
    }
}

private fun dcAddressesLine(context: Context, result: com.rupleide.netfix.core.tgproxy.DcAddressesRefresh?): String {
    val shown = com.rupleide.netfix.core.tgproxy.TgDcAddresses.current(context).split(',').joinToString(", ")
    val checkedAt = com.rupleide.netfix.core.tgproxy.TgDcAddresses.checkedAt(context)
    val whenText = if (checkedAt > 0) "проверено " + java.text.SimpleDateFormat("d MMM", java.util.Locale("ru")).format(java.util.Date(checkedAt)) else "встроенные"
    return when (result) {
        com.rupleide.netfix.core.tgproxy.DcAddressesRefresh.Updated -> "Обновлены: $shown"
        com.rupleide.netfix.core.tgproxy.DcAddressesRefresh.Same -> "Актуальные: $shown"
        com.rupleide.netfix.core.tgproxy.DcAddressesRefresh.Failed -> "GitHub недоступен, остались прежние"
        null -> "$shown · $whenText"
    }
}

private fun latencyQuality(ms: Int): String = when {
    ms < 100 -> "Отличная задержка"
    ms < 250 -> "Хорошая задержка"
    else -> "Высокая задержка"
}

private fun poolLabel(size: Int): String = if (size >= 5) "$size соединений" else "$size соединения"
