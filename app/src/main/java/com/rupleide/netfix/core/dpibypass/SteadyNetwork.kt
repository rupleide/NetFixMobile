package com.rupleide.netfix.core.dpibypass

import kotlinx.coroutines.flow.StateFlow

class SteadyNetwork<T : Any>(
    private val available: StateFlow<T?>,
    first: T,
    private val reconnect: suspend () -> T?
) {
    private var used = first

    var gone = false
        private set

    val lost: Boolean get() = available.value != used

    suspend fun <R> measure(block: suspend () -> R): R? {
        repeat(ATTEMPTS) {
            if (gone) return null
            if (lost) {
                val next = reconnect()
                if (next == null) {
                    gone = true
                    return null
                }
                used = next
            }
            val result = block()
            if (!lost) return result
        }
        gone = true
        return null
    }

    companion object {
        const val ATTEMPTS = 4
    }
}
