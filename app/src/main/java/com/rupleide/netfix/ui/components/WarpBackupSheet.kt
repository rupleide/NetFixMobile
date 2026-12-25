package com.rupleide.netfix.ui.components

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rupleide.netfix.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.core.dpibypass.BreakThrough
import com.rupleide.netfix.core.dpibypass.ServiceManager
import com.rupleide.netfix.core.dpibypass.WarpBackup
import com.rupleide.netfix.core.dpibypass.WarpStage
import com.rupleide.netfix.core.dpibypass.WarpState
import com.rupleide.netfix.core.dpibypass.getPreferences
import com.rupleide.netfix.core.help.HelpActions
import com.rupleide.netfix.core.help.HelpApplyResult
import com.rupleide.netfix.ui.NfCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WarpBackupSheet(inSetup: Boolean = false) {
    val context = LocalContext.current
    val tv = LocalIsTv.current
    val phoneOnItsSide = !tv && LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val open = WarpBackup.sheetVisible
    var details by remember { mutableStateOf(false) }
    var qrPage by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(open) { if (open) details = false }

    val stage = WarpBackup.stage
    val busy = WarpBackup.busy
    val asking = stage == WarpStage.Ask
    val beforeBreak = asking && WarpBackup.askingBeforeBreak
    val explaining = asking && details
    val failed = stage == WarpStage.Failed
    val openPage: (String, String) -> Unit = { url, label ->
        if (tv) qrPage = url to label else openInBrowser(context, url)
    }
    val accept: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (asking) SheetText("Нажимая кнопку, вы принимаете условия Cloudflare", small = true)
            NfButton(
                text = if (failed && WarpBackup.quick) "Подобрать способ" else if (failed) "Попробовать ещё раз" else if (beforeBreak) "Принять и начать" else "Принять и включить",
                style = NfButtonStyle.Secondary,
                onClick = {
                    if (failed && WarpBackup.quick) {
                        WarpBackup.goOtherWay()
                    } else if (beforeBreak) {
                        WarpBackup.agreeToTry(context)
                        BreakThrough.start(context)
                    } else {
                        WarpBackup.turnOn(context)
                    }
                }
            )
        }
    }
    val scope = rememberCoroutineScope()
    var startNote by remember { mutableStateOf<String?>(null) }
    var starting by remember { mutableStateOf(false) }
    var startedNow by remember { mutableStateOf(false) }
    val startNetFix: () -> Unit = {
        starting = true
        context.getPreferences().edit().putBoolean("wants_youtube_bypass", true).apply()
        scope.launch {
            val result = withContext(Dispatchers.IO) { HelpActions.startNetFix(context) }
            starting = false
            startedNow = result == HelpApplyResult.Done
            startNote = when (result) {
                HelpApplyResult.Done -> "Откройте YouTube. Если он уже был открыт, закройте его полностью и запустите снова."
                is HelpApplyResult.Failed -> result.reason
                else -> null
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) startNetFix()
    }
    val startOrAsk: () -> Unit = {
        val intent = runCatching { ServiceManager.prepare(context) }.getOrNull()
        if (intent != null) permission.launchVpnConsentSafely(intent) else startNetFix()
    }
    val done = stage == WarpStage.Done
    val canStart = open && done && !inSetup && !WarpBackup.worksNow && !startedNow
    LaunchedEffect(open) {
        if (open) {
            startNote = null
            startedNow = false
        }
    }
    LaunchedEffect(canStart) { if (canStart && WarpBackup.takeAutoStart()) startOrAsk() }
    val leave = { if (explaining) details = false else WarpBackup.closeSheet() }

    NfBottomSheet(
        visible = open && qrPage == null,
        onDismiss = { if (!busy) leave() },
        onConfirm = {
            val startWithout = beforeBreak && !explaining
            leave()
            if (startWithout) BreakThrough.start(context)
        },
        icon = when {
            busy -> Icons.Default.Refresh
            stage == WarpStage.Done -> Icons.Default.Check
            failed -> Icons.Default.Warning
            else -> Icons.Default.AltRoute
        },
        iconTint = when (stage) {
            WarpStage.Done -> Nf.Green
            WarpStage.Failed -> Nf.Yellow
            else -> null
        },
        spinIcon = busy,
        title = when {
            explaining -> "Что передаётся"
            beforeBreak -> "Попробовать и Cloudflare?"
            asking -> "Включить YouTube через Cloudflare?"
            stage == WarpStage.Registering -> "Готовлю подключение"
            stage == WarpStage.Connecting -> "Подключаю Cloudflare"
            stage == WarpStage.Checking -> "Проверяю видео"
            failed -> "Не получилось подключиться"
            else -> "Cloudflare подключён"
        },
        subtitle = when {
            explaining -> "NetFix не связан с Cloudflare"
            beforeBreak -> "Если остальные способы не помогут"
            asking && WarpBackup.quick -> "Без подбора, обычно до минуты"
            asking -> "Если видео на YouTube не идёт"
            stage == WarpStage.Registering -> "Обычно до минуты"
            stage == WarpStage.Connecting -> "Это может занять до минуты"
            stage == WarpStage.Checking -> "Осталось немного"
            failed -> "Остался обычный способ"
            else -> "YouTube пойдёт через него"
        },
        closeLabel = when {
            explaining -> "Назад"
            beforeBreak -> "Начать без него"
            asking -> "Не сейчас"
            busy -> "Отменить"
            failed -> "Закрыть"
            else -> "Готово"
        },
        maxHeightFraction = 0.9f,
        keepTopVisible = true,
        scrollResetKey = listOf(explaining, if (busy) "busy" else stage, starting),
        footer = if (!phoneOnItsSide && (failed || (asking && !explaining))) {
            { entry ->
                Spacer(Modifier.height(14.dp))
                accept(entry(2))
            }
        } else null
    ) { entry ->
        when {
            explaining -> Column(modifier = entry(0)) {
                InfoRow(Icons.Default.PersonOff, "Что нужно для подключения", "Код для шифрования, его создаёт само приложение, и отметка, что вы приняли условия. Имя, почта, номер и модель телефона не передаются", tv)
                NfDivider()
                InfoRow(Icons.Default.Visibility, "Что видит Cloudflare", "IP-адрес вашей сети, адреса серверов YouTube, время и сколько данных прошло", tv)
                NfDivider()
                InfoRow(Icons.Default.Lock, "Чего он не видит", "Какие ролики вы смотрите и ваш аккаунт YouTube. Это зашифровано", tv)
                NfDivider()
                InfoRow(Icons.Default.Storage, "Где хранится код", "На этом устройстве. Сброс NetFix удалит его, а запись о подключении у Cloudflare останется", tv)
                NfDivider()
                InfoRow(Icons.Default.PowerSettingsNew, "Как отключить", "На вкладке «Ютуб» выберите «Обычный способ»", tv)
            }
            asking -> {
                Column(modifier = entry(0)) {
                    InfoRow(Icons.Default.PlayCircle, "Видео пойдёт через Cloudflare", "Это его бесплатный сервис WARP", tv)
                    NfDivider()
                    InfoRow(Icons.Default.Language, "Остальное без изменений", "Другие сайты и приложения работают как раньше", tv)
                    NfDivider()
                    NfRow(
                        title = "Без имени и почты",
                        subtitle = "Посмотрите, что передаётся",
                        icon = Icons.Default.PersonOff,
                        onClick = { details = true },
                        trailing = { NfValueTrailing() }
                    )
                }
                Row(modifier = entry(1).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NfButton(
                        text = "Условия",
                        style = NfButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                        onClick = { openPage(WarpBackup.TERMS_URL, "Условия Cloudflare") }
                    )
                    NfButton(
                        text = "Политика",
                        style = NfButtonStyle.Secondary,
                        modifier = Modifier.weight(1f),
                        onClick = { openPage(WarpBackup.PRIVACY_URL, "Политика конфиденциальности Cloudflare") }
                    )
                }
            }
            busy -> NfProgress(fraction = 0f, modifier = entry(0), indeterminate = true)
            else -> SheetText(
                text = when {
                    failed && WarpBackup.quick -> WarpBackup.failure + " NetFix подберёт другой способ, это несколько минут."
                    failed -> WarpBackup.failure + " Попробуйте ещё раз или смените сеть."
                    WarpBackup.worksNow -> "Закройте YouTube полностью и откройте снова."
                    inSetup -> "Заработает, когда вы закончите настройку и включите NetFix."
                    startNote != null -> startNote.orEmpty()
                    starting -> "Включаю NetFix…"
                    else -> "Теперь включите NetFix на главном экране."
                },
                modifier = entry(0)
            )
        }
        if (phoneOnItsSide && (failed || (asking && !explaining))) accept(entry(2))
    }

    qrPage?.let { (url, label) -> QrLinkDialog(url = url, label = label, onDismiss = { qrPage = null }) }
}

