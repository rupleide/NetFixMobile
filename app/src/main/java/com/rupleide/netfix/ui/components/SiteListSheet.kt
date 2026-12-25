package com.rupleide.netfix.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rupleide.netfix.core.dpibypass.SiteList
import com.rupleide.netfix.core.dpibypass.SiteMode
import com.rupleide.netfix.core.dpibypass.getPreferences

fun siteModeSummary(mode: SiteMode): String = when (mode) {
    SiteMode.Skip -> "Обход для всех, кроме ваших сайтов"
    SiteMode.Only -> "Обход только для ваших сайтов"
    SiteMode.Add -> "Обычный обход и ваши сайты"
}

private fun siteModeNote(mode: SiteMode): String = when (mode) {
    SiteMode.Skip -> "Обход работает как обычно, но сайты из списка не трогает. Поможет, если сайт ломается с обходом."
    SiteMode.Only -> "Обход только для сайтов из списка, остальное идёт без него. Для YouTube добавьте youtube.com."
    SiteMode.Add -> "Обычный обход остаётся, и к нему добавляются сайты из списка. Если другие сайты не грузятся, выберите «Только их»."
}

@Composable
fun SiteListSheet(visible: Boolean, onDismiss: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getPreferences() }
    val before = remember(visible) { SiteList.sites(prefs) to SiteList.mode(prefs) }
    var sites by remember(visible) { mutableStateOf(before.first) }
    var mode by remember(visible) { mutableStateOf(before.second) }
    var draft by remember(visible) { mutableStateOf("") }
    var problem by remember(visible) { mutableStateOf<String?>(null) }

    val addDraft: () -> Unit = {
        val typed = SiteList.parse(draft)
        val combined = SiteList.parse((sites + typed.accepted).joinToString("\n"))
        if (combined.accepted != sites) {
            sites = combined.accepted
            SiteList.save(prefs, sites, mode)
        }
        problem = when {
            combined.rejected.isNotEmpty() -> "Можно добавить не больше ${SiteList.MAX_SITES} сайтов"
            typed.rejected.isNotEmpty() -> "Не похоже на адрес сайта: ${typed.rejected.first().take(40)}"
            else -> null
        }
        draft = if (problem == null) "" else typed.rejected.joinToString(" ")
    }
    val close: () -> Unit = {
        addDraft()
        val (oldSites, oldMode) = before
        val changed = sites != oldSites || (mode != oldMode && sites.isNotEmpty())
        onDismiss()
        if (changed) onChanged()
    }

    NfBottomSheet(
        visible = visible,
        onDismiss = close,
        icon = Icons.Default.Language,
        title = "Сайты",
        subtitle = siteModeNote(mode),
        closeLabel = "Готово",
        maxHeightFraction = 0.75f
    ) { entry ->
        NfSegmented(
            options = listOf("Кроме них", "Только их", "Все и они"),
            selectedIndex = SiteMode.entries.indexOf(mode),
            onSelect = { index ->
                mode = SiteMode.entries[index]
                SiteList.save(prefs, sites, mode)
            },
            modifier = entry(0)
        )
        NfInputField(
            value = draft,
            onValueChange = {
                draft = it
                problem = null
            },
            placeholder = "Например, vc.ru",
            isError = problem != null,
            modifier = entry(1),
            trailing = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = draft.isNotBlank(), onClick = addDraft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Добавить сайт",
                        tint = if (draft.isBlank()) Nf.TextSub else Nf.Text,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        )
        problem?.let {
            Text(text = it, color = Nf.RedText, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, modifier = entry(2))
        }
        if (LocalIsTv.current) {
            NfButton(
                text = "Добавить сайт",
                style = NfButtonStyle.Secondary,
                enabled = draft.isNotBlank(),
                modifier = entry(2),
                onClick = addDraft
            )
        }
        val shape = RoundedCornerShape(14.dp)
        sites.forEachIndexed { index, site ->
            NfRow(
                title = SiteList.shown(site),
                modifier = entry(minOf(index + 2, 5)).clip(shape).background(Nf.Surface).border(1.dp, Nf.LineSoft, shape),
                icon = Icons.Default.Language,
                onClick = {
                    sites = sites - site
                    SiteList.save(prefs, sites, mode)
                },
                trailing = { Icon(Icons.Default.Close, contentDescription = "Убрать", tint = Nf.TextSub, modifier = Modifier.size(20.dp)) }
            )
        }
    }
}
