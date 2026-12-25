package com.rupleide.netfix.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class NfHeroTone(val glow: Color, val badge: Color, val icon: Color, val border: Color) {
    Calm(Color(0x12FFFFFF), Color(0x12FFFFFF), Color(0xFFD4D4D8), Color(0x1AFFFFFF)),
    Busy(Color(0x1AFFFFFF), Color(0x1FFFFFFF), Color(0xFFF4F4F5), Color(0x40F4F4F5)),
    Good(Color(0x2622C55E), Color(0x2922C55E), Color(0xFF4ADE80), Color(0x4D22C55E)),
    Warn(Color(0x22EAB308), Color(0x29EAB308), Color(0xFFFACC15), Color(0x4DEAB308)),
    Bad(Color(0x26EF4444), Color(0x29EF4444), Color(0xFFF87171), Color(0x4DEF4444))
}

fun Modifier.nfCardGlow(color: Color = NfHeroTone.Calm.glow, base: Color = Color(0xFF1E1E1F), reach: Dp = 180.dp): Modifier =
    this.drawWithCache {
        val brush = Brush.radialGradient(
            0f to color,
            0.45f to color.copy(alpha = color.alpha * 0.4f),
            1f to Color.Transparent,
            center = Offset(size.width, 0f),
            radius = reach.toPx()
        )
        onDrawBehind {
            drawRect(base)
            drawRect(brush)
        }
    }

@Composable
fun NfHeroCard(
    icon: Painter,
    tone: NfHeroTone,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    newId: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glow by animateColorAsState(tone.glow, tween(400), label = "heroGlow")
    val badge by animateColorAsState(tone.badge, tween(400), label = "heroBadge")
    val iconColor by animateColorAsState(tone.icon, tween(400), label = "heroIcon")
    val border by animateColorAsState(tone.border, tween(400), label = "heroBorder")
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .nfCardGlow(glow, reach = 280.dp)
            .border(1.dp, border, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 62.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.size(52.dp).clip(CircleShape).background(badge),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = Nf.Text,
                    fontSize = 17.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = Color(0xFFB4B4BB),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (newId != null) NewBadge(newId, modifier = Modifier.align(Alignment.Top))
        }
        content()
    }
}

@Composable
fun RowScope.NfHeroFact(label: String, value: String, weight: Float = 1f) {
    Column(
        modifier = Modifier
            .weight(weight)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x38000000))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(label, color = Nf.TextSub, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 1)
        Text(
            text = value,
            color = Nf.Text,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RowScope.NfHeroOption(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val haptics = rememberNetFixHaptics()
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val fill by animateColorAsState(if (selected) Nf.Selected else Color(0xFF161617), tween(220), label = "heroOption")
    val line by animateColorAsState(
        if (focused) Color.White else if (selected) Nf.SelectedLine else Nf.Line,
        tween(220),
        label = "heroOptionLine"
    )
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .heightIn(min = 60.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, line, shape)
            .selectable(selected = selected, interactionSource = source, indication = null, role = Role.RadioButton) {
                if (!selected) haptics(NetFixHaptic.Tap)
                onClick()
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = Nf.Text,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 10.dp)
            )
            Text(
                text = subtitle,
                color = Nf.TextSub,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                letterSpacing = 0.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Nf.Bright,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(16.dp)
            )
        }
    }
}
