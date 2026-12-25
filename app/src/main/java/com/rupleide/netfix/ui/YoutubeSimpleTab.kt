package com.rupleide.netfix.ui

import com.rupleide.netfix.ui.components.LocalIsTv
import com.rupleide.netfix.ui.components.NfTvButton
import com.rupleide.netfix.ui.components.NfTvSize
import com.rupleide.netfix.ui.components.NfTvTwoPane
import com.rupleide.netfix.ui.components.nfTvFocus
import com.rupleide.netfix.ui.components.nfTvFocus
import com.rupleide.netfix.ui.components.nfTvKeyboardOnCenter
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.core.dpibypass.NetworkKind
import com.rupleide.netfix.core.dpibypass.StrategyCode
import com.rupleide.netfix.core.dpibypass.StrategyCommandCheck
import com.rupleide.netfix.core.dpibypass.StrategyEdit
import com.rupleide.netfix.core.dpibypass.StrategyOrdering
import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import com.rupleide.netfix.core.dpibypass.StrategyTestManager.RankedConfig
import com.rupleide.netfix.core.dpibypass.sanitizePastedByeDpiCommand
import com.rupleide.netfix.core.dpibypass.StrategyTestManager.VerifyScope
import com.rupleide.netfix.core.dpibypass.ScanSize
import com.rupleide.netfix.core.dpibypass.StrategyTester
import com.rupleide.netfix.core.dpibypass.getPreferences
import com.rupleide.netfix.ui.components.LocalSheetViewportHeight
import com.rupleide.netfix.ui.components.NetFixHaptic
import com.rupleide.netfix.ui.components.Nf
import com.rupleide.netfix.ui.components.NfInputField
import com.rupleide.netfix.ui.components.NfBottomSheet
import com.rupleide.netfix.ui.components.NfButton
import com.rupleide.netfix.ui.components.NfButtonStyle
import com.rupleide.netfix.ui.components.NfProgress
import com.rupleide.netfix.ui.components.NfSegmented
import com.rupleide.netfix.ui.components.nfAura
import com.rupleide.netfix.ui.components.nfBlink
import com.rupleide.netfix.ui.components.nfEnter
import com.rupleide.netfix.ui.components.nfFloat
import com.rupleide.netfix.ui.components.rememberNetFixHaptics
import com.rupleide.netfix.ui.components.safeBarsWithoutKeyboard
import com.rupleide.netfix.ui.main.MainMotion
import com.rupleide.netfix.ui.main.motionTween
import com.rupleide.netfix.ui.main.rememberAnimationsEnabled

private enum class TabScreen { NoScan, Scanning, Ready }

private data class Verdict(val label: String, val textColor: Color, val dotColor: Color)

private data class VerifyRow(
    val kind: NetworkKind,
    val strategyName: String,
    val verdict: Verdict,
    val totalOk: Int,
    val total: Int
)

private fun sameStrategy(a: String?, b: String?): Boolean =
    a != null && b != null && StrategyTester.normalizeStrategy(a) == StrategyTester.normalizeStrategy(b)

private fun verdictOf(result: RankedConfig?): Verdict = when {
    result == null -> Verdict("Не проверен", Nf.TextSub, Nf.Muted)
    result.isWorking -> Verdict("Работает", Nf.GreenText, Nf.Green)
    result.video?.blocked == true && result.totalOk > 0 -> Verdict(result.video.shortText, Nf.Yellow, Nf.Yellow)
    result.totalOk > 0 -> Verdict("Работает частично", Nf.Yellow, Nf.Yellow)
    else -> Verdict("Не работает", Nf.RedText, Nf.Red)
}

private fun shortLabel(verdict: Verdict): String =
    if (verdict.label == "Работает частично") "Частично" else verdict.label

private fun videoSuffix(result: RankedConfig): String =
    result.video?.takeIf { !it.blocked && it.state != com.rupleide.netfix.core.dpibypass.VideoState.Unknown }?.let { " · ${it.shortText.lowercase()}" }.orEmpty()

private fun kindIcon(kind: NetworkKind): ImageVector =
    if (kind == NetworkKind.Wifi) Icons.Default.Wifi else Icons.Default.SignalCellularAlt

@Composable
fun YoutubeTab(
    focusRequester: FocusRequester,
    navBarFocusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val animationsEnabled = rememberAnimationsEnabled()
    val safeBottomInset = with(density) { WindowInsets.safeBarsWithoutKeyboard.getBottom(density).toDp() }
    val navOverlayReserve = safeBottomInset + com.rupleide.netfix.ui.components.navBarReserve()

    var scope by remember { mutableStateOf(VerifyScope.Both) }
    var settingsVisible by remember { mutableStateOf(false) }
    LaunchedEffect(com.rupleide.netfix.data.youtubeSettingsRequestGlobal) {
        if (com.rupleide.netfix.data.youtubeSettingsRequestGlobal) {
            kotlinx.coroutines.delay(400L)
            settingsVisible = true
            com.rupleide.netfix.data.youtubeSettingsRequestGlobal = false
        }
    }
    var changeKind by remember { mutableStateOf<NetworkKind?>(null) }
    var verifySheetVisible by remember { mutableStateOf(false) }
    val currentKind = com.rupleide.netfix.ui.main.rememberCurrentNetworkKind()
    val verifying = StrategyTestManager.isVerifying
    val selectionVersion = StrategyTestManager.selectionVersion

    val startCheck: (VerifyScope, String?) -> Unit = { target, only ->
        val job = StrategyTestManager.startVerification(context, target, only)
        if (job == null) {
            val message = when {
                StrategyTestManager.isTesting -> "Сейчас идёт подбор способа"
                StrategyTestManager.isVerifying -> "Проверка уже идёт"
                else -> StrategyTestManager.verifyMessage.ifBlank { "Сначала подберите способ" }
            }
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
        } else if (changeKind == null) {
            verifySheetVisible = true
        }
    }

    val nothingRuns = !StrategyTestManager.isTesting && !verifying && !verifySheetVisible && !com.rupleide.netfix.core.dpibypass.BreakThrough.visible
    LaunchedEffect(nothingRuns, StrategyTestManager.scanVideoNowhere) {
        if (!nothingRuns || !noVideoAnywhere()) return@LaunchedEffect
        kotlinx.coroutines.delay(1200L)
        if (com.rupleide.netfix.data.sheetScrimAlphaMax() == 0f) com.rupleide.netfix.core.dpibypass.WarpBackup.offerOnce(context)
    }

    var toast by remember { mutableStateOf<ResultToast?>(null) }
    val finishedAt = StrategyTestManager.verifyFinishedAt
    LaunchedEffect(finishedAt) {
        if (finishedAt > 0L && System.currentTimeMillis() - finishedAt < 3000L) {
            val rows = verifyRows(context)
            if (rows.isNotEmpty()) {
                toast = toastFor(rows)
                kotlinx.coroutines.delay(5000L)
                toast = null
            }
        }
    }

    val screen = when {
        StrategyTestManager.isTesting -> TabScreen.Scanning
        !StrategyTestManager.hasScanResults() && !com.rupleide.netfix.core.dpibypass.WarpBackup.enabled -> TabScreen.NoScan
        else -> TabScreen.Ready
    }

    val routeWorks = com.rupleide.netfix.ui.components.routeStatus(com.rupleide.netfix.core.dpibypass.WarpBackup.state, rememberUsualWay(currentKind)).tone == com.rupleide.netfix.ui.components.NfHeroTone.Good
    val auraTarget = when {
        screen == TabScreen.Scanning -> Nf.Bright.copy(alpha = 0.14f)
        screen == TabScreen.NoScan && StrategyTestManager.scanFoundNothing -> Nf.Yellow.copy(alpha = 0.10f)
        screen == TabScreen.NoScan -> Nf.Bright.copy(alpha = 0.10f)
        verifying -> Nf.Bright.copy(alpha = 0.10f)
        StrategyTestManager.verifyIsError -> Nf.Red.copy(alpha = 0.14f)
        routeWorks -> Nf.Green.copy(alpha = 0.16f)
        else -> Nf.Bright.copy(alpha = 0.08f)
    }

    ProvideTextStyle(TextStyle.Default) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Nf.Bg),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 160.dp, y = (-160).dp)
                    .size(360.dp)
                    .nfAura(auraTarget.copy(alpha = auraTarget.alpha * 0.7f))
            )

            AnimatedContent(
                targetState = screen,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    (fadeIn(motionTween(animationsEnabled, MainMotion.ENTER_MS, MainMotion.Decelerate)) +
                        slideInVertically(motionTween(animationsEnabled, MainMotion.ENTER_MS, MainMotion.Decelerate)) { it / 14 })
                        .togetherWith(fadeOut(motionTween(animationsEnabled, MainMotion.EXIT_MS, MainMotion.Accelerate)))
                        .using(SizeTransform(clip = false))
                },
                label = "youtubeScreen"
            ) { shown ->
                when (shown) {
                    TabScreen.Ready -> ReadyScreen(
                        scope = scope,
                        onScopeChange = { scope = it },
                        currentKind = currentKind,
                        onChange = { changeKind = it },
                        onSettings = { settingsVisible = true },
                        onVerify = startCheck,
                        bottomReserve = navOverlayReserve,
                        focusRequester = focusRequester,
                        navBarFocusRequester = navBarFocusRequester
                    )
                    else -> ScanStage(
                        scanning = shown == TabScreen.Scanning,
                        onSettings = { settingsVisible = true },
                        bottomReserve = navOverlayReserve,
                        focusRequester = focusRequester,
                        navBarFocusRequester = navBarFocusRequester
                    )
                }
            }

            ChangeSheet(kind = changeKind, onClose = { changeKind = null }, onVerify = startCheck)
            VerifySheet(visible = verifySheetVisible, onClose = { verifySheetVisible = false })
            com.rupleide.netfix.ui.components.YoutubeSettingsSheet(visible = settingsVisible, onDismiss = { settingsVisible = false })
            ResultToastHost(toast = toast, onDismiss = { toast = null }, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
internal fun NfCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Nf.Line,
    contentModifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Nf.Glass)
            .border(1.dp, borderColor, shape)
            .then(contentModifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        content()
    }
}

@Composable
internal fun StatusDot(color: Color, size: Dp = 8.dp) {
    Box(modifier = Modifier.size(size).clip(CircleShape).background(color))
}

