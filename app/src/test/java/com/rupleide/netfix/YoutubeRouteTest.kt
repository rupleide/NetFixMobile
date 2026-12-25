package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.WarpState
import com.rupleide.netfix.ui.components.NfHeroTone
import com.rupleide.netfix.ui.components.RouteAction
import com.rupleide.netfix.ui.components.RouteFacts
import com.rupleide.netfix.ui.components.UsualWay
import com.rupleide.netfix.ui.components.routeStatus
import com.rupleide.netfix.ui.components.usualWay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeRouteTest {
    private fun way(running: Boolean = true, checking: Boolean = false, checked: Boolean = true, working: Boolean = false, opened: Int = 0, blocked: Boolean = false) =
        usualWay(running, checking, checked, working, opened, blocked)

    @Test
    fun usualWayFollowsTheLastCheck() {
        assertEquals(UsualWay.Off, way(running = false, working = true, opened = 13))
        assertEquals(UsualWay.Checking, way(running = false, checking = true))
        assertEquals(UsualWay.Unchecked, way(checked = false, working = true, opened = 13))
        assertEquals(UsualWay.Works, way(working = true, opened = 13))
        assertEquals(UsualWay.Partly, way(opened = 9))
        assertEquals(UsualWay.NoVideo, way(opened = 9, blocked = true))
        assertEquals(UsualWay.Fails, way(opened = 0, blocked = true))
    }

    @Test
    fun oneNextStepInEveryState() {
        val broken = routeStatus(WarpState.Off, UsualWay.NoVideo)
        assertTrue(broken.subtitle.contains("Cloudflare"))
        val afterFailure = routeStatus(WarpState.Off, UsualWay.NoVideo, RouteFacts(cloudflareFailed = true))
        assertTrue(afterFailure.subtitle.contains("Если ничего не помогло"))
        assertNull(routeStatus(WarpState.Waiting, UsualWay.Off).action)
        assertEquals(RouteAction.Reconnect, routeStatus(WarpState.Silent, UsualWay.Works).action)
        assertEquals(RouteAction.Helper, routeStatus(WarpState.Silent, UsualWay.Fails).action)
        assertNull(routeStatus(WarpState.Working, UsualWay.Fails).action)
    }

    @Test
    fun discordIsPromisedOnlyAfterACheck() {
        val unchecked = RouteFacts(discordChecked = false)
        assertFalse(routeStatus(WarpState.Working, UsualWay.Works, unchecked).subtitle.contains("Discord"))
        assertFalse(routeStatus(WarpState.Off, UsualWay.Works, unchecked).subtitle.contains("Discord"))
        assertTrue(routeStatus(WarpState.Working, UsualWay.Unchecked, RouteFacts(scanned = false)).subtitle.contains("Если Discord не откроется"))
    }

    @Test
    fun greenOnlyWhenSomethingReallyWorks() {
        WarpState.values().forEach { state ->
            UsualWay.values().forEach { usual ->
                val green = routeStatus(state, usual).tone == NfHeroTone.Good
                assertEquals(state == WarpState.Working || (state == WarpState.Off && usual == UsualWay.Works), green)
            }
        }
        assertNotEquals(routeStatus(WarpState.Waiting, UsualWay.Works).title, routeStatus(WarpState.Working, UsualWay.Works).title)
    }
}
