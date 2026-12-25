package com.rupleide.netfix.core.dpibypass

import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeoutOrNull

const val PROXY_STOP_TIMEOUT_MS = 4_000L
private const val PROXY_STOP_RETRY_MS = 100L

suspend fun stopUntilFinished(
    job: Job,
    timeoutMs: Long = PROXY_STOP_TIMEOUT_MS,
    retryMs: Long = PROXY_STOP_RETRY_MS,
    requestStop: () -> Unit
): Boolean {
    job.cancel()
    return withTimeoutOrNull(timeoutMs) {
        while (!job.isCompleted) {
            requestStop()
            withTimeoutOrNull(retryMs) { job.join() }
        }
        true
    } ?: false
}

fun ByeDpiProxy.stopInBackground() {
    requestStop()
    Thread({
        val deadline = System.nanoTime() + PROXY_STOP_TIMEOUT_MS * 1_000_000
        while (ownsCore && System.nanoTime() < deadline) {
            requestStop()
            Thread.sleep(PROXY_STOP_RETRY_MS)
        }
    }, "ByeDpiStop").apply { isDaemon = true }.start()
}
