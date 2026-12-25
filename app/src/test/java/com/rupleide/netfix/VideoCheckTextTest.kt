package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.StreamProbeResult
import com.rupleide.netfix.core.dpibypass.WarpState
import com.rupleide.netfix.ui.components.VideoCheck
import com.rupleide.netfix.ui.components.VideoCheckText
import com.rupleide.netfix.ui.components.videoCheckText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoCheckTextTest {
    private fun done(kbps: Long, loaded: Boolean = true) = VideoCheck.Done(StreamProbeResult(loaded, 50L, kbps, 1_000_000, null))

    @Test
    fun showsSpeedAndQuality() {
        assertEquals(VideoCheckText("Этого хватает даже для 4K", "5,2 МБ/с"), videoCheckText(WarpState.Working, done(5_200)))
        assertEquals(VideoCheckText("Этого мало даже для 720p", "106 КБ/с"), videoCheckText(WarpState.Working, done(106)))
    }

    @Test
    fun failureShowsNoSpeed() {
        assertNull(videoCheckText(WarpState.Working, done(0)).value)
        assertNull(videoCheckText(WarpState.Working, done(900, loaded = false)).value)
        assertNull(videoCheckText(WarpState.Working, VideoCheck.Done(null)).value)
    }

    @Test
    fun asksToTurnNetFixOnFirst() {
        assertEquals("Сначала включите NetFix", videoCheckText(WarpState.Waiting, VideoCheck.Idle).subtitle)
        assertNull(videoCheckText(WarpState.Silent, done(5_200)).value)
    }
}
