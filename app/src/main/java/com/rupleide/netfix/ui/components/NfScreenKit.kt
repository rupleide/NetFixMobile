package com.rupleide.netfix.ui.components

import androidx.compose.ui.focus.focusProperties
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateFloat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.ui.main.rememberAnimationsEnabled
import kotlinx.coroutines.launch

private val EnterEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1.0f)
private const val ROW_HIGHLIGHT_START_DELAY_MS = 900L
private const val ROW_INTO_VIEW_DELAY_MS = 750L
private const val ROW_HIGHLIGHT_BLINKS = 3
private const val ROW_HIGHLIGHT_HALF_BLINK_MS = 300

@Composable
fun Modifier.nfEnter(index: Int): Modifier {
    val animationsEnabled = rememberAnimationsEnabled()
    val progress = remember { Animatable(if (animationsEnabled) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 300,
                    delayMillis = if (index > 5) 0 else 60 + index * 40,
                    easing = EnterEasing
                )
            )
        }
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 24f * density
    }
}

@Composable
fun BoxScope.NfCornerAura(color: Color) {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .offset(x = 160.dp, y = (-160).dp)
            .size(360.dp)
            .nfAura(color)
    )
}

@Composable
fun NfScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = Nf.Text,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 29.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(start = 4.dp, end = 4.dp)
    )
}

val LocalNfHideSectionTitle = androidx.compose.runtime.compositionLocalOf { false }

val LocalNfScrollToHighlight = androidx.compose.runtime.compositionLocalOf { false }

@Composable
fun NfSection(
    title: String?,
    modifier: Modifier = Modifier,
    titleColor: Color = Nf.TextSub,
    borderColor: Color = Nf.Line,
    note: String? = null,
    cardPadding: Dp = 6.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null && !LocalNfHideSectionTitle.current) {
            Text(
                text = title,
                color = titleColor,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .height(20.dp)
                    .padding(start = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Nf.Glass)
                .border(1.dp, borderColor, RoundedCornerShape(24.dp))
                .padding(cardPadding),
            content = content
        )
        if (note != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note,
                color = Nf.TextSub,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

@Composable
fun NfDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 58.dp, end = 10.dp)
            .height(1.dp)
            .background(Nf.LineSoft)
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun NfRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    iconTint: Color = Nf.Text,
    iconBackground: Color = Color(0x0FFFFFFF),
    titleColor: Color = Nf.Text,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    iconModifier: Modifier = Modifier,
    newId: String? = null
) {
    val haptics = rememberNetFixHaptics()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(14.dp)
    val background by animateColorAsState(
        targetValue = if (onClick != null && enabled && (pressed || focused)) Color(0x14FFFFFF) else Color.Transparent,
        animationSpec = tween(150),
        label = "nfRowBg"
    )
    val highlightGlow = remember { Animatable(0f) }
    val intoView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val scrollToHighlight = LocalNfScrollToHighlight.current
    if (newId != null) {
        val highlightScope = androidx.compose.runtime.rememberCoroutineScope()
        val highlightRequest = com.rupleide.netfix.data.settingHighlightGlobal
        LaunchedEffect(highlightRequest) {
            if (highlightRequest == newId) {
                val fresh = com.rupleide.netfix.data.isSettingHighlightFresh()
                com.rupleide.netfix.data.settingHighlightGlobal = null
                if (fresh && scrollToHighlight) highlightScope.launch {
                    kotlinx.coroutines.delay(ROW_INTO_VIEW_DELAY_MS)
                    intoView.bringIntoView()
                }
                if (fresh) highlightScope.launch {
                    kotlinx.coroutines.delay(ROW_HIGHLIGHT_START_DELAY_MS)
                    repeat(ROW_HIGHLIGHT_BLINKS) {
                        highlightGlow.animateTo(1f, tween(ROW_HIGHLIGHT_HALF_BLINK_MS))
                        highlightGlow.animateTo(0f, tween(ROW_HIGHLIGHT_HALF_BLINK_MS))
                    }
                }
            }
        }
    }
    Row(
        modifier = modifier
            .then(if (scrollToHighlight) Modifier.bringIntoViewRequester(intoView) else Modifier)
            .fillMaxWidth()
            .heightIn(min = if (LocalIsTv.current) 56.dp else 64.dp)
            .then(if (onClick != null && enabled) Modifier.nfTvFocus(corner = 14.dp, inside = true) else Modifier)
            .clip(shape)
            .background(background)
            .background(Color.White.copy(alpha = 0.08f * highlightGlow.value))
            .border(1.5.dp, Color.White.copy(alpha = 0.85f * highlightGlow.value), shape)
            .then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled
                ) {
                    haptics(NetFixHaptic.Tap)
                    onClick()
                } else Modifier
            )
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leading != null) leading()
        if (icon != null || iconPainter != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBackground),
                contentAlignment = Alignment.Center
            ) {
                if (icon != null) {
                    Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = iconModifier.size(20.dp))
                } else if (iconPainter != null) {
                    Icon(painter = iconPainter, contentDescription = null, tint = iconTint, modifier = iconModifier.size(20.dp))
                }
            }
        }
        val texts: @Composable (Modifier) -> Unit = { textModifier ->
            Column(
                modifier = textModifier,
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
            ) {
                val showNew = isNewFeature(newId)
                Text(
                    text = titleWithNewBadge(title, showNew),
                    inlineContent = if (showNew && newId != null) newBadgeInlineContent(newId) else emptyMap(),
                    color = titleColor,
                    fontSize = 15.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        color = Nf.TextSub,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (trailing == null) {
            texts(Modifier.weight(1f))
        } else {
            WholeWordRow(
                minTextWidth = longestWordWidth(title),
                modifier = Modifier.weight(1f),
                texts = { texts(Modifier.fillMaxWidth()) },
                trailing = trailing
            )
        }
    }
}

@Composable
private fun longestWordWidth(title: String): Int {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val style = LocalTextStyle.current.merge(TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold))
    return remember(title, style, measurer) {
        title.split(' ').maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } + 1
    }
}