@Composable
internal fun StatusLine(text: String, color: Color, dotColor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusDot(dotColor)
        Text(text = text, color = color, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun Tag(
    text: String,
    background: Color,
    color: Color,
    height: Dp = 24.dp,
    size: Int = 12,
    borderColor: Color = Color.Transparent
) {
    Box(
        modifier = Modifier
            .heightIn(min = height)
            .clip(RoundedCornerShape(999.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(999.dp))
            .padding(horizontal = if (height == 24.dp) 10.dp else 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text = text, color = color, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size + 4).sp, maxLines = 1)
    }
}

@Composable
private fun ReadyScreen(
    scope: VerifyScope,
    onScopeChange: (VerifyScope) -> Unit,
    currentKind: NetworkKind?,
    onChange: (NetworkKind) -> Unit,
    onSettings: () -> Unit,
    onVerify: (VerifyScope, String?) -> Unit,
    bottomReserve: Dp,
    focusRequester: FocusRequester,
    navBarFocusRequester: FocusRequester
) {
    val openedAt = remember { android.os.SystemClock.uptimeMillis() }
    val context = LocalContext.current
    val ordered = NetworkKind.values().sortedByDescending { it == currentKind }
    var rescanSheetVisible by remember { mutableStateOf(false) }
    var breakSheetVisible by remember { mutableStateOf(false) }
    var checkAllVisible by remember { mutableStateOf(false) }
    val scanned = StrategyTestManager.hasScanResults()
    val backup = com.rupleide.netfix.core.dpibypass.WarpBackup.state
    val backupShown = remember(backup) { com.rupleide.netfix.core.dpibypass.WarpBackup.available(context) }
    val viaCloudflare = backup != com.rupleide.netfix.core.dpibypass.WarpState.Off
    var clientSheetVisible by remember { mutableStateOf(false) }
    var clientLabel by remember { mutableStateOf(com.rupleide.netfix.core.YoutubeClient.buttonLabel(context)) }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (LocalIsTv.current) {
            NfTvTwoPane(
                title = scanTargetsLabel(),
                rightTitle = if (viaCloudflare) null else "Wi-Fi",
                left = {
                    if (!viaCloudflare) CheckCard(VerifyScope.Wifi, onVerify, focusRequester, navBarFocusRequester)
                    if (!viaCloudflare) NfTvButton(
                        text = "Подобрать способ заново",
                        style = NfButtonStyle.Ghost,
                        size = NfTvSize.S,
                        onClick = { rescanSheetVisible = true }
                    )
                    Box {
                        NfTvButton(
                            text = "Если ничего не помогло",
                            style = NfButtonStyle.Ghost,
                            size = NfTvSize.S,
                            modifier = if (viaCloudflare) Modifier.focusRequester(focusRequester) else Modifier,
                            enabled = !StrategyTestManager.isVerifying,
                            onClick = { breakSheetVisible = true }
                        )
                        com.rupleide.netfix.ui.components.NewBadge(
                            id = com.rupleide.netfix.core.whatsnew.WhatsNewIds.BREAK_108,
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 8.dp),
                            openWhatsNew = false
                        )
                    }
                },
                right = {
                    if (backupShown) com.rupleide.netfix.ui.components.YoutubeRouteCard(modifier = Modifier.padding(bottom = 12.dp))
                    if (viaCloudflare) com.rupleide.netfix.ui.components.NfSection(title = "Настройки YouTube") {
                        com.rupleide.netfix.ui.components.YoutubeSettingsRows(
                            clientLabel = clientLabel,
                            onClient = { clientSheetVisible = true }
                        )
                    }
                    if (!viaCloudflare) NetworkCard(
                        kind = NetworkKind.Wifi,
                        isCurrent = currentKind == NetworkKind.Wifi,
                        dimmed = false,
                        onChange = { onChange(NetworkKind.Wifi) },
                        onVerify = onVerify
                    )
                    if (!viaCloudflare && almostNothingOpens(NetworkKind.Wifi)) {
                        WeakResultHint(modifier = Modifier.padding(top = 12.dp))
                    }
                }
            )
        } else LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = bottomReserve + 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title") {
                Text(
                    text = scanTargetsLabel(),
                    color = Nf.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 22.sp,
                    lineHeight = 29.sp,
                    modifier = Modifier.nfEnterOnOpen(openedAt, 0).padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
                )
            }

            if (backupShown) {
                item(key = "backup") {
                    com.rupleide.netfix.ui.components.YoutubeHeroCard(
                        usual = rememberUsualWay(currentKind),
                        modifier = Modifier.nfEnterOnOpen(openedAt, 1).animateItem(),
                        facts = com.rupleide.netfix.ui.components.RouteFacts(
                            scanned = scanned,
                            discordChecked = scanned && StrategyTester.discordCheckEnabled(context.getPreferences()),
                            cloudflareFailed = com.rupleide.netfix.core.dpibypass.WarpBackup.justFailed,
                            videoFromBackupOnly = videoOnlyFromBackup()
                        )
                    )
                }
            }

            if (scanned && !viaCloudflare) item(key = "networks") {
                com.rupleide.netfix.ui.components.NfSection(
                    title = "Способы для ваших сетей",
                    borderColor = networksBorder(currentKind),
                    modifier = Modifier.nfEnterOnOpen(openedAt, 2).animateItem()
                ) {
                    ordered.forEachIndexed { index, kind ->
                        if (index > 0) Box(Modifier.fillMaxWidth().padding(horizontal = 10.dp).height(1.dp).background(Nf.LineSoft))
                        androidx.compose.runtime.key(kind) {
                            NetworkCard(
                                kind = kind,
                                isCurrent = currentKind == kind,
                                dimmed = currentKind != null && currentKind != kind,
                                onChange = { onChange(kind) },
                                onVerify = onVerify,
                                grouped = true
                            )
                        }
                    }
                }
            }

            if (!backupShown) {
                if (currentKind != null && almostNothingOpens(currentKind)) {
                    item(key = "weakHint") {
                        WeakResultHint(modifier = Modifier.nfEnterOnOpen(openedAt, 3))
                    }
                } else if (noVideoAnywhere()) {
                    item(key = "noVideoHint") {
                        NoVideoHint(modifier = Modifier.nfEnterOnOpen(openedAt, 3), onSettings = onSettings)
                    }
                }
            }

            if (viaCloudflare) item(key = "videoCheck") {
                com.rupleide.netfix.ui.components.NfSection(title = null, modifier = Modifier.nfEnterOnOpen(openedAt, 2).animateItem()) {
                    com.rupleide.netfix.ui.components.VideoCheckRow(state = backup)
                }
            }

            if (viaCloudflare) item(key = "openSettings") {
                com.rupleide.netfix.ui.components.NfSection(
                    title = "Настройки YouTube",
                    modifier = Modifier.nfEnterOnOpen(openedAt, 3).animateItem()
                ) {
                    com.rupleide.netfix.ui.components.YoutubeSettingsRows(
                        clientLabel = clientLabel,
                        modifier = Modifier.focusRequester(focusRequester),
                        onClient = { clientSheetVisible = true }
                    )
                }
            } else item(key = "more") {
                val failure = !StrategyTestManager.isVerifying && StrategyTestManager.verifyIsError && StrategyTestManager.verifyMessage.isNotBlank()
                com.rupleide.netfix.ui.components.NfSection(title = null, modifier = Modifier.nfEnterOnOpen(openedAt, 3).animateItem()) {
                    if (scanned) {
                        com.rupleide.netfix.ui.components.NfRow(
                            title = "Проверить все способы",
                            subtitle = when {
                                StrategyTestManager.isVerifying -> "Идёт проверка…"
                                failure -> "Проверка прервалась: ${StrategyTestManager.verifyMessage.replace('\n', ' ')}"
                                else -> "И выбрать лучший из найденных"
                            },
                            titleColor = if (failure) Nf.RedText else Nf.Text,
                            icon = Icons.Default.NetworkCheck,
                            enabled = !StrategyTestManager.isVerifying,
                            modifier = Modifier.focusRequester(focusRequester),
                            onClick = { checkAllVisible = true },
                            trailing = { com.rupleide.netfix.ui.components.NfValueTrailing() }
                        )
                        com.rupleide.netfix.ui.components.NfDivider()
                    }
                    com.rupleide.netfix.ui.components.NfRow(
                        title = if (scanned) "Подобрать способ заново" else "Подобрать способ",
                        subtitle = if (scanned) "Если сменили оператора или роутер" else "Если Cloudflare не подошёл",
                        icon = Icons.Default.Search,
                        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.SCAN_108,
                        enabled = !StrategyTestManager.isVerifying,
                        modifier = if (scanned) Modifier else Modifier.focusRequester(focusRequester),
                        onClick = { rescanSheetVisible = true },
                        trailing = { com.rupleide.netfix.ui.components.NfValueTrailing() }
                    )
                    com.rupleide.netfix.ui.components.NfDivider()
                    com.rupleide.netfix.ui.components.NfRow(
                        title = "Настройки YouTube",
                        subtitle = "Приложение и Discord",
                        icon = Icons.Default.Settings,
                        onClick = onSettings,
                        trailing = { com.rupleide.netfix.ui.components.NfValueTrailing() }
                    )
                }
            }

            item(key = "break") {
                BreakThroughEntry(modifier = Modifier.nfEnterOnOpen(openedAt, 4).offset(y = (-8).dp), onClick = { breakSheetVisible = true })
            }
        }
        ScanSheet(visible = rescanSheetVisible, again = scanned, onClose = { rescanSheetVisible = false })
        com.rupleide.netfix.ui.components.YoutubeClientSheet(
            visible = clientSheetVisible,
            opensPicker = false,
            onDismiss = { clientSheetVisible = false },
            onChosen = { clientLabel = com.rupleide.netfix.core.YoutubeClient.buttonLabel(context) }
        )
        NfBottomSheet(
            visible = checkAllVisible,
            onDismiss = { checkAllVisible = false },
            icon = Icons.Default.NetworkCheck,
            title = "Проверить все способы?",
            subtitle = "Проверим найденные и выберем лучший",
            closeLabel = "Отмена",
            footer = { entry ->
                Spacer(Modifier.height(16.dp))
                NfButton("Проверить", style = NfButtonStyle.Secondary, modifier = entry(1), onClick = {
                    checkAllVisible = false
                    onVerify(scope, null)
                })
            }
        ) { entry ->
            NfSegmented(
                options = listOf("Wi-Fi", "Мобильная", "Обе сети"),
                selectedIndex = scope.ordinal,
                modifier = entry(0),
                onSelect = { onScopeChange(VerifyScope.values()[it]) }
            )
        }
        BreakThroughConfirmSheet(visible = breakSheetVisible, onClose = { breakSheetVisible = false })
    }
}

