package com.rupleide.netfix

import com.rupleide.netfix.core.help.HelpFailures
import com.rupleide.netfix.core.help.HostCheck
import com.rupleide.netfix.core.help.HostFailure
import com.rupleide.netfix.core.help.HostVerdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLHandshakeException

class HelpFailureTest {
    @Test
    fun errorsAreNamedByTheirRealKind() {
        assertEquals(HostFailure.Timeout, HelpFailures.of(SocketTimeoutException("connect timed out")))
        assertEquals(HostFailure.Dns, HelpFailures.of(UnknownHostException("youtube.com")))
        assertEquals(HostFailure.Refused, HelpFailures.of(ConnectException("Connection refused")))
        assertEquals(HostFailure.Reset, HelpFailures.of(SocketException("Connection reset")))
        assertEquals(HostFailure.Socks, HelpFailures.of(SocketException("SOCKS: Host unreachable")))
        assertEquals(HostFailure.Certificate, HelpFailures.of(SSLHandshakeException("bad").apply { initCause(CertificateException("untrusted")) }))
    }

    @Test
    fun describeSkipsWorkingHostsAndNamesTheFailedOnes() {
        val ok = HostCheck(HostVerdict.Ok)
        assertNull(HelpFailures.describe(mapOf("a.com" to ok)))
        val text = HelpFailures.describe(mapOf("a.com" to ok, "b.com/path" to HostCheck(HostVerdict.Blocked, HostFailure.Timeout)))!!
        assertTrue(text.endsWith(": b.com"))
    }

    @Test
    fun videoServerCodeIsShown() {
        assertEquals("YouTube не дал ссылку на видео", HelpFailures.video("player: нет ссылки на поток"))
        assertNull(HelpFailures.video(null))
    }
}
