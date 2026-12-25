package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.VideoSpeed
import com.rupleide.netfix.core.help.HelpMeasure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.InputStream

class VideoSpeedTest {
    private class Line(private val total: Int, private val kbps: Long, private val waitMs: Long, private val breakAt: Int = Int.MAX_VALUE) : InputStream() {
        var clock = 0L
        private var sent = 0
        private var spentMicros = 0L

        override fun read(): Int = error("не используется")

        override fun read(target: ByteArray, offset: Int, length: Int): Int {
            if (sent == 0) clock += waitMs
            if (sent >= breakAt) {
                clock += 4_000
                throw IOException("тишина")
            }
            if (sent >= total) return -1
            val count = minOf(length, total - sent)
            val before = spentMicros / 1000
            spentMicros += count * 1_000_000L / (kbps * 1024)
            clock += spentMicros / 1000 - before
            sent += count
            return count
        }
    }

    private fun speed(line: Line) = VideoSpeed.read(line) { line.clock }

    @Test
    fun longConnectionDoesNotLowerTheSpeed() {
        val quick = speed(Line(VideoSpeed.MAX_BYTES, 6_000, waitMs = 50))!!
        val delayed = speed(Line(VideoSpeed.MAX_BYTES, 6_000, waitMs = 3_000))!!
        assertTrue("${delayed.kbps}", delayed.kbps in 5_800..6_200)
        assertEquals(quick.kbps, delayed.kbps)
        assertEquals("этого хватает даже для 4K", HelpMeasure.videoQualityFor(delayed.kbps))
    }

    @Test
    fun slowLineStaysSlow() {
        val slow = speed(Line(VideoSpeed.MAX_BYTES, 100, waitMs = 50))!!
        assertTrue("${slow.kbps}", slow.kbps in 90..110)
        assertTrue(slow.bytes < 600 * 1024)
    }

    @Test
    fun brokenDownloadCountsTheSilence() {
        val broken = speed(Line(VideoSpeed.MAX_BYTES, 6_000, waitMs = 50, breakAt = 128 * 1024))!!
        assertTrue("${broken.kbps}", broken.kbps < 40)
    }

    @Test
    fun emptyAnswerHasNoSpeed() {
        assertNull(speed(Line(0, 1_000, waitMs = 10)))
    }
}