@Composable
fun LeaveCloudflareSheet() {
    val context = LocalContext.current
    NfBottomSheet(
        visible = WarpBackup.leaveAsked,
        onDismiss = { WarpBackup.answerLeave(context, leave = false) },
        icon = Icons.Default.AltRoute,
        title = "Перейти на обычный способ?",
        subtitle = "YouTube пойдёт без Cloudflare",
        closeLabel = "Отмена",
        footer = { entry ->
            Spacer(Modifier.height(14.dp))
            NfButton(
                text = "Перейти",
                style = NfButtonStyle.Secondary,
                modifier = entry(1),
                onClick = { WarpBackup.answerLeave(context, leave = true) }
            )
        }
    ) { entry ->
        SheetText("Если видео перестанет идти, снова выберите Cloudflare.", modifier = entry(0))
    }
}

object ScanInstead {
    var asking by mutableStateOf(false)
        private set
    var agreed by mutableStateOf(false)
        private set

    fun ask() {
        agreed = false
        asking = true
    }

    fun answer(agree: Boolean) {
        asking = false
        agreed = agree
    }

    fun takeAgreement(): Boolean = agreed.also { agreed = false }
}

@Composable
fun ScanInsteadSheet() {
    NfBottomSheet(
        visible = ScanInstead.asking,
        onDismiss = { ScanInstead.answer(agree = false) },
        icon = Icons.Default.Warning,
        iconTint = Nf.Yellow,
        title = "Точно включить старый способ?",
        subtitle = "Через Cloudflare быстрее",
        closeLabel = "Оставить Cloudflare",
        footer = { entry ->
            Spacer(Modifier.height(14.dp))
            NfButton(
                text = "Да, подобрать",
                style = NfButtonStyle.Secondary,
                modifier = entry(1),
                onClick = { ScanInstead.answer(agree = true) }
            )
        }
    ) { entry ->
        SheetText("Подбор займёт несколько минут, и видео может не пойти. Он нужен, если Cloudflare у вас не работает.", modifier = entry(0))
    }
}

