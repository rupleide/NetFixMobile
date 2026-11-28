package com.rupleide.netfix.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.data.AppBanner

@Composable
fun AppBannerHost(modifier: Modifier = Modifier) {
    val banner = com.rupleide.netfix.data.appBannerGlobal
    var lastShown by remember { mutableStateOf<AppBanner?>(null) }
    if (banner != null) lastShown = banner
    LaunchedEffect(banner) {
        if (banner != null) {
            kotlinx.coroutines.delay(banner.durationMs)
            if (com.rupleide.netfix.data.appBannerGlobal == banner) com.rupleide.netfix.data.appBannerGlobal = null
        }
    }
    val shown = lastShown
    AnimatedVisibility(
        visible = banner != null,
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
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Nf.Sheet)
                    .border(1.dp, Nf.Green.copy(alpha = 0.55f), shape)
                    .clickable { com.rupleide.netfix.data.appBannerGlobal = null }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Nf.Green.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = Nf.Green, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(shown.title, color = Nf.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(shown.text, color = Nf.TextSub, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp)
                }
            }
        }
    }
}