@Composable
private fun ScanSheet(visible: Boolean, again: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    NfBottomSheet(
        visible = visible,
        onDismiss = onClose,
        icon = Icons.Default.Search,
        title = if (again) "Подобрать заново?" else "Подобрать способ",
        subtitle = "Проверим способы для вашей сети",
        closeLabel = "Отмена",
        footer = { entry ->
            Spacer(Modifier.height(16.dp))
            NfButton("Подобрать способ", style = NfButtonStyle.Secondary, modifier = entry(1), onClick = {
                onClose()
                StrategyTestManager.startTesting(context)
            })
        }
    ) { entry ->
        ScanDepthPicker(entry(0))
    }
}

@Composable
private fun BreakThroughEntry(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        LinkText(
            text = "Если ничего не помогло, нажмите здесь",
            enabled = !StrategyTestManager.isVerifying,
            newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.BREAK_108,
            onClick = onClick
        )
    }
}

private const val WEAK_RESULT_SHARE = 0.3f

private fun almostNothingOpens(kind: NetworkKind): Boolean {
    if (StrategyTestManager.isVerifying || StrategyTestManager.isTesting) return false
    val results = StrategyTestManager.verifyResults[kind].orEmpty().filter { it.total > 0 }
    if (results.isEmpty()) return false
    return results.maxOf { it.totalOk.toFloat() / it.total } < WEAK_RESULT_SHARE
}

@Composable
private fun WeakResultHint(modifier: Modifier = Modifier) {
    NfCard(modifier = modifier, borderColor = Nf.Yellow.copy(alpha = 0.35f)) {
        StatusLine(text = "Почти ничего не открывается", color = Nf.Yellow, dotColor = Nf.Yellow)
        Text(
            text = if (LocalIsTv.current) {
                "Перезагрузите роутер или переподключите интернет, потом нажмите «Проверить». Не поможет, откройте помощник."
            } else {
                "Выключите и включите Wi-Fi или смените сеть, потом нажмите «Проверить». Не поможет, откройте помощник."
            },
            color = Nf.TextSub,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium
        )
        PrivateDnsNote()
        NfButton(
            text = "Открыть помощник",
            style = NfButtonStyle.Secondary,
            onClick = {
                com.rupleide.netfix.data.helpScreenVisibleGlobal.value = true
                com.rupleide.netfix.data.onNavigateToTab?.invoke(4)
            }
        )
    }
}

private fun noVideoAnywhere(): Boolean {
    if (StrategyTestManager.isVerifying || StrategyTestManager.isTesting || !StrategyTestManager.scanVideoNowhere) return false
    return StrategyTestManager.verifyResults.values.flatten().none { result ->
        val video = result.video
        video != null && !video.blocked && video.state != com.rupleide.netfix.core.dpibypass.VideoState.Unknown
    }
}

private fun videoOnlyFromBackup(): Boolean {
    if (StrategyTestManager.isVerifying || StrategyTestManager.isTesting || !StrategyTestManager.scanVideoOnlyBackup) return false
    return StrategyTestManager.verifyResults.values.flatten().none { it.video?.state == com.rupleide.netfix.core.dpibypass.VideoState.Loaded }
}

@Composable
private fun NoVideoHint(modifier: Modifier = Modifier, onSettings: () -> Unit) {
    NfCard(modifier = modifier, borderColor = Nf.Yellow.copy(alpha = 0.35f)) {
        StatusLine(text = "Видео не загрузилось ни с одним способом", color = Nf.Yellow, dotColor = Nf.Yellow)
        Text(
            text = "Попробуйте другое приложение, например NoDpiTube со своим обходом.",
            color = Nf.TextSub,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Medium
        )
        PrivateDnsNote()
        NfButton(text = "Настройки YouTube", style = NfButtonStyle.Secondary, onClick = onSettings)
    }
}

