package com.rupleide.netfix.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.rupleide.netfix.core.debug.DiagnosticReport
import com.rupleide.netfix.core.dpibypass.BreakOutcome
import com.rupleide.netfix.core.dpibypass.BreakPlan
import com.rupleide.netfix.core.dpibypass.BreakResult
import com.rupleide.netfix.core.dpibypass.BreakStep
import com.rupleide.netfix.core.dpibypass.BreakThrough
import com.rupleide.netfix.core.dpibypass.WarpBackup
import com.rupleide.netfix.ui.components.Nf
import com.rupleide.netfix.ui.components.NfBottomSheet
import com.rupleide.netfix.ui.components.NfButton
import com.rupleide.netfix.ui.components.nfEnter
import com.rupleide.netfix.ui.components.NfButtonStyle
import com.rupleide.netfix.ui.components.NfProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun BreakThroughConfirmSheet(visible: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(visible) { if (visible) sure = false }
    NfBottomSheet(
        visible = visible,
        onDismiss = onClose,
        icon = Icons.Default.PlayCircle,
        title = if (sure) "Точно начать?" else "Пробить YouTube?",
        subtitle = if (sure) "До 15 минут, раньше закончим, если видео пойдёт" else "Когда обычный подбор не помог",
        closeLabel = "Отмена",
        footer = { entry ->
            Spacer(Modifier.height(16.dp))
            NfButton(
                text = if (sure) "Начать" else "Продолжить",
                style = NfButtonStyle.Secondary,
                modifier = entry(1),
                onClick = {
                    if (sure) {
                        onClose()
                        if (WarpBackup.available(context) && !WarpBackup.agreed(context)) WarpBackup.askBeforeBreak() else BreakThrough.start(context)
                    } else {
                        sure = true
                    }
                }
            )
        }
    ) { entry ->
        Text(
            text = if (sure) {
                "YouTube и Discord в это время не откроются. Не сворачивайте NetFix. Остановить можно в любой момент."
            } else {
                "NetFix сам попробует все способы, Cloudflare и DNS. Не получится, вернёт ваши настройки."
            },
            color = Nf.TextSub,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = entry(0).fillMaxWidth()
        )
    }
}

@Composable
fun BreakThroughScreen(modifier: Modifier = Modifier) {
    val outcome = BreakThrough.outcome
    val running = BreakThrough.isRunning
    val focus = remember { FocusRequester() }
    var confirmStop by remember { mutableStateOf(false) }
    LaunchedEffect(confirmStop) {
        if (confirmStop) {
            delay(4000L)
            confirmStop = false
        }
    }
    LaunchedEffect(running) {
        delay(200L)
        runCatching { focus.requestFocus() }
    }
    val stop = {
        if (confirmStop) {
            confirmStop = false
            BreakThrough.stop()
        } else {
            confirmStop = true
        }
    }
    BackHandler { if (running) stop() else BreakThrough.close() }
    FullScreenWhile(running)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Nf.Bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
            .focusGroup()
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (running || outcome != null) androidx.compose.runtime.key(running) {
                Column(
                    modifier = Modifier.nfEnter(1),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (running) {
                        RunningContent()
                        val returning = BreakThrough.stopping || BreakThrough.step == BreakStep.Back
                        NfButton(
                            text = if (returning) "Возвращаю настройки…" else if (confirmStop) "Точно остановить?" else "Остановить",
                            style = if (confirmStop && !returning) NfButtonStyle.DangerSolid else NfButtonStyle.Secondary,
                            enabled = !returning,
                            modifier = Modifier.focusRequester(focus),
                            onClick = stop
                        )
                    } else if (outcome != null) {
                        OutcomeContent(outcome, focus)
                    }
                }
            }
        }
    }
}

@Composable
private fun FullScreenWhile(running: Boolean) {
    val view = LocalView.current
    DisposableEffect(running) {
        val window = (view.context as? Activity)?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        if (running) {
            view.keepScreenOn = true
            bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (running) {
                view.keepScreenOn = false
                bars?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

@Composable
private fun RunningContent() {
    var passed by remember { mutableStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            passed = (System.currentTimeMillis() - BreakThrough.startedAt).coerceAtLeast(0L)
            delay(500L)
        }
    }
    StageIllustration(
        icon = Icons.Default.Refresh,
        tint = Nf.Text,
        aura = Nf.Bright.copy(alpha = 0.16f),
        iconBackground = Nf.Glass,
        iconBorder = Nf.Bright.copy(alpha = 0.5f),
        spinning = true
    )
    Title(BreakThrough.step.title)
    Text(
        text = BreakThrough.detail,
        color = Nf.TextSub,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.heightIn(min = 40.dp)
    )
    NfCard {
        Text(
            text = "Прошло %d:%02d".format(passed / 60_000, passed / 1000 % 60),
            color = Nf.Text,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 22.sp
        )
        NfProgress(passed / BreakPlan.TOTAL_MS.toFloat(), height = 8)
        Caption("Всего до 15 минут")
    }
}

@Composable
private fun OutcomeContent(outcome: BreakOutcome, focus: FocusRequester) {
    val context = LocalContext.current
    var sending by remember { mutableStateOf(false) }
    val good = outcome.result == BreakResult.Works
    val tint = if (good) Nf.Green else Nf.Yellow
    StageIllustration(
        icon = if (good) Icons.Default.Check else Icons.Default.Warning,
        tint = tint,
        aura = tint.copy(alpha = 0.14f),
        iconBackground = Nf.Glass,
        iconBorder = tint.copy(alpha = 0.4f),
        spinning = false
    )
    Title(outcome.title)
    Text(
        text = outcome.text,
        color = Nf.TextSub,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        textAlign = TextAlign.Center
    )
    if (!good && !outcome.backupTried && outcome.result != BreakResult.NotStarted && remember { WarpBackup.canOffer(context) } && !WarpBackup.enabled) {
        NfButton(
            text = "Включить через Cloudflare",
            style = NfButtonStyle.Secondary,
            onClick = { WarpBackup.ask() }
        )
    }
    if (outcome.canSearchOther) {
        NfButton(
            text = "Искать другой способ",
            style = NfButtonStyle.Secondary,
            onClick = { BreakThrough.start(context, searchOther = true) }
        )
    }
    if (outcome.result == BreakResult.Nothing || outcome.result == BreakResult.Partly) {
        LaunchedEffect(sending) {
            if (!sending) return@LaunchedEffect
            val message = withContext(Dispatchers.IO) { DiagnosticReport.shareOrSave(context.applicationContext) }
            message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
            sending = false
        }
        NfButton(
            text = if (sending) "Готовлю отчёт…" else "Отправить отчёт",
            style = NfButtonStyle.Secondary,
            enabled = !sending,
            onClick = { sending = true }
        )
    }
    NfButton(
        text = if (good) "Готово" else "Закрыть",
        style = NfButtonStyle.Secondary,
        modifier = Modifier.focusRequester(focus),
        onClick = { BreakThrough.close() }
    )
}

@Composable
private fun Title(text: String) {
    Text(
        text = text,
        color = Nf.Text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun Caption(text: String) {
    Text(text, color = Nf.TextSub, fontWeight = FontWeight.Medium, fontSize = 13.sp)
}
