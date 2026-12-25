package com.rupleide.netfix.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.core.beta.BetaExpiry
import com.rupleide.netfix.core.dpibypass.StrategyTestManager
import com.rupleide.netfix.core.update.UpdateFileProblem
import com.rupleide.netfix.core.update.UpdateManager
import java.io.File

private const val BACKUP_NAME = "netfix_backup.json"

fun openReleasePage(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BetaExpiry.RELEASES_PAGE)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        Toast.makeText(context, "Не нашлось браузера", Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun UpdateProblemSheet() {
    val context = LocalContext.current
    val current = UpdateManager.updateProblem
    var lastShown by remember { mutableStateOf<UpdateFileProblem?>(null) }
    if (current != null) lastShown = current
    val problem = current ?: lastShown
    val needsReinstall = problem == UpdateFileProblem.OtherSignature
    var saved by remember(current) { mutableStateOf(false) }

    val saveToAppFolder: () -> Unit = {
        try {
            val file = File(context.getExternalFilesDir(null), BACKUP_NAME)
            file.writeText(StrategyTestManager.exportAllResultsJson(context))
            Toast.makeText(context, "Сохранено: ${file.absolutePath}. Скопируйте файл в другую папку: вместе с NetFix он удалится", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Не получилось сохранить: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val output = context.contentResolver.openOutputStream(uri) ?: throw IllegalStateException("нет доступа к файлу")
                output.use { it.write(StrategyTestManager.exportAllResultsJson(context).toByteArray(Charsets.UTF_8)) }
                saved = true
            } catch (e: Exception) {
                Toast.makeText(context, "Не получилось сохранить: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    NfBottomSheet(
        visible = current != null,
        onDismiss = { UpdateManager.updateProblem = null },
        icon = Icons.Default.Warning,
        iconTint = Nf.Yellow,
        title = if (needsReinstall) "Поверх не установится" else "Обновление не готово",
        subtitle = when {
            needsReinstall && BetaExpiry.isBetaBuild -> "У вас тестовая версия NetFix, у обычной другая подпись. Android не ставит такие версии поверх."
            needsReinstall -> "У вашей версии и у скачанной разные подписи. Android не ставит такие версии поверх."
            else -> problem?.message.orEmpty()
        },
        closeLabel = "Закрыть",
        maxHeightFraction = 0.75f
    ) { entry ->
        if (needsReinstall) {
            Text(
                text = "1. Сохраните свои способы и настройки в файл.\n2. Удалите NetFix с устройства.\n3. Установите новую версию из загрузок. Если файла там нет, скачайте его со страницы выпуска.\n4. В новой версии откройте «Настройки», «Импорт данных» и выберите сохранённый файл.",
                color = Nf.Text,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                modifier = entry(0).fillMaxWidth()
            )
            NfButton(
                text = if (saved) "Данные сохранены" else "Сохранить данные",
                style = NfButtonStyle.Secondary,
                modifier = entry(1),
                onClick = {
                    try {
                        exportLauncher.launch(BACKUP_NAME)
                    } catch (_: Exception) {
                        saveToAppFolder()
                    }
                }
            )
        }
        NfButton(
            text = "Страница выпуска",
            style = NfButtonStyle.Secondary,
            modifier = entry(2),
            onClick = { openReleasePage(context) }
        )
    }
}
