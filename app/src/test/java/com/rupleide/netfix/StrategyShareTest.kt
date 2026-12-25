package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.FreshStrategies
import com.rupleide.netfix.core.dpibypass.StrategyCode
import com.rupleide.netfix.core.dpibypass.StrategyShare
import com.rupleide.netfix.core.dpibypass.StrategyTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrategyShareTest {
    @Test
    fun sharedTextComesBackWithNameAndCommand() {
        val command = "-o1 -r-5+se -a1"
        val shared = StrategyShare.extract(StrategyShare.shareText("Дом", command))
        assertEquals(StrategyShare.Shared("Дом", command), shared)
    }

    @Test
    fun quotedHostListSurvivesTheRoundTrip() {
        val command = "-H \":ggpht.com googlevideo.com\" -o1 -r-5+se"
        val shared = StrategyShare.extract(StrategyShare.shareText(null, command))
        assertEquals(StrategyShare.Shared(null, command), shared)
    }

    @Test
    fun plainCommandFromChatIsAccepted() {
        val text = "Попробуй вот это, у меня МТС\n-Kt,h -o1 -s1+s -a1\nвидео летает"
        assertEquals("-Kt,h -o1 -s1+s -a1", StrategyShare.extract(text)?.command)
    }

    @Test
    fun builtInStrategyIsSharedWithItsCode() {
        val command = StrategyTester.buildRunnableCommand(FreshStrategies.EVERY.first())
        val text = StrategyShare.shareText("Дом", command)
        assertTrue(text.contains(StrategyCode.codeOf(command)!!))
        assertEquals(StrategyShare.Shared("Дом", command), StrategyShare.extract(text))
    }

    @Test
    fun commandsThatTouchAddressesOrFilesAreRejected() {
        assertNull(StrategyShare.extract("-C 10.0.0.1:80 -o1"))
        assertNull(StrategyShare.extract("-o1 -y /sdcard/cache"))
    }

    @Test
    fun ordinaryTextIsIgnored() {
        assertNull(StrategyShare.extract("Привет, как дела? - нормально"))
        assertNull(StrategyShare.extract(""))
        assertNull(StrategyShare.extract(null))
    }
}
