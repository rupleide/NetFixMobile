package com.rupleide.netfix

import android.app.Application
import com.rupleide.netfix.core.UpdateCleanup
import com.rupleide.netfix.core.debug.AppDebugManager
import com.rupleide.netfix.core.debug.CrashLog
import com.rupleide.netfix.core.dnscheck.DnsCatalog
import com.rupleide.netfix.core.dpibypass.BreakThrough
import com.rupleide.netfix.core.dpibypass.BypassStopLog

class NetFixApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        UpdateCleanup.runIfNeeded(this)
        AppDebugManager.init(this)
        BreakThrough.recover(this)
        BypassStopLog.checkAfterLaunch(this)
        DnsCatalog.load(this)
        Thread({ DnsCatalog.refreshIfStale(this) }, "DnsCatalog").apply { isDaemon = true }.start()
    }
}
