package com.rupleide.netfix.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.rupleide.netfix.core.dpibypass.ServiceManager
import com.rupleide.netfix.core.tgproxy.TgProxyController
import com.rupleide.netfix.core.tgproxy.TgProxyService
import com.rupleide.netfix.data.AppStatus
import com.rupleide.netfix.data.STOP_ACTION
import com.rupleide.netfix.data.appStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object BypassGuard {
    class Request(val message: String, val change: (() -> Unit)?)

    var request by mutableStateOf<Request?>(null)
        private set

    private const val STOP_TIMEOUT_MS = 8_000L
    private const val STOP_POLL_MS = 100L

    fun isActive(): Boolean =
        appStatus.first == AppStatus.Running || TgProxyController.isRunning

    fun messageFor(bypassRunning: Boolean, telegramRunning: Boolean): String = when {
        bypassRunning && telegramRunning -> "Сейчас работают обход и прокси Telegram"
        telegramRunning -> "Обход выключен, но работает прокси Telegram"
        else -> "Сейчас работает обход"
    }

    fun askToStop(change: (() -> Unit)? = null) {
        request = Request(messageFor(appStatus.first == AppStatus.Running, TgProxyController.isRunning), change)
    }

    fun dismiss() {
        request = null
    }

    fun guarded(action: () -> Unit) {
        if (isActive()) askToStop(action) else action()
    }

    suspend fun stopEverything(context: Context): Boolean {
        context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("service_enabled", false)
            .apply()
        ServiceManager.stop(context)
        if (TgProxyController.isRunning) {
            try {
                context.startService(Intent(context, TgProxyService::class.java).setAction(STOP_ACTION))
            } catch (_: IllegalStateException) {
            }
            TgProxyController.stop()
        }
        var waited = 0L
        while (isActive() && waited < STOP_TIMEOUT_MS) {
            delay(STOP_POLL_MS)
            waited += STOP_POLL_MS
        }
        return !isActive()
    }
}

@Composable
fun BypassGuardSheet() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val request = BypassGuard.request
    var shown by remember { mutableStateOf(request) }
    if (request != null && shown !== request) shown = request
    var stopping by remember { mutableStateOf(false) }

    NfBottomSheet(
        visible = request != null,
        onDismiss = { if (!stopping) BypassGuard.dismiss() },
        icon = Icons.Default.PowerSettingsNew,
        title = "Сначала выключите NetFix",
        subtitle = shown?.message?.let { "${it.trimEnd('.')}. Потом включите снова на главном экране" }.orEmpty(),
        closeLabel = "Отмена"
    ) { entry ->
        NfButton(
            text = when {
                stopping -> "Выключаю…"
                shown?.change != null -> "Выключить и применить"
                else -> "Выключить"
            },
            style = NfButtonStyle.Secondary,
            enabled = !stopping,
            modifier = entry(0),
            onClick = {
                val current = BypassGuard.request
                if (current != null && !stopping) {
                    stopping = true
                    scope.launch {
                        try {
                            val stopped = BypassGuard.stopEverything(context)
                            if (stopped) current.change?.invoke()
                            val result = when {
                                !stopped -> "Не получилось выключить. Выключите NetFix на главном экране"
                                current.change != null -> "Готово. Включить NetFix снова можно на главном экране"
                                else -> "NetFix выключен, теперь настройку можно изменить"
                            }
                            Toast.makeText(context, result, Toast.LENGTH_LONG).show()
                        } finally {
                            stopping = false
                            BypassGuard.dismiss()
                        }
                    }
                }
            }
        )
    }
}
