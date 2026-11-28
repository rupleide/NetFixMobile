package com.rupleide.netfix.ui.components

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.rupleide.netfix.R
import com.rupleide.netfix.core.dpibypass.StrategyShare
import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import com.rupleide.netfix.core.dpibypass.StrategyTester

fun shareStrategy(context: Context, name: String?, strategy: String) {
    val command = StrategyTester.buildRunnableCommand(strategy)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, StrategyShare.shareText(name, command))
    }
    try {
        context.startActivity(Intent.createChooser(send, "Поделиться способом").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("NetFix strategy", StrategyShare.shareText(name, command)))
        Toast.makeText(context, "Способ скопирован", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun SharedStrategySheet() {
    val context = LocalContext.current
    val shared = com.rupleide.netfix.data.sharedStrategyRequestGlobal
    val close = { com.rupleide.netfix.data.sharedStrategyRequestGlobal = null }
    val title = shared?.name?.let { "Добавить «$it»?" } ?: "Добавить способ?"

    NetFixActionSheet(
        visible = shared != null,
        onDismissRequest = close,
        icon = R.drawable.ic_youtube,
        title = title,
        subtitle = "Способ появится в списке на вкладке YouTube. Проверьте его там перед выбором.\n\n${shared?.command.orEmpty()}",
        options = listOf(
            NetFixSheetOption(label = "Добавить") {
                val current = shared ?: return@NetFixSheetOption
                val message = when (val result = StrategyTestManager.addCustomStrategy(context, current.command, current.name ?: "Способ от друга", null)) {
                    is StrategyTestManager.AddCustomStrategyResult.Added -> "Способ добавлен"
                    StrategyTestManager.AddCustomStrategyResult.Invalid -> "Это не похоже на способ"
                    is StrategyTestManager.AddCustomStrategyResult.AlreadyExists -> "Такой способ уже есть: ${result.existingName}"
                }
                Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                close()
            }
        ),
        closeLabel = "Отмена"
    )
}