@Composable
private fun PrivateDnsNote() {
    val context = LocalContext.current
    if (com.rupleide.netfix.core.help.HelpProbes.privateDnsHost(context) == null) return
    Text(
        text = "На ${if (LocalIsTv.current) "приставке" else "телефоне"} включён «Частный DNS», из-за него DNS в NetFix не работает. Попробуйте его выключить.",
        color = Nf.TextSub,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun LinkText(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, newId: String? = null, onClick: () -> Unit) {
    val isNew = com.rupleide.netfix.ui.components.isNewFeature(newId)
    Text(
        text = com.rupleide.netfix.ui.components.titleWithNewBadge(text, isNew),
        inlineContent = if (isNew && newId != null) com.rupleide.netfix.ui.components.newBadgeInlineContent(newId, openWhatsNew = false) else emptyMap(),
        textAlign = TextAlign.Center,
        color = Nf.TextSub,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        modifier = modifier
            .nfTvFocus(corner = 8.dp, grow = 1.03f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp)
    )
}

@Composable
private fun CheckedAtLine(kind: NetworkKind, isCurrent: Boolean, result: RankedConfig?, hidden: Boolean) {
    val context = LocalContext.current
    val version = StrategyTestManager.selectionVersion
    val at = result?.checkedAt ?: StrategyTestManager.verifiedAt[kind]
    val otherNetwork = remember(kind, isCurrent, version, at, result) { isCurrent && StrategyTestManager.checkedOnOtherNetwork(context, kind, result) }
    val videoUnknown = result?.video?.state == com.rupleide.netfix.core.dpibypass.VideoState.Unknown
    val text = when {
        hidden || at == null -> ""
        otherNetwork -> "Проверяли в другой сети, проверьте заново"
        else -> "Проверено " + com.rupleide.netfix.core.dpibypass.checkedAgo(at, System.currentTimeMillis()) + if (videoUnknown) " · видео не проверено" else ""
    }
    Text(
        text = text,
        color = if (otherNetwork) Nf.Yellow else Nf.TextSub,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.heightIn(min = 18.dp)
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun ScanSizeSlider(modifier: Modifier) {
    val prefs = LocalContext.current.getPreferences()
    val total = remember { StrategyTester.scanStrategies(prefs).size }
    val choices = remember { ScanSize.choices(total) }
    val pace = remember { ScanSize.pace(prefs) }
    var scanSize by remember { mutableStateOf(ScanSize.current(prefs, total) ?: ScanSize(total, total)) }
    val index = choices.indexOfFirst { it >= scanSize.limit }.coerceAtLeast(0)
    val select: (Int) -> Boolean = { target ->
        val limit = choices[target.coerceIn(0, choices.lastIndex)]
        if (limit == scanSize.limit) {
            false
        } else {
            scanSize = ScanSize(limit, total)
            ScanSize.save(prefs, limit, total)
            true
        }
    }
    val isNew = com.rupleide.netfix.ui.components.isNewFeature(com.rupleide.netfix.core.whatsnew.WhatsNewIds.SCAN_108)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                com.rupleide.netfix.ui.components.titleWithNewBadge("Сколько способов проверить", isNew),
                inlineContent = if (isNew) com.rupleide.netfix.ui.components.newBadgeInlineContent(com.rupleide.netfix.core.whatsnew.WhatsNewIds.SCAN_108, openWhatsNew = false) else emptyMap(),
                color = Nf.Text,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                if (scanSize.all) "Все $total" else "${scanSize.limit}",
                color = Nf.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                maxLines = 1
            )
        }
        androidx.compose.material3.Slider(
            value = index.toFloat(),
            onValueChange = { select(Math.round(it)) },
            valueRange = 0f..choices.lastIndex.toFloat(),
            steps = (choices.size - 2).coerceAtLeast(0),
            thumb = {
                Box(Modifier.size(22.dp).clip(CircleShape).background(Nf.Bright).border(3.dp, Nf.SwitchOff, CircleShape))
            },
            track = {
                Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    val radius = CornerRadius(size.height / 2f)
                    val last = choices.lastIndex.coerceAtLeast(1)
                    val filled = size.width * index / last
                    drawRoundRect(Nf.SwitchOff, cornerRadius = radius)
                    drawRoundRect(Nf.TextSub, size = androidx.compose.ui.geometry.Size(filled, size.height), cornerRadius = radius)
                    for (step in 1 until last) {
                        drawCircle(
                            color = if (step < index) Nf.Bg.copy(alpha = 0.45f) else Nf.TextSub.copy(alpha = 0.6f),
                            radius = 1.5.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(size.width * step / last, size.height / 2f)
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .nfTvFocus(corner = 12.dp, grow = 1f)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when (event.key) {
                            Key.DirectionLeft -> select(index - 1)
                            Key.DirectionRight -> select(index + 1)
                            else -> false
                        }
                    }
                }
        )
        Text(
            text = if (scanSize.all) {
                "Проверим все. Это может занять больше 10 минут"
            } else {
                "До ${scanSize.minutes(pace)} мин. Закончим раньше, если найдём хорошие"
            },
            color = Nf.TextSub,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ScanDepthPicker(modifier: Modifier = Modifier) {
    val prefs = LocalContext.current.getPreferences()
    if (ScanSize.enabled(prefs)) {
        ScanSizeSlider(modifier)
        return
    }
    var all by remember { mutableStateOf(StrategyTester.checksAll(prefs)) }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NfSegmented(
            options = listOf("Быстро", "Все способы"),
            selectedIndex = if (all) 1 else 0,
            onSelect = {
                all = it == 1
                prefs.edit().putBoolean(StrategyTester.KEY_SCAN_ALL, all).apply()
            }
        )
        Text(
            text = if (all) "Подробно проверим каждый рабочий способ, это может занять 10 минут и больше" else "Подробно проверим только лучшие, обычно это 2–3 минуты",
            color = Nf.TextSub,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun rememberUsualWay(kind: NetworkKind?): com.rupleide.netfix.ui.components.UsualWay {
    val context = LocalContext.current
    val running by androidx.compose.runtime.produceState(com.rupleide.netfix.data.appStatus.first == com.rupleide.netfix.data.AppStatus.Running) {
        while (true) {
            value = com.rupleide.netfix.data.appStatus.first == com.rupleide.netfix.data.AppStatus.Running
            kotlinx.coroutines.delay(1000L)
        }
    }
    val version = StrategyTestManager.selectionVersion
    val result = if (kind == null || version < 0) null else StrategyTestManager.resultFor(kind, StrategyTestManager.selectedStrategyFor(context, kind))
    val elsewhere = remember(kind, version, result) { kind != null && StrategyTestManager.checkedOnOtherNetwork(context, kind, result) }
    return com.rupleide.netfix.ui.components.usualWay(
        running = running,
        checking = StrategyTestManager.isVerifying,
        checked = result != null && !elsewhere,
        working = result?.isWorking == true,
        opened = result?.totalOk ?: 0,
        videoBlocked = result?.video?.blocked == true
    )
}

@Composable
private fun NetworkCard(
    kind: NetworkKind,
    isCurrent: Boolean,
    dimmed: Boolean,
    onChange: () -> Unit,
    onVerify: (VerifyScope, String?) -> Unit,
    modifier: Modifier = Modifier,
    grouped: Boolean = false
) {
    val context = LocalContext.current
    val selectionVersion = StrategyTestManager.selectionVersion
    val selected = if (selectionVersion >= 0) StrategyTestManager.selectedStrategyFor(context, kind) else null
    val result = StrategyTestManager.resultFor(kind, selected)
    val busy = StrategyTestManager.isVerifying

    val kinds = StrategyTestManager.verifyKinds
    val index = kinds.indexOf(kind)
    val perKind = if (kinds.isEmpty()) 1 else (StrategyTestManager.verifyTotal / kinds.size).coerceAtLeast(1)
    val doneHere = (StrategyTestManager.verifyDone - index * perKind).coerceIn(0, perKind)
    val inRun = busy && index >= 0
    val waiting = inRun && StrategyTestManager.verifyDone < index * perKind
    val checking = inRun && !waiting && doneHere < perKind
    val needsNetwork = busy && StrategyTestManager.verifyNeeds == kind
    val showBar = checking && !needsNetwork

    val verdict = verdictOf(result)
    val statusText: String
    val statusColor: Color
    val dotColor: Color
    when {
        needsNetwork -> {
            statusText = StrategyTestManager.neededNetworkText(kind)
            statusColor = Nf.Yellow
            dotColor = Nf.Yellow
        }
        waiting -> {
            statusText = "Не проверен · проверим следующей"
            statusColor = Nf.TextSub
            dotColor = Nf.Muted
        }
        checking -> {
            statusText = if (perKind > 1) "Проверяем $doneHere из $perKind" else "Проверяем…"
            statusColor = Nf.Bright
            dotColor = Nf.Bright
        }
        selected == null -> {
            statusText = if (!dimmed) "Не проверен" else "Подключитесь к ней, чтобы выбрать"
            statusColor = Nf.TextSub
            dotColor = Nf.Muted
        }
        else -> {
            statusText = shortLabel(verdict) + if (result != null) " · сайты ${result.totalOk} из ${result.total}" + videoSuffix(result) else ""
            statusColor = verdict.textColor
            dotColor = verdict.dotColor
        }
    }

    val best = StrategyTestManager.verifyResults[kind]?.firstOrNull()?.strategy
    val recommended = result?.isWorking == true && sameStrategy(best, selected)
    val failing = result != null && result.totalOk == 0 && !busy
    val borderColor = when {
        checking || needsNetwork -> Nf.Bright.copy(alpha = 0.35f)
        failing && !dimmed -> Nf.Red.copy(alpha = 0.40f)
        else -> Nf.Line
    }
    val inactive = dimmed && !checking && !needsNetwork
    val shownStatusColor = if (inactive) Nf.TextSub else statusColor
    val shownDotColor = if (inactive) Nf.Muted else dotColor
    val animatedBorder by animateColorAsState(borderColor, tween(450), label = "networkBorder")
    val animatedDot by animateColorAsState(shownDotColor, tween(450), label = "networkDot")
    val animatedStatus by animateColorAsState(shownStatusColor, tween(450), label = "networkStatus")

    val unmeasured = result == null && !inRun && !needsNetwork
    val header: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!grouped) StatusDot(animatedDot, 10.dp)
            Text(
                text = kind.displayName,
                color = Nf.Text,
                fontWeight = FontWeight.Bold,
                fontSize = if (grouped) 15.sp else 17.sp,
                lineHeight = if (grouped) 20.sp else 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            AnimatedVisibility(
                visible = isCurrent,
                enter = fadeIn(tween(350)),
                exit = fadeOut(tween(250))
            ) {
                Tag("Вы здесь", Color(0x14FFFFFF), Color(0xFFD4D4D8))
            }
        }
    }
    val details: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (selected != null) StrategyTestManager.getStrategyName(selected, context) else "Способ не выбран",
                    color = Nf.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (grouped) 15.sp else 16.sp,
                    lineHeight = 22.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (recommended && !grouped) Tag("Рекомендуем", Color(0x12FFFFFF), Nf.TextSub, height = 22.dp, size = 11)
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showBar) {
                    NfProgress(
                        fraction = if (perKind > 1) doneHere / perKind.toFloat() else 0f,
                        modifier = Modifier.weight(1f),
                        indeterminate = true
                    )
                    Text(
                        text = statusText,
                        color = animatedStatus,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (grouped) 12.sp else 13.sp,
                        lineHeight = if (grouped) 16.sp else 18.sp,
                        maxLines = 1
                    )
                } else {
                    Text(
                        text = statusText,
                        color = animatedStatus,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (grouped) 12.sp else 13.sp,
                        lineHeight = if (grouped) 16.sp else 18.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!unmeasured) CheckedAtLine(kind, isCurrent, result, hidden = showBar || result == null)
        }
    }
    val actions: @Composable () -> Unit = {
        if (selected == null && !busy) {
            NfButton(
                text = "Выбрать способ",
                style = NfButtonStyle.Secondary,
                enabled = !StrategyTestManager.isTesting,
                onClick = onChange
            )
        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            NfButton(
                text = "Проверить",
                style = NfButtonStyle.Secondary,
                enabled = !busy && selected != null && !dimmed,
                modifier = Modifier.weight(1f),
                onClick = {
                    val target = if (kind == NetworkKind.Wifi) VerifyScope.Wifi else VerifyScope.Mobile
                    onVerify(target, selected)
                }
            )
            NfButton(
                text = "Сменить",
                style = NfButtonStyle.Secondary,
                enabled = !busy && !StrategyTestManager.isTesting && !dimmed,
                modifier = Modifier.weight(1f),
                onClick = onChange
            )
        }
    }
    if (!grouped) {
        NfCard(modifier = modifier, borderColor = animatedBorder, contentModifier = Modifier.animateContentSize(tween(300))) {
            header()
            details()
            if (!dimmed) actions()
        }
        return
    }
    Column(
        modifier = modifier.fillMaxWidth().animateContentSize(tween(300)).padding(horizontal = 10.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CardIcon(kindIcon(kind))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                header()
                details()
            }
        }
        if (!dimmed) actions()
    }
}

@Composable
private fun CardIcon(icon: ImageVector) {
    Box(
        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x0FFFFFFF)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = Nf.Text, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun networksBorder(current: NetworkKind?): Color {
    val context = LocalContext.current
    val version = StrategyTestManager.selectionVersion
    val result = if (current == null || version < 0) null else StrategyTestManager.resultFor(current, StrategyTestManager.selectedStrategyFor(context, current))
    val target = when {
        StrategyTestManager.isVerifying -> Nf.Bright.copy(alpha = 0.35f)
        result != null && result.totalOk == 0 -> Nf.Red.copy(alpha = 0.40f)
        else -> Nf.Line
    }
    val color by animateColorAsState(target, tween(450), label = "networksBorder")
    return color
}

@Composable
private fun CheckCard(
    scope: VerifyScope,
    onVerify: (VerifyScope, String?) -> Unit,
    focusRequester: FocusRequester,
    navBarFocusRequester: FocusRequester
) {
    val busy = StrategyTestManager.isVerifying
    val failure = !busy && StrategyTestManager.verifyIsError && StrategyTestManager.verifyMessage.isNotBlank()
    NfCard {
        val title: @Composable () -> Unit = {
            Text(
                "Проверить все способы",
                color = Nf.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                maxLines = 1,
                modifier = Modifier.heightIn(min = 22.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (failure) {
                    StatusDot(Nf.Red)
                    Text(
                        "Проверка прервалась: ${StrategyTestManager.verifyMessage.replace('\n', ' ')}",
                        color = Nf.RedText,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        "И выбрать лучший из найденных.",
                        color = Nf.TextSub,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
        title()

        NfButton(
            text = when {
                busy -> "Идёт проверка…"
                failure -> "Проверить ещё раз"
                else -> "Проверить"
            },
            style = NfButtonStyle.Soft,
            enabled = !busy,
            onClick = { onVerify(scope, null) },
            modifier = Modifier
                .focusRequester(focusRequester)
                .focusProperties { down = navBarFocusRequester }
        )
    }
}

@Composable
internal fun StageIllustration(icon: ImageVector, tint: Color, aura: Color, iconBackground: Color, iconBorder: Color, spinning: Boolean) {
    val animationsEnabled = rememberAnimationsEnabled()
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val height = when {
        !spinning && LocalIsTv.current -> 96.dp
        screenHeight < (if (spinning) 700 else 860) -> 170.dp
        else -> 250.dp
    }
    val spin = rememberInfiniteTransition(label = "stageSpin")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "stageAngle"
    )
    Box(modifier = Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(height).nfAura(aura))
        Canvas(modifier = Modifier.size(height * 0.86f)) {
            val stroke = Stroke(width = 1.dp.toPx())
            drawCircle(Color(0x14FFFFFF), radius = size.minDimension / 2f, style = stroke)
            drawCircle(Color(0x14FFFFFF), radius = size.minDimension / 2f * 0.72f, style = stroke)
            drawCircle(Color(0x0DFFFFFF), radius = size.minDimension / 2f * 0.44f, style = stroke)
        }
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(iconBackground)
                .border(1.dp, iconBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .size(32.dp)
                    .then(if (spinning) Modifier.rotate(if (animationsEnabled) angle else 0f) else Modifier.nfFloat())
            )
        }
    }
}

@Composable
private fun ScanStage(
    scanning: Boolean,
    onSettings: () -> Unit,
    bottomReserve: Dp,
    focusRequester: FocusRequester,
    navBarFocusRequester: FocusRequester
) {
    val context = LocalContext.current
    var breakSheetVisible by remember { mutableStateOf(false) }
    var scanSheetVisible by remember { mutableStateOf(false) }
    val foundNothing = StrategyTestManager.scanFoundNothing
    val viaCloudflare = com.rupleide.netfix.core.dpibypass.WarpBackup.enabled
    val canBeQuick = remember(viaCloudflare) { com.rupleide.netfix.core.dpibypass.WarpBackup.available(context) }
    LaunchedEffect(Unit) { com.rupleide.netfix.core.dpibypass.WarpBackup.refresh(context) }
    LaunchedEffect(com.rupleide.netfix.core.dpibypass.WarpBackup.scanRequested) { if (com.rupleide.netfix.core.dpibypass.WarpBackup.takeScanRequest()) StrategyTestManager.startTesting(context) }
    val screenHeight = LocalConfiguration.current.screenHeightDp
    val crowded = foundNothing || StrategyTestManager.scanVideoNowhere || StrategyTestManager.scanErrorText != null || LocalDensity.current.fontScale > 1.1f
    val lowScreen = !com.rupleide.netfix.ui.components.LocalIsTv.current &&
        (if (scanning) screenHeight < 560 else screenHeight < (if (canBeQuick) 820 else 740) || crowded)
    val tv = LocalIsTv.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (lowScreen) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .widthIn(max = 520.dp)
                .statusBarsPadding()
                .padding(
                    start = if (tv) com.rupleide.netfix.ui.components.NfTv.ContentStart else 24.dp,
                    end = if (tv) com.rupleide.netfix.ui.components.NfTv.Safe else 24.dp,
                    top = 12.dp,
                    bottom = bottomReserve + 16.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    text = "NetFix",
                    color = Nf.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp
                )
            }

            if (scanning || !viaCloudflare || !LocalIsTv.current) StageIllustration(
                icon = if (scanning) Icons.Default.Refresh else if (foundNothing) Icons.Default.Warning else Icons.Default.Search,
                tint = Nf.Text,
                aura = if (scanning) Nf.Bright.copy(alpha = 0.16f) else Nf.Bright.copy(alpha = 0.10f),
                iconBackground = Nf.Glass,
                iconBorder = if (scanning) Nf.Bright.copy(alpha = 0.5f) else Color(0x24FFFFFF),
                spinning = scanning
            )

            Column(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (scanning && StrategyTestManager.scanFinalTotal > 0) "Уточняем результат…" else if (scanning) "Ищем способ…" else if (viaCloudflare) "YouTube через Cloudflare" else if (foundNothing) "Способ не нашёлся" else if (canBeQuick) "Включите YouTube" else "Подберите способ обхода",
                    color = Nf.Text,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 24.sp,
                    lineHeight = 31.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (scanning && StrategyTestManager.scanFinalTotal > 0) "Подбор закончен. Сейчас подробно проверяем " + (if (StrategyTester.checksAll(context.getPreferences())) "каждый рабочий." else "лучшие. Это займёт около минуты.") else if (scanning) "Можно свернуть приложение, проверка продолжится." else if (viaCloudflare) "Подбор нужен, если Cloudflare не ответит или не откроется Discord." else if (foundNothing && canBeQuick) (if (com.rupleide.netfix.core.dpibypass.WarpBackup.justFailed) "Cloudflare тоже не подключился. Нажмите внизу «Если ничего не помогло»." else "Попробуйте Cloudflare, подбор ему не нужен.") else if (foundNothing) "Попробуйте ещё раз с большим числом способов или нажмите внизу «Если ничего не помогло»." else if (canBeQuick) "Через Cloudflare обычно до минуты. Подбор нужен, если он не поможет." else "NetFix сам найдёт способ, который работает у вашего интернета.",
                    color = Nf.TextSub,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center
                )
            }

            if (scanning) {
                val total = StrategyTestManager.totalStrategiesCount
                val finalTotal = StrategyTestManager.scanFinalTotal
                val inFinal = finalTotal > 0
                val done = if (inFinal) StrategyTestManager.scanFinalDone else StrategyTestManager.currentTestIndex
                val shownTotal = if (inFinal) finalTotal else total
                val fraction = if (shownTotal > 0) done / shownTotal.toFloat() else 0f
                val found = StrategyTestManager.testResults.count { StrategyTester.isSuccessfulStatus(it.third) }
                NfCard(modifier = Modifier.heightIn(min = 104.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            if (inFinal) "Уточняем лучшие: $done из $finalTotal" else "Проверено $done из $total",
                            color = Nf.Text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            maxLines = 1
                        )
                        Text(
                            "${(fraction * 100).toInt()}%",
                            color = Nf.Bright,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp
                        )
                    }
                    NfProgress(fraction, height = 8, indeterminate = inFinal && done == 0)
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (inFinal) {
                            Text(
                                "Первый этап ($total из $total) завершён",
                                color = Nf.TextSub,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        } else {
                            StatusDot(if (found > 0) Nf.Green else Nf.Muted)
                            Text(
                                if (found > 0) "Уже нашли $found рабочих" else "Рабочих пока нет",
                                color = if (found > 0) Nf.Green else Nf.TextSub,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (lowScreen) Spacer(modifier = Modifier.height(8.dp)) else Spacer(modifier = Modifier.weight(1f))

            if (scanning) {
                var confirmFinish by remember { mutableStateOf(false) }
                LaunchedEffect(confirmFinish) {
                    if (confirmFinish) {
                        kotlinx.coroutines.delay(4000L)
                        confirmFinish = false
                    }
                }
                if (StrategyTestManager.finishRequested) {
                    NfButton(
                        text = "Завершаем…",
                        style = NfButtonStyle.Secondary,
                        enabled = false,
                        onClick = {}
                    )
                } else if (StrategyTestManager.canFinishEarly) {
                    NfButton(
                        text = if (confirmFinish) "Точно завершить?" else "Завершить досрочно",
                        style = if (confirmFinish) NfButtonStyle.DangerSolid else NfButtonStyle.Secondary,
                        onClick = {
                            if (confirmFinish) {
                                confirmFinish = false
                                StrategyTestManager.finishScanEarly()
                            } else {
                                confirmFinish = true
                            }
                        }
                    )
                }
            } else {
                StrategyTestManager.scanErrorText?.let {
                    Text(it, color = Nf.Yellow, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)
                }
                if (viaCloudflare && canBeQuick) com.rupleide.netfix.ui.components.YoutubeRouteCard()
                val quickFirst = canBeQuick && !viaCloudflare
                val pickInSheet = canBeQuick && !LocalIsTv.current
                if (quickFirst) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        NfButton(
                            text = "Включить через Cloudflare",
                            onClick = { com.rupleide.netfix.core.dpibypass.WarpBackup.startQuickly(context) },
                            modifier = Modifier.focusRequester(focusRequester)
                        )
                        if (LocalIsTv.current || (LocalConfiguration.current.screenWidthDp >= 340 && LocalDensity.current.fontScale <= 1.1f)) com.rupleide.netfix.ui.components.NewBadge(
                            id = com.rupleide.netfix.core.whatsnew.WhatsNewIds.ROUTE_108,
                            modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 10.dp),
                            openWhatsNew = false,
                            onLight = !LocalIsTv.current
                        )
                    }
                } else if (LocalIsTv.current || !canBeQuick) {
                    ScanDepthPicker()
                }
                NfButton(
                    text = if (foundNothing) "Подобрать ещё раз" else "Подобрать способ",
                    style = if (canBeQuick) NfButtonStyle.Secondary else NfButtonStyle.Primary,
                    onClick = { if (pickInSheet) scanSheetVisible = true else StrategyTestManager.startTesting(context) },
                    modifier = (if (quickFirst) Modifier else Modifier.focusRequester(focusRequester))
                        .focusProperties { down = navBarFocusRequester }
                )
                if (!LocalIsTv.current) LinkText("Настройки YouTube", onClick = onSettings)
                if (foundNothing || StrategyTestManager.scanVideoNowhere) BreakThroughEntry(onClick = { breakSheetVisible = true })
            }
        }
        ScanSheet(visible = scanSheetVisible, again = false, onClose = { scanSheetVisible = false })
        BreakThroughConfirmSheet(visible = breakSheetVisible, onClose = { breakSheetVisible = false })
    }
}

@Composable
private fun SheetProgress(
    fraction: Float,
    color: Color?,
    caption: String,
    captionColor: Color,
    modifier: Modifier = Modifier,
    indeterminate: Boolean = false
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NfProgress(fraction, color = color, height = 8, indeterminate = indeterminate)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(caption, color = Nf.TextSub, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(
                "${(fraction * 100).toInt()}%",
                color = captionColor,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
            )
        }
    }
}

private fun verifyRows(context: android.content.Context): List<VerifyRow> {
    val single = StrategyTestManager.verifySingle
    return StrategyTestManager.verifyKinds.filterNot { it in StrategyTestManager.verifyFailedKinds }.mapNotNull { kind ->
        val result = (if (single != null) {
            StrategyTestManager.resultFor(kind, single)
        } else {
            StrategyTestManager.verifyResults[kind]?.firstOrNull()
        }) ?: return@mapNotNull null
        VerifyRow(
            kind = kind,
            strategyName = StrategyTestManager.getStrategyName(result.strategy, context),
            verdict = verdictOf(result),
            totalOk = result.totalOk,
            total = result.total
        )
    }
}

@Composable
private fun ResultRow(row: VerifyRow, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clip(shape)
            .background(Nf.Surface)
            .border(1.dp, Nf.LineSoft, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(imageVector = kindIcon(row.kind), contentDescription = null, tint = Nf.TextSub, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(row.kind.displayName, color = Nf.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                Text("сайты ${row.totalOk} из ${row.total}", color = Nf.TextSub, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Text(row.strategyName, color = Nf.TextSub, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
            StatusLine(shortLabel(row.verdict), row.verdict.textColor, row.verdict.dotColor)
        }
    }
}

private data class SheetHead(
    val icon: ImageVector,
    val tint: Color?,
    val spin: Boolean,
    val title: String,
    val subtitle: String,
    val close: String
)

@Composable
private fun VerifySheet(visible: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val verifying = StrategyTestManager.isVerifying
    val stopping = verifying && StrategyTestManager.verifyStopping
    val needs = StrategyTestManager.verifyNeeds
    val selectionVersion = StrategyTestManager.selectionVersion
    val done = StrategyTestManager.verifyDone
    val total = StrategyTestManager.verifyTotal
    val fraction = if (total > 0) done / total.toFloat() else 0f
    val cancelled = !verifying && StrategyTestManager.verifyCancelled
    val rows = if (verifying || cancelled || selectionVersion < 0) emptyList() else verifyRows(context)
    val failure = if (!verifying && StrategyTestManager.verifyIsError) StrategyTestManager.verifyMessage else ""
    val allFailed = rows.isEmpty() && failure.isNotBlank()
    val targets = scanTargetsLabel()

    val head = when {
        stopping -> SheetHead(Icons.Default.Refresh, Nf.Bright, true, "Останавливаем…", "Подождите пару секунд", "Свернуть")
        verifying && needs != null -> SheetHead(
            Icons.Default.WifiOff,
            Nf.Yellow,
            false,
            StrategyTestManager.neededNetworkText(needs),
            if (needs == NetworkKind.Mobile && StrategyTestManager.verifyWifiInTheWay) "С ним телефон отключает мобильную сеть. Проверка продолжится сама."
            else "Проверка продолжится сама, как только сеть появится.",
            "Свернуть"
        )
        verifying -> SheetHead(
            Icons.Default.Refresh,
            Nf.Bright,
            true,
            "Идёт проверка",
            StrategyTestManager.verifyMessage.ifBlank { "Проверяем адреса $targets" },
            "Свернуть"
        )
        rows.isNotEmpty() || allFailed -> SheetHead(
            if (allFailed) Icons.Default.Warning else Icons.Default.Check,
            if (allFailed) Nf.Yellow else Nf.Green,
            false,
            if (allFailed) "Проверка не удалась" else "Проверка завершена",
            when {
                allFailed -> failure.replace('\n', ' ')
                StrategyTestManager.verifySingle != null -> "Результат проверки выбранного способа."
                else -> "Лучшие способы уже выбраны."
            },
            "Готово"
        )
        else -> SheetHead(Icons.Default.Close, null, false, "Проверка остановлена", "Результаты не изменились.", "Закрыть")
    }

    NfBottomSheet(
        visible = visible,
        onDismiss = onClose,
        icon = head.icon,
        title = head.title,
        subtitle = head.subtitle,
        closeLabel = head.close,
        iconTint = head.tint,
        spinIcon = head.spin
    ) { entry ->
        when {
            stopping -> {
                SheetProgress(fraction, null, "Останавливаем проверку", Nf.Bright, entry(0), indeterminate = true)
            }
            verifying && needs != null -> {
                SheetProgress(fraction, Nf.Yellow, "На паузе · готово $done из $total", Nf.Yellow, entry(0))
                NfButton("Открыть настройки", style = NfButtonStyle.Secondary, modifier = entry(1), onClick = { StrategyTestManager.openConnectivitySettings(context) })
                NfButton("Остановить", style = NfButtonStyle.Secondary, modifier = entry(2), onClick = { StrategyTestManager.stopVerification() })
            }
            verifying -> {
                SheetProgress(fraction, null, "Готово $done из $total", Nf.Bright, entry(0), indeterminate = true)
                NfButton("Остановить", style = NfButtonStyle.Secondary, modifier = entry(1), onClick = { StrategyTestManager.stopVerification() })
            }
            rows.isNotEmpty() -> {
                rows.forEachIndexed { index, row -> ResultRow(row, entry(minOf(index, 3))) }
                if (failure.isNotBlank()) StatusLine(failure.replace('\n', ' '), Nf.RedText, Nf.Red)
            }
            else -> Unit
        }
    }
}

@Composable
private fun CheckProgressBanner(name: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .clip(shape)
            .background(Nf.Bright.copy(alpha = 0.08f))
            .border(1.dp, Nf.Bright.copy(alpha = 0.35f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
    ) {
        Text("Проверяем «$name»…", color = Nf.Bright, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        NfProgress(0f, indeterminate = true)
        Text("Открываем адреса ${scanTargetsLabel()}", color = Nf.TextSub, fontWeight = FontWeight.Medium, fontSize = 12.sp)
    }
}

@Composable
internal fun scanTargetsLabel(): String =
    if (StrategyTester.discordCheckEnabled(LocalContext.current.getPreferences())) "YouTube и Discord" else "YouTube"

@Composable
private fun CheckResultBanner(name: String, result: RankedConfig, modifier: Modifier = Modifier) {
    val verdict = verdictOf(result)
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 88.dp)
            .clip(shape)
            .background(verdict.dotColor.copy(alpha = 0.10f))
            .border(1.dp, verdict.dotColor.copy(alpha = 0.35f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(verdict.dotColor)
            Text("$name · ${verdict.label}", color = verdict.textColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Text(
            "${result.hostBreakdown}${result.video?.takeIf { it.shortText != verdict.label }?.let { " · ${it.detailText}" }.orEmpty()}",
            color = Nf.TextSub,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )
    }
}

private const val ADD_FORM_KEY = "\u0000add"
private const val SORT_BY_LATENCY_KEY = "strategy_sort_by_latency"
private const val SORT_MODE_KEY = "strategy_sort_mode"
private const val SORT_WORKING = "working"
private const val SORT_LATENCY = "latency"
private const val SORT_YOUTUBE = "youtube"
private const val SORT_DISCORD = "discord"
private val ALL_STRATEGY_SORTS = listOf(SORT_WORKING, SORT_YOUTUBE, SORT_DISCORD, SORT_LATENCY)

@Composable
private fun ChangeSheet(kind: NetworkKind?, onClose: () -> Unit, onVerify: (VerifyScope, String?) -> Unit) {
    val context = LocalContext.current
    var shownKind by remember { mutableStateOf(kind ?: NetworkKind.Wifi) }
    var order by remember { mutableStateOf<List<String>>(emptyList()) }
    var checked by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    var adding by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var addName by remember { mutableStateOf("") }
    var addCommand by remember { mutableStateOf("") }
    var editSource by remember { mutableStateOf<String?>(null) }
    val sortPrefs = remember { context.getSharedPreferences(context.packageName + "_preferences", android.content.Context.MODE_PRIVATE) }
    var sortKeys by remember {
        mutableStateOf(
            sortPrefs.getString(SORT_MODE_KEY, null)?.let { parseSortKeys(it, ALL_STRATEGY_SORTS) }
                ?: if (sortPrefs.getBoolean(SORT_BY_LATENCY_KEY, false)) listOf(SORT_LATENCY) else emptyList()
        )
    }
    LaunchedEffect(kind) {
        if (kind != null) {
            shownKind = kind
            val selectedNow = StrategyTestManager.selectedStrategyFor(context, kind)
            order = StrategyTestManager.configChoices(kind).sortedByDescending { sameStrategy(it, selectedNow) }
            checked = null
            editing = null
            adding = false
            addName = ""
            addCommand = ""
            editSource = null
        }
    }
    val selectionVersion = StrategyTestManager.selectionVersion
    val busy = StrategyTestManager.isVerifying
    val selected = if (selectionVersion >= 0) StrategyTestManager.selectedStrategyFor(context, shownKind) else null
    val liveChoices = StrategyTestManager.configChoices(shownKind).sortedByDescending { sameStrategy(it, selected) }
    val choices = if (order.isEmpty()) liveChoices else order
    val msOf = { strategy: String -> StrategyTestManager.resultFor(shownKind, strategy)?.averageMs }
    val discordChecked = selectionVersion >= 0 && choices.any { (StrategyTestManager.resultFor(shownKind, it)?.discordTotal ?: 0) > 0 }
    val sortOptions = listOfNotNull(
        SortOption(SORT_WORKING, "Работе", "работа"),
        SortOption(SORT_YOUTUBE, "YouTube", "YouTube"),
        SortOption(SORT_DISCORD, "Discord", "Discord").takeIf { discordChecked },
        SortOption(SORT_LATENCY, "Задержке", "задержка")
    )
    val activeSort = sortKeys.filter { key -> sortOptions.any { it.key == key } }
    val criteria = activeSort.map { key ->
        when (key) {
            SORT_WORKING -> StrategyOrdering.byOpened<String> { StrategyTestManager.resultFor(shownKind, it)?.let { r -> r.totalOk to r.total } }
            SORT_YOUTUBE -> StrategyOrdering.byOpened { StrategyTestManager.resultFor(shownKind, it)?.let { r -> r.youtubeOk to r.youtubeTotal } }
            SORT_DISCORD -> StrategyOrdering.byOpened { StrategyTestManager.resultFor(shownKind, it)?.let { r -> r.discordOk to r.discordTotal } }
            else -> StrategyOrdering.byLatency(msOf)
        }
    }
    val displayedChoices = if (selectionVersion < 0) choices else StrategyOrdering.sortedByCriteria(choices, criteria)
    val failure = !busy && StrategyTestManager.verifyIsError && StrategyTestManager.verifyMessage.isNotBlank()
    val empty = choices.isEmpty() && !adding
    val target = checked
    val targetName = target?.let { StrategyTestManager.getStrategyName(it, context) }
    val targetResult = if (target != null && selectionVersion >= 0) StrategyTestManager.resultFor(shownKind, target) else null

    val editingStrategy = if (empty || adding) null else editing
    val showDetail = editingStrategy != null
    val currentName = editingStrategy?.let { StrategyTestManager.getStrategyName(it, context) }.orEmpty()
    val nameChanged = showDetail && nameDraft.trim() != currentName

    val addProblem = remember(addCommand) { if (addCommand.isBlank()) null else problemInForm(addCommand) }
    val addReady = adding && addName.isNotBlank() && addCommand.isNotBlank() && addProblem == null
    val leaveForm: () -> Unit = {
        adding = false
        addName = ""
        addCommand = ""
        editSource = null
    }
    val saveNew: () -> Unit = {
        val source = editSource
        val typedName = addName.trim()
        val result = if (source != null) {
            val keepsBuiltInName = !StrategyTestManager.isCustomStrategy(source) && typedName == StrategyTestManager.getStrategyName(source, context)
            StrategyEdit.save(context, source, addCommand, if (keepsBuiltInName) "${typedName.take(30)} (изменён)" else typedName)
        } else {
            StrategyTestManager.addCustomStrategy(context, addCommand, typedName.ifBlank { null }, null)
        }
        when (result) {
            is StrategyTestManager.AddCustomStrategyResult.Added -> {
                android.widget.Toast.makeText(context, "Способ сохранён", android.widget.Toast.LENGTH_SHORT).show()
                val selectedNow = StrategyTestManager.selectedStrategyFor(context, shownKind)
                order = StrategyTestManager.configChoices(shownKind).sortedByDescending { sameStrategy(it, selectedNow) }
                if (source != null) {
                    nameDraft = StrategyTestManager.getStrategyName(result.command, context)
                    editing = result.command
                }
                leaveForm()
            }
            StrategyTestManager.AddCustomStrategyResult.Invalid ->
                android.widget.Toast.makeText(context, "Команда не подошла", android.widget.Toast.LENGTH_SHORT).show()
            is StrategyTestManager.AddCustomStrategyResult.AlreadyExists ->
                android.widget.Toast.makeText(context, "Такой способ уже есть: ${result.existingName}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val saveAdd: () -> Unit = {
        val source = editSource
        if (source != null && sanitizePastedByeDpiCommand(addCommand) == sanitizePastedByeDpiCommand(StrategyTester.buildRunnableCommand(source))) {
            val typedName = addName.trim()
            if (typedName != StrategyTestManager.getStrategyName(source, context)) {
                StrategyTestManager.renameStrategy(context, source, typedName)
            }
            nameDraft = typedName
            leaveForm()
        } else {
            saveNew()
        }
    }

    val commitAndBack: () -> Unit = {
        if (editingStrategy != null && nameChanged) {
            StrategyTestManager.renameStrategy(context, editingStrategy, nameDraft.trim().ifBlank { null })
        }
        editing = null
    }

    NfBottomSheet(
        visible = kind != null,
        onDismiss = when {
            adding && editSource != null -> leaveForm
            adding -> ({ adding = false })
            showDetail -> commitAndBack
            else -> onClose
        },
        icon = when {
            adding && editSource != null -> Icons.Default.Settings
            adding -> Icons.Default.Add
            empty -> Icons.Default.Search
            showDetail -> Icons.Default.Settings
            else -> kindIcon(shownKind)
        },
        title = when {
            adding && editSource != null -> "Изменить способ"
            adding -> "Свой способ"
            empty -> "Пока нечего выбрать"
            showDetail -> currentName
            shownKind == NetworkKind.Wifi -> "Способ для Wi-Fi"
            else -> "Способ для мобильной сети"
        },
        subtitle = when {
            adding && editSource?.let { StrategyTestManager.isCustomStrategy(it) } == true -> "После изменения проверьте способ заново."
            adding && editSource != null -> "Исходный способ останется, изменённый появится рядом."
            adding -> "Название и команда. Можно вставить код с другого устройства."
            empty -> "Подберите способ, и он появится здесь."
            showDetail -> "Название, команда, проверка и удаление."
            else -> "Нажмите, чтобы выбрать способ"
        },
        closeLabel = when {
            adding && addReady -> "Готово"
            adding -> "Назад"
            empty -> "Закрыть"
            showDetail && !nameChanged -> "Назад"
            else -> "Готово"
        },
        maxHeightFraction = 0.66f,
        fixedHeight = !empty && !showDetail && !adding,
        closeHighlighted = nameChanged || addReady,
        onConfirm = if (addReady) saveAdd else null,
        scrollResetKey = if (adding) ADD_FORM_KEY else editingStrategy,
        footer = if (!empty) {
            { entry ->
                AnimatedVisibility(
                    visible = !showDetail && !adding,
                    enter = fadeIn(tween(220)),
                    exit = ExitTransition.None
                ) {
                    Column {
                        Spacer(modifier = Modifier.height(8.dp))
                        AddStrategyRow(modifier = entry(5), enabled = !busy, onClick = { adding = true })
                    }
                }
            }
        } else {
            null
        }
    ) { entry ->
        if (empty) {
            NfButton("Подобрать способ", style = NfButtonStyle.Secondary, modifier = entry(0), onClick = {
                onClose()
                StrategyTestManager.startTesting(context)
            })
        } else {
            AnimatedContent(
                targetState = if (adding) ADD_FORM_KEY else editingStrategy,
                modifier = Modifier.fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState != null
                    (fadeIn(tween(260, delayMillis = 60)) +
                        slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { if (forward) it / 5 else -it / 5 })
                        .togetherWith(
                            fadeOut(tween(160)) +
                                slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) -it / 5 else it / 5 }
                        )
                        .using(SizeTransform(clip = false) { _, _ -> snap() })
                },
                label = "sheetBody"
            ) { screenKey ->
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (screenKey == ADD_FORM_KEY) {
                        AddStrategyForm(
                            name = addName,
                            command = addCommand,
                            problem = addProblem,
                            onNameChange = { addName = it.take(40) },
                            onCommandChange = { pasted ->
                                val shared = if (pasted.contains(com.rupleide.netfix.core.dpibypass.StrategyShare.MARKER)) {
                                    com.rupleide.netfix.core.dpibypass.StrategyShare.extract(pasted)
                                } else null
                                val coded = if (shared == null) StrategyCode.strategyFor(pasted) else null
                                addCommand = shared?.command ?: coded?.let { StrategyTester.buildRunnableCommand(it) } ?: pasted
                                if (addName.isBlank() && coded != null) addName = StrategyTestManager.getStrategyName(coded, context).take(40)
                                if (addName.isBlank() && shared?.name != null) addName = shared.name.take(40)
                            },
                            entry = entry
                        )
                    } else if (screenKey != null) {
                        ConfigDetail(
                            kind = shownKind,
                            strategy = screenKey,
                            busy = busy,
                            checking = busy && sameStrategy(screenKey, target),
                            nameText = nameDraft,
                            onNameChange = { nameDraft = it.take(40) },
                            entry = entry,
                            onEdit = {
                                addName = nameDraft.trim().ifBlank { StrategyTestManager.getStrategyName(screenKey, context) }
                                addCommand = StrategyTester.buildRunnableCommand(screenKey)
                                editSource = screenKey
                                adding = true
                            },
                            onVerify = { scope, only ->
                                checked = only
                                onVerify(scope, only)
                            },
                            onSelected = onClose,
                            onDeleted = {
                                order = order.filter { !sameStrategy(it, screenKey) }
                                editing = null
                            }
                        )
                    } else {
                        if (targetName != null && busy) {
                            CheckProgressBanner(targetName, entry(0))
                        } else if (targetName != null && targetResult != null) {
                            CheckResultBanner(targetName, targetResult, entry(0))
                        }
                        if (failure) {
                            val shape = RoundedCornerShape(14.dp)
                            Row(
                                modifier = entry(0)
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(shape)
                                    .background(Nf.Red.copy(alpha = 0.10f))
                                    .border(1.dp, Nf.Red.copy(alpha = 0.30f), shape)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = Nf.RedText, modifier = Modifier.size(20.dp))
                                Text(
                                    "Не удалось проверить: ${StrategyTestManager.verifyMessage.replace('\n', ' ')}",
                                    color = Nf.RedText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (choices.size > 1) {
                            SortMenu(
                                options = sortOptions,
                                selectedKeys = activeSort,
                                onChange = { keys ->
                                    sortKeys = keys
                                    sortPrefs.edit().putString(SORT_MODE_KEY, keys.joinToString(",")).apply()
                                },
                                modifier = entry(0)
                            )
                        }
                        displayedChoices.forEachIndexed { index, strategy ->
                            ConfigRow(
                                kind = shownKind,
                                strategy = strategy,
                                isSelected = sameStrategy(strategy, selected),
                                busy = busy,
                                checking = busy && sameStrategy(strategy, target),
                                modifier = entry(minOf(index + 1, 4)),
                                onSelected = onClose,
                                onOpen = {
                                    nameDraft = StrategyTestManager.getStrategyName(strategy, context)
                                    editing = strategy
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddStrategyRow(modifier: Modifier = Modifier, enabled: Boolean, onClick: () -> Unit) {
    val haptics = rememberNetFixHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    val dashColor = if (focused) Color.White else Color(0x38FFFFFF)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .nfTvFocus(corner = 14.dp, wide = true)
            .clip(shape)
            .drawBehind {
                drawRoundRect(
                    color = dashColor,
                    cornerRadius = CornerRadius(14.dp.toPx()),
                    style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f))
                    )
                )
            }
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled) {
                haptics(NetFixHaptic.Tap)
                onClick()
            }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .drawBehind {
                    drawCircle(
                        color = Color(0x47FFFFFF),
                        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f)))
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = Nf.Text, modifier = Modifier.size(14.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                "Добавить свой способ",
                color = Nf.Text,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                lineHeight = 20.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "Своя командная строка",
                color = Nf.TextSub,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 1
            )
        }
    }
}

private fun problemInForm(text: String): String? = when {
    StrategyCode.looksLikeCode(text) -> "Такого кода нет в этой версии NetFix. Обновите приложение на обоих устройствах"
    text.trim().startsWith("NF", ignoreCase = true) -> "В коде должно быть шесть знаков после NF-"
    else -> StrategyCommandCheck.problemIn(text, ownProxyAllowed = true)
}

@Composable
private fun AddStrategyForm(
    name: String,
    command: String,
    problem: String?,
    onNameChange: (String) -> Unit,
    onCommandChange: (String) -> Unit,
    entry: @Composable (Int) -> Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        NfInputField(
            value = name,
            onValueChange = onNameChange,
            placeholder = "Название способа",
            modifier = entry(0)
        )
        Box(
            modifier = entry(1)
                .fillMaxWidth()
                .heightIn(min = 160.dp)
                .nfTvFocus(corner = 12.dp, grow = 1f)
                .clip(shape)
                .background(Nf.Surface)
                .border(1.dp, Nf.Line, shape)
                .padding(14.dp)
        ) {
            if (command.isEmpty()) {
                Text("Командная строка", color = Nf.TextOff, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            BasicTextField(
                value = command,
                onValueChange = onCommandChange,
                textStyle = TextStyle(color = Nf.Text, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(Nf.Bright),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 132.dp)
                    .nfTvKeyboardOnCenter()
            )
        }
        if (problem != null) {
            Text(
                text = problem,
                color = Nf.RedText,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
internal fun RadioMark(selected: Boolean) {
    Box(
        modifier = Modifier
            .size(22.dp)
            .clip(CircleShape)
            .then(
                if (selected) Modifier.background(Nf.Green)
                else Modifier.border(2.dp, Color(0x47FFFFFF), CircleShape)
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun GearButton(enabled: Boolean, onClick: () -> Unit) {
    val haptics = rememberNetFixHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(40.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .clip(shape)
            .background(Nf.SurfacePressed)
            .border(if (focused) 2.dp else 1.dp, if (focused) Color.White else Nf.Line, shape)
            .clickable(interactionSource = interactionSource, indication = null, enabled = enabled) {
                haptics(NetFixHaptic.Tap)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.Settings, contentDescription = "Настроить способ", tint = Color(0xFFA1A1A1), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ConfigRow(
    kind: NetworkKind,
    strategy: String,
    isSelected: Boolean,
    busy: Boolean,
    checking: Boolean,
    modifier: Modifier,
    onSelected: () -> Unit,
    onOpen: () -> Unit
) {
    val context = LocalContext.current
    val result = StrategyTestManager.resultFor(kind, strategy)
    val verdict = verdictOf(result)
    val failing = result != null && result.totalOk == 0 && !checking
    val shape = RoundedCornerShape(14.dp)
    val borderColor = when {
        isSelected -> Nf.Green.copy(alpha = 0.8f)
        checking -> Nf.Bright.copy(alpha = 0.45f)
        failing -> Nf.Red.copy(alpha = 0.40f)
        else -> Color(0x14FFFFFF)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .graphicsLayer { alpha = if (busy && !checking) 0.6f else 1f }
            .nfTvFocus(corner = 14.dp, inside = true)
            .clip(shape)
            .background(if (isSelected) Nf.Green.copy(alpha = 0.07f) else Nf.Surface)
            .border(if (isSelected) 2.dp else 1.dp, borderColor, shape)
            .padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 72.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = !busy
                ) {
                    if (!isSelected) StrategyTestManager.chooseConfigFor(context, kind, strategy)
                    onSelected()
                }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        RadioMark(isSelected)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = StrategyTestManager.getStrategyName(strategy, context),
                    color = Nf.Text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!checking && result != null && result.averageMs > 0) {
                    Text(
                        text = "${result.averageMs} мс",
                        color = Nf.TextSub,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        maxLines = 1
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (checking) {
                    NfProgress(0f, modifier = Modifier.width(56.dp), height = 4, indeterminate = true)
                }
                Text(
                    text = when {
                        checking -> "Проверяем…"
                        result == null -> "Не проверен"
                        else -> listOfNotNull(result.video?.shortText, result.hostBreakdown).joinToString("\n")
                    },
                    color = if (checking) Nf.Bright else verdict.textColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        }
        GearButton(enabled = !busy, onClick = onOpen)
    }
}

@Composable
private fun CommandBlock(command: String, enabled: Boolean, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = rememberNetFixHaptics()
    val isTv = LocalIsTv.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .nfTvFocus(corner = 12.dp, grow = 1f)
            .clip(shape)
            .background(Nf.Surface)
            .border(1.dp, Nf.Line, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = enabled) {
                haptics(NetFixHaptic.Tap)
                onEdit()
            }
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = if (isTv) 14.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Команда",
                    color = Nf.TextSub,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
                if (enabled) Icon(androidx.compose.material.icons.Icons.Default.Edit, contentDescription = "Изменить", tint = Nf.TextSub, modifier = Modifier.size(14.dp))
            }
            Text(
                text = command,
                color = Nf.Text,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!isTv) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(shape)
                    .clickable {
                        haptics(NetFixHaptic.Tap)
                        com.rupleide.netfix.core.help.HelpReport.copyText(context, command)
                        android.widget.Toast.makeText(context, "Команда скопирована", android.widget.Toast.LENGTH_SHORT).show()
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Скопировать команду", tint = Nf.TextSub, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ConfigDetail(
    kind: NetworkKind,
    strategy: String,
    busy: Boolean,
    checking: Boolean,
    nameText: String,
    onNameChange: (String) -> Unit,
    entry: @Composable (Int) -> Modifier,
    onEdit: () -> Unit,
    onVerify: (VerifyScope, String?) -> Unit,
    onSelected: () -> Unit,
    onDeleted: () -> Unit
) {
    val context = LocalContext.current
    val selectionVersion = StrategyTestManager.selectionVersion
    val result = StrategyTestManager.resultFor(kind, strategy)
    val verdict = verdictOf(result)
    val isSelected = sameStrategy(StrategyTestManager.selectedStrategyFor(context, kind), strategy)
    val usedByAnyNetwork = selectionVersion >= 0 && NetworkKind.values().any {
        sameStrategy(StrategyTestManager.selectedStrategyFor(context, it), strategy)
    }
    val canDelete = !usedByAnyNetwork && !busy
    var confirmDelete by remember(strategy) { mutableStateOf(false) }
    val command = remember(strategy) { StrategyTester.buildRunnableCommand(strategy) }
    var qrVisible by remember(strategy) { mutableStateOf(false) }
    LaunchedEffect(confirmDelete) {
        if (confirmDelete) {
            kotlinx.coroutines.delay(4000L)
            confirmDelete = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Crossfade(targetState = checking, animationSpec = tween(220), label = "plate") { isChecking ->
    if (isChecking) {
        CheckProgressBanner(StrategyTestManager.getStrategyName(strategy, context), entry(0))
    } else {
        val shape = RoundedCornerShape(14.dp)
        Column(
            modifier = entry(0)
                .fillMaxWidth()
                .heightIn(min = 88.dp)
                .clip(shape)
                .background(verdict.dotColor.copy(alpha = if (result == null) 0.06f else 0.10f))
                .border(1.dp, verdict.dotColor.copy(alpha = if (result == null) 0.20f else 0.35f), shape)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
        ) {
            StatusLine(
                text = verdict.label + if (result != null) " · сайты ${result.totalOk} из ${result.total}" else "",
                color = verdict.textColor,
                dotColor = verdict.dotColor
            )
            Text(
                text = if (result != null) {
                    "${kind.displayName} · ${result.hostBreakdown}${result.video?.takeIf { it.shortText != verdict.label }?.let { "\n${it.detailText}" }.orEmpty()}"
                } else {
                    "${kind.displayName} · нажмите «Проверить»"
                },
                color = Nf.TextSub,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
    }

    NfInputField(
        value = nameText,
        onValueChange = onNameChange,
        placeholder = "Название способа",
        modifier = entry(1)
    )

    CommandBlock(command = command, enabled = !busy, onEdit = onEdit, modifier = entry(2))

    Row(modifier = entry(2).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NfButton(
            text = "Проверить",
            style = NfButtonStyle.Soft,
            enabled = !busy,
            modifier = Modifier.weight(1f),
            onClick = {
                val scope = if (kind == NetworkKind.Wifi) VerifyScope.Wifi else VerifyScope.Mobile
                onVerify(scope, strategy)
            }
        )
        NfButton(
            text = if (isSelected) "Выбран" else "Выбрать",
            style = if (isSelected) NfButtonStyle.Chosen else NfButtonStyle.Soft,
            enabled = !isSelected && !busy,
            modifier = Modifier.weight(1f),
            onClick = {
                StrategyTestManager.chooseConfigFor(context, kind, strategy)
                onSelected()
            }
        )
    }
    }

    Box(modifier = entry(3)) {
        NfButton(
            text = "Поделиться способом",
            style = NfButtonStyle.Secondary,
            onClick = {
                if (command.length <= StrategyCode.MAX_QR_LENGTH && command.all { it.code < 128 }) {
                    qrVisible = true
                } else {
                    com.rupleide.netfix.ui.components.shareStrategy(context, nameText, strategy)
                }
            }
        )
        com.rupleide.netfix.ui.components.NewBadge(
            id = com.rupleide.netfix.core.whatsnew.WhatsNewIds.CODE_108,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 10.dp),
            openWhatsNew = false
        )
    }

    if (qrVisible) {
        val code = remember(strategy) { StrategyCode.codeOf(strategy) }
        com.rupleide.netfix.ui.components.QrLinkDialog(
            url = command,
            label = nameText.ifBlank { "Способ NetFix" },
            onDismiss = { qrVisible = false },
            displayText = if (code != null) {
                "Код: $code\nВведите его на другом устройстве в «Добавить свой способ». Нужна такая же версия NetFix или новее."
            } else {
                "Отсканируйте камерой, скопируйте команду и вставьте её на другом устройстве в «Добавить свой способ»."
            },
            displayMaxLines = 8,
            actionLabel = "Отправить текстом",
            onAction = {
                qrVisible = false
                com.rupleide.netfix.ui.components.shareStrategy(context, nameText, strategy)
            }
        )
    }

    NfButton(
        text = if (canDelete && confirmDelete) "Точно удалить?" else "Удалить способ",
        style = when {
            !canDelete -> NfButtonStyle.Secondary
            confirmDelete -> NfButtonStyle.DangerSolid
            else -> NfButtonStyle.Danger
        },
        enabled = canDelete,
        modifier = entry(4),
        onClick = {
            if (confirmDelete) {
                StrategyTestManager.deleteStrategy(context, strategy)
                onDeleted()
            } else {
                confirmDelete = true
            }
        }
    )
    }
}

private data class ResultToast(
    val title: String,
    val lines: List<String>,
    val tint: Color,
    val icon: ImageVector
)

private fun toastFor(rows: List<VerifyRow>): ResultToast {
    val allWorking = rows.all { it.verdict.label == "Работает" }
    val noneWorking = rows.all { it.totalOk == 0 }
    return ResultToast(
        title = when {
            allWorking -> "Проверка прошла успешно"
            noneWorking -> "Способ не работает"
            else -> "Проверка завершена"
        },
        lines = rows.map { "${if (it.kind == NetworkKind.Wifi) "Wi-Fi" else "Мобильная"} · ${it.strategyName}: сайты ${it.totalOk} из ${it.total}" },
        tint = when {
            allWorking -> Nf.Green
            noneWorking -> Nf.Red
            else -> Nf.Yellow
        },
        icon = if (noneWorking) Icons.Default.Warning else Icons.Default.Check
    )
}

@Composable
private fun Modifier.nfEnterOnOpen(openedAt: Long, index: Int): Modifier {
    val justOpened = remember { android.os.SystemClock.uptimeMillis() - openedAt < 700L }
    return if (justOpened) nfEnter(index) else this
}

@Composable
private fun ResultToastHost(toast: ResultToast?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var lastShown by remember { mutableStateOf<ResultToast?>(null) }
    if (toast != null) lastShown = toast
    val shown = lastShown
    AnimatedVisibility(
        visible = toast != null,
        modifier = modifier,
        enter = fadeIn(tween(220)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { -it },
        exit = fadeOut(tween(200)) + slideOutVertically(tween(260, easing = FastOutSlowInEasing)) { -it }
    ) {
        if (shown != null) {
            val shape = RoundedCornerShape(20.dp)
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Nf.Sheet)
                    .border(1.dp, shown.tint.copy(alpha = 0.55f), shape)
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(shown.tint.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(shown.icon, contentDescription = null, tint = shown.tint, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(shown.title, color = Nf.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    shown.lines.forEach { line ->
                        Text(line, color = Nf.TextSub, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
