package com.rupleide.netfix.core.dpibypass

import com.rupleide.netfix.core.debug.AppDebugManager as Log

class ByeDpiProxy(private val holder: String = "проверка") {
    companion object {
        @Volatile
        var lastArgs: List<String>? = null
            private set

        const val BUSY = -2
        const val CANCELLED = -3
        private const val TAKEOVER_ATTEMPTS = 20
        private const val TAKEOVER_WAIT_MS = 250L
        private const val MAX_LOGGED_ARGS = 1_500
        private val ownershipLock = Any()
        private var owner: ByeDpiProxy? = null
        init {
            System.loadLibrary("byedpi")
        }

        private fun stopCurrentOwner() {
            synchronized(ownershipLock) {
                if (owner != null) owner?.jniStopProxy()
            }
        }

        private fun requestCurrentOwnerStop() {
            synchronized(ownershipLock) { owner?.jniRequestStop() }
        }

        fun currentHolder(): String? = synchronized(ownershipLock) { owner?.holder }

        fun nudgeAbandoned(): Boolean = synchronized(ownershipLock) {
            val current = owner
            if (current == null || !current.stopRequested) return@synchronized false
            current.jniRequestStop()
            true
        }
    }

    @Volatile
    private var stopRequested = false

    val canStart: Boolean
        get() = !stopRequested

    val ownsCore: Boolean
        get() = synchronized(ownershipLock) { owner === this }

    fun requestStop() {
        synchronized(ownershipLock) {
            stopRequested = true
            if (owner === this) jniRequestStop()
        }
    }

    fun startProxyTakingOver(
        preferences: ByeDpiProxyPreferences,
        portOverride: Int? = null,
        extraArgs: List<String> = emptyList(),
        leadingArgs: List<String> = emptyList(),
        cleanTakeover: Boolean = false
    ): Int {
        var code = startProxy(preferences, portOverride, extraArgs, leadingArgs)
        var attempts = 0
        while (code == BUSY && attempts < TAKEOVER_ATTEMPTS && !StrategyTestManager.isTesting && !StrategyTestManager.isVerifying) {
            Log.w("ByeDpiProxy", "Ядро занято (${currentHolder() ?: "уже свободно"}), освобождаю для «$holder»")
            if (cleanTakeover) requestCurrentOwnerStop() else stopCurrentOwner()
            Thread.sleep(TAKEOVER_WAIT_MS)
            attempts += 1
            code = startProxy(preferences, portOverride, extraArgs, leadingArgs)
        }
        return code
    }

    fun startProxy(
        preferences: ByeDpiProxyPreferences,
        portOverride: Int? = null,
        extraArgs: List<String> = emptyList(),
        leadingArgs: List<String> = emptyList()
    ): Int {
        val preparedArgs = prepareArgs(preferences)
        val portArgs = if (portOverride != null) ProxyPortResolver.withPort(preparedArgs, portOverride) else preparedArgs
        val withLeading = if (leadingArgs.isEmpty() || portArgs.isEmpty()) portArgs else arrayOf(portArgs[0]) + leadingArgs + portArgs.drop(1)
        val args = withLeading + extraArgs
        synchronized(ownershipLock) {
            if (stopRequested) return CANCELLED
            if (owner != null) return BUSY
            owner = this
        }
        try {
            lastArgs = args.toList()
            Log.i("ByeDpiProxy", "Ядро «$holder» запускается: ${args.joinToString(" ").take(MAX_LOGGED_ARGS)}")
            val startedAt = System.currentTimeMillis()
            com.rupleide.netfix.core.debug.YoutubeTrace.coreStarting()
            val code = jniStartProxy(args)
            com.rupleide.netfix.core.debug.YoutubeTrace.coreStopped(System.currentTimeMillis() - startedAt)
            Log.i("ByeDpiProxy", "Ядро «$holder» завершилось: код $code, работало ${(System.currentTimeMillis() - startedAt) / 1000} с")
            return code
        } finally {
            synchronized(ownershipLock) { owner = null }
        }
    }

    fun stopProxy(): Int {
        return synchronized(ownershipLock) {
            if (owner === this) jniStopProxy() else -1
        }
    }

    fun jniForceClose(): Int = synchronized(ownershipLock) {
        if (owner === this) jniCloseProxy() else -1
    }

    private fun prepareArgs(preferences: ByeDpiProxyPreferences): Array<String> =
        when (preferences) {
            is ByeDpiProxyCmdPreferences -> preferences.args
            is ByeDpiProxyUIPreferences -> preferences.uiargs
        }

    private external fun jniStartProxy(args: Array<String>): Int
    private external fun jniStopProxy(): Int
    private external fun jniCloseProxy(): Int
    private external fun jniRequestStop(): Int
}
