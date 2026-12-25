package com.rupleide.netfix.ui.components

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.core.PrivateDnsSettings
import com.rupleide.netfix.core.help.AiAction
import com.rupleide.netfix.core.help.AiOutcome
import com.rupleide.netfix.core.help.AiState
import com.rupleide.netfix.core.help.AiUnlock
import com.rupleide.netfix.core.help.AiVerdict

@Composable
fun AiUnlockSheet(onChanged: () -> Unit, onOpenModes: () -> Unit, onPhoneDns: (String) -> Unit) {
    val context = LocalContext.current
    androidx.lifecycle.compose.LifecycleResumeEffect(context) {
        AiUnlock.returnedFromPhoneSettings(context)
        onPauseOrDispose { }
    }
    val running = AiUnlock.isRunning
    var lastOutcome by remember { mutableStateOf<AiOutcome?>(null) }
    val outcome = AiUnlock.outcome ?: lastOutcome.takeIf { !running }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) AiUnlock.start(context) else AiUnlock.consentDenied()
    }
    LaunchedEffect(AiUnlock.consent) {
        val intent = AiUnlock.consent ?: return@LaunchedEffect
        AiUnlock.consentAsked()
        launcher.launch(intent)
    }
    LaunchedEffect(running, AiUnlock.outcome) {
        if (running) lastOutcome = null else AiUnlock.outcome?.let { lastOutcome = it }
        if (!running) onChanged()
    }
    NfBottomSheet(
        visible = AiUnlock.visible,
        onDismiss = { if (running) AiUnlock.stop() else AiUnlock.close() },
        icon = when {
            running -> Icons.Default.Refresh
            outcome?.good == true -> Icons.Default.Check
            outcome != null -> Icons.Default.Warning
            else -> Icons.Default.AutoAwesome
        },
        iconTint = when {
            running || outcome == null -> null
            outcome.good -> Nf.Green
            else -> Nf.Yellow
        },
        spinIcon = running,
        title = when {
            running && AiUnlock.checkingPhone -> "Проверяю DNS"
            running || outcome == null -> "Разблокирую нейросети"
            else -> outcome.title
        },
        subtitle = if (running && !AiUnlock.checkingPhone) "Обычно до двух минут" else "ChatGPT и Gemini",
        closeLabel = when {
            AiUnlock.stopping -> "Останавливаю…"
            running -> "Остановить"
            outcome?.phoneDns != null -> "Оставить только в NetFix"
            else -> "Готово"
        },
        maxHeightFraction = 0.75f
    ) { entry ->
        Text(
            text = if (running || outcome == null) AiUnlock.progress else outcome.text,
            color = Nf.TextSub,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = entry(0).fillMaxWidth()
        )
        if (running) NfProgress(fraction = 0f, modifier = entry(1), indeterminate = true)
        if (!running && outcome != null && outcome.verdicts.isNotEmpty()) AiVerdictList(outcome.verdicts, entry(1))
        val phoneDns = outcome?.phoneDns
        if (!running && phoneDns != null) {
            NfButton(
                text = "Включить на весь телефон",
                style = NfButtonStyle.Secondary,
                modifier = entry(1),
                onClick = {
                    AiUnlock.choosePhoneDns(phoneDns)
                    onPhoneDns(phoneDns.name)
                }
            )
        }
        val action = outcome?.action
        if (!running && action != null) {
            NfButton(
                text = when (action) {
                    AiAction.OpenModes -> "Режим работы"
                    AiAction.OpenPrivateDns -> "Открыть настройки"
                    AiAction.OpenHelper -> "Открыть помощник"
                },
                style = NfButtonStyle.Secondary,
                modifier = entry(2),
                onClick = {
                    AiUnlock.close()
                    when (action) {
                        AiAction.OpenModes -> onOpenModes()
                        AiAction.OpenPrivateDns -> PrivateDnsSettings.open(context)
                        AiAction.OpenHelper -> com.rupleide.netfix.data.helpOpenRequestGlobal = ""
                    }
                }
            )
        }
    }
}

@Composable
private fun AiVerdictList(verdicts: List<AiVerdict>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Nf.Surface)
            .border(1.dp, Nf.LineSoft, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        verdicts.forEach { verdict ->
            val color = when (verdict.state) {
                AiState.Passed -> Nf.Green
                AiState.CountryRefused -> Nf.Yellow
                AiState.Closed -> Nf.Red
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NfStatusDot(color, 8.dp)
                Text(verdict.service, color = Nf.Text, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(verdict.short, color = Nf.TextSub, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