@Composable
private fun WholeWordRow(
    minTextWidth: Int,
    modifier: Modifier,
    texts: @Composable () -> Unit,
    trailing: @Composable () -> Unit
) {
    Layout(
        content = {
            Box { texts() }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) { trailing() }
        },
        modifier = modifier
    ) { measurables, constraints ->
        val gap = 12.dp.roundToPx()
        val width = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            measurables[0].maxIntrinsicWidth(Constraints.Infinity) + gap + measurables[1].maxIntrinsicWidth(Constraints.Infinity)
        }
        val sideBySide = minTextWidth + gap + measurables[1].minIntrinsicWidth(Constraints.Infinity) <= width
        val side = measurables[1].measure(Constraints(maxWidth = if (sideBySide) width - gap - minTextWidth else width))
        val textWidth = if (sideBySide && side.width > 0) width - gap - side.width else width
        val text = measurables[0].measure(Constraints.fixedWidth(textWidth))
        if (sideBySide) {
            val height = maxOf(text.height, side.height, constraints.minHeight)
            layout(width, height) {
                text.placeRelative(0, (height - text.height) / 2)
                side.placeRelative(width - side.width, (height - side.height) / 2)
            }
        } else {
            val spacing = if (side.height > 0) 6.dp.roundToPx() else 0
            layout(width, maxOf(text.height + spacing + side.height, constraints.minHeight)) {
                text.placeRelative(0, 0)
                side.placeRelative(width - side.width, text.height + spacing)
            }
        }
    }
}

@Composable
fun NfSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    enabled: Boolean = true,
    switchModifier: Modifier = Modifier,
    newId: String? = null
) {
    NfRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        iconPainter = iconPainter,
        enabled = enabled,
        newId = newId,
        modifier = modifier,
        onClick = { onCheckedChange(!checked) },
        trailing = {
            NfSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (LocalIsTv.current) switchModifier.focusProperties { canFocus = false } else switchModifier
            )
        }
    )
}

