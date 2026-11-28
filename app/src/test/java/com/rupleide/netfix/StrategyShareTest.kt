package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.StrategyShare
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun ordinaryTextIsIgnored() {
        assertNull(StrategyShare.extract("Привет, как дела? - нормально"))
        assertNull(StrategyShare.extract(""))
        assertNull(StrategyShare.extract(null))
    }
}