@Composable
private fun InfoRow(icon: ImageVector, title: String, text: String, tv: Boolean) {
    NfRow(
        title = title,
        subtitle = text,
        icon = icon,
        modifier = if (tv) Modifier.nfTvFocus(inside = true).focusable() else Modifier
    )
}

@Composable
private fun SheetText(text: String, modifier: Modifier = Modifier, small: Boolean = false) {
    Text(
        text = text,
        color = Nf.TextSub,
        fontSize = if (small) 12.sp else 14.sp,
        lineHeight = if (small) 16.sp else 20.sp,
        fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth()
    )
}

private fun openInBrowser(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(context, "Не нашлось браузера", Toast.LENGTH_SHORT).show()
    }
}

private val WarpState.about: String
    get() = when (this) {
        WarpState.Off -> "Если видео не идёт, выберите Cloudflare"
        WarpState.Waiting -> "Пойдёт через Cloudflare, когда включите NetFix"
        WarpState.Connecting -> "Подключается к Cloudflare"
        WarpState.Working -> "Идёт через Cloudflare"
        WarpState.Silent -> "Cloudflare не отвечает, включён обычный способ"
    }

@Composable
fun YoutubeHeroCard(usual: UsualWay, modifier: Modifier = Modifier, facts: RouteFacts = RouteFacts()) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { WarpBackup.refresh(context) }
    val state = WarpBackup.state
    val on = state != WarpState.Off
    val status = routeStatus(state, usual, facts)
    NfHeroCard(
        icon = painterResource(R.drawable.ic_youtube),
        tone = status.tone,
        title = status.title,
        subtitle = status.subtitle,
        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.ROUTE_108,
        modifier = modifier
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NfHeroOption("Cloudflare", "Если видео не идёт", selected = on) { WarpBackup.choose(context, true) }
            NfHeroOption("Обычный способ", "Подбор под сеть", selected = !on) { WarpBackup.choose(context, false) }
        }
        status.action?.let { action ->
            NfSoftButton(
                text = action.label,
                onClick = {
                    when (action) {
                        RouteAction.Reconnect -> WarpBackup.tryAgain(context)
                        RouteAction.Helper -> com.rupleide.netfix.data.helpOpenRequestGlobal = ""
                    }
                }
            )
        }
    }
}

