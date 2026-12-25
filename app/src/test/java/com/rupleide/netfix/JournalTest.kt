package com.rupleide.netfix

import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.debug.CrashLog
import com.rupleide.netfix.core.debug.ExitReasons
import com.rupleide.netfix.core.debug.JournalStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun linesSurviveNewStore() {
        JournalStore(folder.root).append(listOf("первая", "вторая"))
        JournalStore(folder.root).append(listOf("третья"))
        assertEquals(listOf("первая", "вторая", "третья"), JournalStore(folder.root).readAll())
    }

    @Test
    fun oldFilesAreDroppedAndNewestStay() {
        val store = JournalStore(folder.root, maxFileBytes = 100, maxFiles = 3)
        repeat(200) { store.append(listOf("строка $it")) }
        val lines = store.readAll()
        assertEquals("строка 199", lines.last())
        assertFalse("строка 0" in lines)
        assertEquals(3, folder.root.listFiles()!!.size)
        assertTrue(folder.root.listFiles()!!.sumOf { it.length() } < 600)
        assertEquals(lines.sortedBy { it.removePrefix("строка ").toInt() }, lines)
    }

    @Test
    fun clearRemovesOnlyJournal() {
        val other = folder.newFile("other.txt")
        val store = JournalStore(folder.root)
        store.append(listOf("строка"))
        store.clear()
        assertTrue(store.readAll().isEmpty())
        assertTrue(other.exists())
    }

    @Test
    fun currentRunIsNotPrevious() {
        assertEquals(listOf("=== 1", "a"), JournalStore.beforeRun(listOf("=== 1", "a", "=== 2", "b"), "=== 2"))
        assertEquals(listOf("=== 1", "a"), JournalStore.beforeRun(listOf("=== 1", "a"), "=== 2"))
    }

    @Test
    fun keepsThreeLastCrashes() {
        var saved = ""
        repeat(5) { saved = CrashLog.add(saved, "сбой $it", "Ошибка $it\n\tat место") }
        assertFalse(saved.contains("Ошибка 1"))
        assertEquals(3, Regex("=== Сбой ").findAll(saved).count())
        assertTrue(saved.trim().endsWith("Ошибка 4\n\tat место"))
    }

    @Test
    fun takesMainThreadFromHang() {
        val trace = sequenceOf("шапка", "", "\"main\" prio=5", "  at a", "  at b", "", "\"other\"", "  at c")
        assertEquals("\"main\" prio=5\n  at a\n  at b", ExitReasons.mainThread(trace))
        assertNull(ExitReasons.mainThread(sequenceOf("нет")))
    }

    @Test
    fun emptyConnectsAreCountedNotListed() {
        val real = listOf("Ядро TG: Сеанс #11 +0мс: Telegram подключился к прокси", "Ядро TG: Сеанс #11 +90мс: рукопожатие")
        val empty = listOf("Ядро TG: Сеанс #1 +0мс: Telegram подключился к прокси", "Ядро TG: Сеанс #1 +1мс: Telegram закрыл до рукопожатия: early eof")
        assertEquals(real to 1, AppDebugManager.withoutEmptyConnects(empty + real))
        assertEquals(real to 0, AppDebugManager.withoutEmptyConnects(real))
    }
}
