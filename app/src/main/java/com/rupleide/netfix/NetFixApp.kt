package com.rupleide.netfix

import android.app.Application
import com.rupleide.netfix.core.UpdateCleanup
import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.dnscheck.DnsCatalog

class NetFixApp : Application() {
    override fun onCreate() {
        super.onCreate()
        UpdateCleanup.runIfNeeded(this)
        if (BuildConfig.DEBUG) AppDebugManager.init(this)
        DnsCatalog.load(this)
        Thread({ DnsCatalog.refreshIfStale(this) }, "DnsCatalog").apply { isDaemon = true }.start()
    }
}