@Composable
fun YoutubeRouteCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { WarpBackup.refresh(context) }
    val state = WarpBackup.state
    val on = state != WarpState.Off
    NfCard(modifier = modifier, borderColor = if (state == WarpState.Working) Nf.Green.copy(alpha = 0.45f) else Nf.Line) {
        val isNew = isNewFeature(com.rupleide.netfix.core.whatsnew.WhatsNewIds.ROUTE_108)
        Text(
            text = titleWithNewBadge("Как открывать YouTube", isNew),
            inlineContent = if (isNew) newBadgeInlineContent(com.rupleide.netfix.core.whatsnew.WhatsNewIds.ROUTE_108) else emptyMap(),
            color = Nf.Text,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 22.sp
        )
        NfSegmented(
            options = listOf("Cloudflare", "Обычный способ"),
            selectedIndex = if (on) 0 else 1,
            onSelect = { WarpBackup.choose(context, it == 0) }
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state) {
                WarpState.Working -> NfStatusDot(Nf.Green, 8.dp)
                WarpState.Silent -> NfStatusDot(Nf.Yellow, 8.dp)
                else -> Unit
            }
            Text(state.about, color = Nf.TextSub, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
fun CloudflareSwitchRow() {
    val context = LocalContext.current
    val prefs = remember { context.getPreferences() }
    var version by remember { mutableStateOf(0) }
    androidx.compose.runtime.DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    LaunchedEffect(version) { WarpBackup.refresh(context) }
    val blocked = remember(version) { WarpBackup.blockedBy(prefs) }
    val withTelegram = remember(version) { prefs.getBoolean("telegram_proxy_enabled_by_user", true) }
    NfSwitchRow(
        title = if (withTelegram) "YouTube и Telegram с Cloudflare" else "YouTube через Cloudflare",
        subtitle = blocked ?: if (withTelegram && WarpBackup.state != WarpState.Silent) "Видео и Telegram могут работать намного лучше" else when (WarpBackup.state) {
            WarpState.Off -> "Включите, если видео не идёт"
            WarpState.Waiting -> "Заработает, когда включите NetFix"
            WarpState.Connecting -> "Подключается"
            WarpState.Working -> "Видео идёт через Cloudflare"
            WarpState.Silent -> "Не отвечает, включён обычный способ"
        },
        icon = androidx.compose.material.icons.Icons.Default.Cloud,
        checked = WarpBackup.enabled,
        enabled = blocked == null,
        newId = com.rupleide.netfix.core.whatsnew.WhatsNewIds.ROUTE_108,
        onCheckedChange = { if (blocked == null) WarpBackup.choose(context, it) }
    )
}
