package com.rupleide.netfix.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings

object PrivateDnsSettings {
    private const val FRAGMENT_KEY = ":settings:fragment_args_key"
    private const val FRAGMENT_ARGS = ":settings:show_fragment_args"
    private const val PRIVATE_DNS_KEY = "private_dns_settings"

    private fun Intent.highlighted(): Intent = putExtra(FRAGMENT_KEY, PRIVATE_DNS_KEY)
        .putExtra(FRAGMENT_ARGS, Bundle().apply { putString(FRAGMENT_KEY, PRIVATE_DNS_KEY) })

    fun intents(): List<Intent> = listOf(
        Intent("android.settings.PRIVATE_DNS_SETTINGS"),
        Intent("com.android.settings.PRIVATE_DNS_SETTINGS"),
        Intent("wireless.settings.PRIVATE_DNS_SETTINGS"),
        Intent().setClassName("com.android.settings", "com.android.settings.Settings\$WirelessSettingsActivity").highlighted(),
        Intent(Settings.ACTION_WIRELESS_SETTINGS).highlighted(),
        Intent(Settings.ACTION_WIFI_SETTINGS),
        Intent(Settings.ACTION_SETTINGS)
    )

    fun open(context: Context): Boolean {
        for (intent in intents()) {
            val launch = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launch.resolveActivity(context.packageManager) == null) continue
            if (runCatching { context.startActivity(launch) }.isSuccess) return true
        }
        return false
    }
}
