package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.FreshStrategies
import com.rupleide.netfix.core.dpibypass.StrategyCommandCheck
import com.rupleide.netfix.core.dpibypass.StrategyTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrategyCommandCheckTest {
    private fun problem(command: String): String = StrategyCommandCheck.problemIn(command).orEmpty()

    @Test
    fun everyBuiltInStrategyPasses() {
        FreshStrategies.EVERY.forEach { strategy ->
            assertNull(strategy, StrategyCommandCheck.problemIn(StrategyTester.buildRunnableCommand(strategy)))
        }
    }

    @Test
    fun longNamesAndQuotedListsPass() {
        assertNull(StrategyCommandCheck.problemIn("--fake -1 --ttl=8 --split 1+s --disorder 3+s -a1"))
        assertNull(StrategyCommandCheck.problemIn("-H \":youtube.com googlevideo.com\" -o1 -r-5+se"))
        assertNull(StrategyCommandCheck.problemIn("-Kt -H :googlevideo.com -C 127.0.0.1:10808 -An -s1+s", ownProxyAllowed = true))
        assertNotNull(StrategyCommandCheck.problemIn("-o1 -y /sdcard/a", ownProxyAllowed = true))
        assertNull(StrategyCommandCheck.problemIn("ciadpi -i 127.0.0.1 -p 1080 -o1 -d1"))
    }

    @Test
    fun commandsThatTouchAddressesOrFilesAreRefused() {
        listOf("-o1 -C 10.0.0.1:80", "-o1 --connect-to=10.0.0.1:80", "-o1 -y /sdcard/a", "-o1 -w /sdcard/a", "-o1 -D").forEach {
            assertTrue(it, problem(it).contains("не разрешён"))
        }
        listOf("-H /sdcard/hosts.txt -o1", "-j /sdcard/ips.txt -o1", "-l /sdcard/fake.bin -f-1").forEach {
            assertTrue(it, problem(it).contains("двоеточие"))
        }
    }

    @Test
    fun problemsAreNamed() {
        assertEquals("Команда пустая", problem("  "))
        assertTrue(problem("привет").contains("с дефиса"))
        assertTrue(problem("\u2014o1 -d1").contains("длинное тире"))
        assertTrue(problem("-o1 \u2013d1").contains("длинное тире"))
        assertTrue(problem("-o1 -s").contains("не хватает значения"))
        assertTrue(problem("-o1 -sabc").contains("неверное значение"))
        assertTrue(problem("-o1 -t300").contains("неверное значение"))
        assertTrue(problem("-o1 слово").contains("Лишнее слово"))
        assertTrue(problem("-o1 -v").contains("не знает ключ"))
        assertTrue(problem("-H \":youtube.com -o1").contains("кавычка"))
        assertTrue(problem("-H {list:youtube} -o1").contains("{list:"))
    }

    @Test
    fun hugeTextIsRefused() {
        assertNotNull(StrategyCommandCheck.problemIn("-o1 ".repeat(10_000)))
        assertNotNull(StrategyCommandCheck.problemIn("-o1 -At ".repeat(100)))
    }
}
