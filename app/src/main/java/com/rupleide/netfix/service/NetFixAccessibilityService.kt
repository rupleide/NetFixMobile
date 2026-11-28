package com.rupleide.netfix.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.rupleide.netfix.core.compat.CompatibilityManager

class NetFixAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        val prefs = getSharedPreferences(packageName + "_preferences", Context.MODE_PRIVATE)
        if (!CompatibilityManager.accessibilityAutostartEnabled(prefs)) return
        if (!BootAutostart.justBooted()) return
        BootAutostart.run(this, "accessibility")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    companion object {
        fun isEnabled(context: Context): Boolean {
            val component = ComponentName(context, NetFixAccessibilityService::class.java)
            val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
        }
    }
}
