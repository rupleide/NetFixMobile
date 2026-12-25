package com.rupleide.netfix.core.dpibypass

class NetworkChangeTracker<T : Any> {
    private val available = LinkedHashSet<T>()
    private var last: T? = null
    private var lostEverything = false
    private val ranks = LinkedHashMap<T, Int>()
    private var main: T? = null
    private var seenAny = false

    @Synchronized
    fun mainChangedOnAvailable(network: T, rank: Int): Boolean {
        ranks.remove(network)
        ranks[network] = rank
        return updateMain()
    }

    @Synchronized
    fun mainChangedOnLost(network: T): Boolean {
        ranks.remove(network)
        return updateMain()
    }

    private fun updateMain(): Boolean {
        val best = ranks.values.maxOrNull()
        val next = main?.takeIf { ranks[it] != null && ranks[it] == best } ?: ranks.entries.lastOrNull { it.value == best }?.key
        if (next == main) return false
        main = next
        if (next == null) return false
        val changed = seenAny
        seenAny = true
        return changed
    }

    @Synchronized
    fun onAvailable(network: T, restartAfterLoss: Boolean): Boolean {
        val previous = last
        val returned = lostEverything
        available.add(network)
        last = network
        lostEverything = false
        return (previous != null && previous != network) || (restartAfterLoss && returned)
    }

    @Synchronized
    fun onLost(network: T, restartAfterLoss: Boolean): Boolean {
        available.remove(network)
        if (network != last) return false
        last = if (restartAfterLoss) available.lastOrNull() else null
        lostEverything = last == null
        return last != null
    }
}
