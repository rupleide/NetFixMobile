package com.rupleide.netfix.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.rupleide.netfix.core.dpibypass.StreamProbeResult
import com.rupleide.netfix.core.dpibypass.WarpState
import com.rupleide.netfix.core.help.HelpMeasure
import java.util.Locale
import kotlinx.coroutines.launch

sealed interface VideoCheck {
    data object Idle : VideoCheck
    data object Running : VideoCheck
    data class Done(val result: StreamProbeResult?) : VideoCheck
}

data class VideoCheckText(val subtitle: String, val value: String? = null)

fun videoCheckText(state: WarpState, check: VideoCheck): VideoCheckText = when (state) {
    WarpState.Working -> when (check) {
        VideoCheck.Idle -> VideoCheckText("Узнать скорость через Cloudflare")
        VideoCheck.Running -> VideoCheckText("Качаем кусок ролика…")
        is VideoCheck.Done -> {
            val result = check.result
            when {
                result == null || !result.loaded -> VideoCheckText("Видео не загрузилось, нажмите ещё раз")
                result.speedKbps <= 0 -> VideoCheckText("Видео грузится, скорость не измерилась")
                else -> VideoCheckText(HelpMeasure.videoQualityFor(result.speedKbps).replaceFirstChar { it.titlecase(Locale("ru")) }, speedLabel(result.speedKbps))
            }
        }
    }
    WarpState.Connecting -> VideoCheckText("Подождите, Cloudflare подключается")
    WarpState.Silent -> VideoCheckText("Cloudflare сейчас не отвечает")
    WarpState.Waiting, WarpState.Off -> VideoCheckText("Сначала включите NetFix")
}

private fun speedLabel(kbps: Long): String =
    if (kbps >= 1000) String.format(Locale("ru"), "%.1f МБ/с", kbps / 1000.0) else "$kbps КБ/с"

@Composable
fun VideoCheckRow(state: WarpState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var check by remember(state) { mutableStateOf<VideoCheck>(VideoCheck.Idle) }
    val text = videoCheckText(state, check)
    NfRow(
        title = "Проверить видео",
        subtitle = text.subtitle,
        icon = Icons.Default.Speed,
        enabled = state == WarpState.Working && check != VideoCheck.Running,
        modifier = modifier,
        onClick = {
            check = VideoCheck.Running
            scope.launch { check = VideoCheck.Done(HelpMeasure.videoRateCurrent(context.applicationContext)) }
        },
        trailing = { NfValueTrailing(text.value) }
    )
}
