package com.rupleide.netfix

import com.rupleide.netfix.core.dpibypass.stopUntilFinished
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProxyShutdownTest {

    @Test
    fun stopIsRepeatedUntilCoreHearsIt() = runBlocking {
        val released = CountDownLatch(1)
        val entered = CountDownLatch(1)
        val requests = AtomicInteger()
        val job = CoroutineScope(Dispatchers.IO).launch {
            entered.countDown()
            released.await()
        }
        entered.await()
        val stopped = stopUntilFinished(job, timeoutMs = 5_000, retryMs = 10) {
            if (requests.incrementAndGet() == 3) released.countDown()
        }
        assertTrue(stopped)
        assertTrue(requests.get() >= 3)
    }

    @Test
    fun hungCoreIsReported() = runBlocking {
        val released = CountDownLatch(1)
        val entered = CountDownLatch(1)
        val job = CoroutineScope(Dispatchers.IO).launch {
            entered.countDown()
            released.await()
        }
        entered.await()
        val stopped = stopUntilFinished(job, timeoutMs = 100, retryMs = 10) {}
        released.countDown()
        assertFalse(stopped)
    }
}