@Composable
fun NfValueTrailing(value: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        if (value != null) {
            Text(
                text = value,
                color = Nf.TextSub,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).widthIn(max = 130.dp)
            )
        }
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Nf.TextSub,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun NfMiniButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: NfButtonStyle = NfButtonStyle.Secondary,
    enabled: Boolean = true,
    width: Dp = 96.dp
) {
    NfButton(
        text = text,
        onClick = onClick,
        style = style,
        enabled = enabled,
        small = true,
        modifier = modifier.width(width)
    )
}

@Composable
fun NfSoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: NfButtonStyle = NfButtonStyle.Soft,
    enabled: Boolean = true
) {
    NfButton(text = text, onClick = onClick, modifier = modifier, style = style, enabled = enabled)
}

@Composable
fun NfStatusDot(color: Color, size: Dp = 10.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun NfStatusCard(
    dotColor: Color,
    title: String,
    rightText: String?,
    rightColor: Color,
    line: String,
    modifier: Modifier = Modifier,
    borderColor: Color = Nf.Line,
    slot: @Composable () -> Unit,
    buttons: @Composable () -> Unit
) {
    val animatedBorder by animateColorAsState(targetValue = borderColor, animationSpec = tween(300), label = "nfStatusBorder")
    val animatedDot by animateColorAsState(targetValue = dotColor, animationSpec = tween(300), label = "nfStatusDot")
    val shape = RoundedCornerShape(24.dp)
    val tv = LocalIsTv.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (tv) Modifier.heightIn(min = 176.dp) else Modifier.height(176.dp))
            .clip(shape)
            .background(Nf.Glass)
            .border(1.dp, animatedBorder, shape)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NfStatusDot(animatedDot)
            Text(
                text = title,
                color = Nf.Text,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (rightText != null) {
                Text(
                    text = rightText,
                    color = rightColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.CenterStart) {
            Text(
                text = line,
                color = Nf.Text,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(modifier = Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.CenterStart) {
            slot()
        }
        Spacer(modifier = Modifier.height(12.dp))
        Box(modifier = Modifier.fillMaxWidth().then(if (tv) Modifier.heightIn(min = 52.dp) else Modifier.height(52.dp))) {
            buttons()
        }
    }
}

@Composable
fun NfSlotText(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun NfFieldBlock(
    label: String,
    modifier: Modifier = Modifier,
    help: String? = null,
    isError: Boolean = false,
    field: @Composable () -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = if (isError) Nf.RedText else Nf.TextSub,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        field()
        if (help != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = help,
                color = if (isError) Nf.RedText else Nf.TextSub,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
fun Modifier.nfHeartbeat(): Modifier {
    val animationsEnabled = rememberAnimationsEnabled()
    if (!animationsEnabled) return this
    val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "nfHeartbeat")
    val scale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.keyframes {
                durationMillis = 1800
                1f at 0
                1.12f at 150
                1f at 300
                1.08f at 440
                1f at 600
                1f at 1800
            }
        ),
        label = "nfHeartbeatScale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun rememberStagedLevel(levels: Int): Int {
    var level by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        for (step in 1..levels) {
            androidx.compose.runtime.withFrameNanos { }
            androidx.compose.runtime.withFrameNanos { }
            level = step
        }
    }
    return level
}

@Composable
fun NfFoldRow(
    title: String,
    subtitle: String,
    open: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Tune
) {
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 90f else 0f, tween(220), label = "foldChevron")
    NfRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        modifier = modifier,
        onClick = onToggle,
        trailing = {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = if (open) "Свернуть" else "Развернуть",
                tint = Nf.TextSub,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = turn }
            )
        }
    )
}

@Composable
fun NfFold(open: Boolean, content: @Composable () -> Unit) {
    val animated = rememberAnimationsEnabled()
    androidx.compose.animation.AnimatedVisibility(
        visible = open,
        enter = if (animated) androidx.compose.animation.expandVertically(tween(260)) + androidx.compose.animation.fadeIn(tween(220)) else androidx.compose.animation.EnterTransition.None,
        exit = if (animated) androidx.compose.animation.shrinkVertically(tween(220)) + androidx.compose.animation.fadeOut(tween(150)) else androidx.compose.animation.ExitTransition.None
    ) { content() }
}
