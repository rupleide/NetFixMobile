package com.rupleide.netfix.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.core.dpibypass.VideoServersCheck
import com.rupleide.netfix.core.dpibypass.VideoServersResult

@Composable
fun VideoServersSheet(visible: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var result by remember { mutableStateOf<VideoServersResult?>(null) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(visible, attempt) {
        if (visible) {
            result = null
            result = VideoServersCheck.run(context)
        }
    }
    val shown = result
    NfBottomSheet(
        visible = visible,
        onDismiss = onDismiss,
        icon = when {
            shown == null -> Icons.Default.Refresh
            shown.servers.isEmpty() -> Icons.Default.Warning
            else -> Icons.Default.PlayCircle
        },
        spinIcon = shown == null,
        iconTint = if (shown?.servers?.isEmpty() == true) Nf.Yellow else null,
        title = "Серверы видео",
        subtitle = when {
            shown == null -> "Проверяем, это займёт до минуты"
            shown.servers.isEmpty() -> "Проверить не получилось"
            else -> "Их YouTube выбрал для вашей сети. Всего у него тысячи серверов"
        },
        closeLabel = "Закрыть",
        scrollResetKey = attempt
    ) { entry ->
        if (shown == null) {
            NfProgress(0f, modifier = entry(0).fillMaxWidth(), indeterminate = true)
        } else {
            shown.message?.let {
                Text(it, color = Nf.Yellow, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = entry(0).fillMaxWidth())
            }
            shown.servers.forEachIndexed { index, line ->
                val shape = RoundedCornerShape(16.dp)
                Column(
                    modifier = entry(index)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(Nf.Surface)
                        .border(1.dp, Nf.LineSoft, shape)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NfStatusDot(when (line.works) { true -> Nf.Green; false -> Nf.Red; null -> Nf.Yellow }, 8.dp)
                        Text(line.role, color = Nf.Text, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(line.host, color = Nf.TextSub, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
                    line.viaNetFix?.let { Text((if (com.rupleide.netfix.core.dpibypass.WarpBackup.state == com.rupleide.netfix.core.dpibypass.WarpState.Working) "Через Cloudflare: " else "Через NetFix: ") + it, color = Nf.Text, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium) }
                    Text("Без NetFix: ${line.direct}", color = Nf.TextSub, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                }
            }
            NfButton("Проверить ещё раз", style = NfButtonStyle.Secondary, modifier = entry(2), onClick = { attempt += 1 })
        }
    }
}
