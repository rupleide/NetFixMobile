package com.rupleide.netfix.core.tgproxy

import android.content.Context
import com.rupleide.netfix.core.dpibypass.ByeDpiVpnService
import com.rupleide.netfix.core.dpibypass.ServiceManager
import com.rupleide.netfix.core.dpibypass.getProxyIpAndPort

object TgProxyAddresses {
    fun socksAddress(context: Context): String? {
        if (ServiceManager.rootMode(context)) return null
        val prefs = context.getSharedPreferences(context.packageName + "_preferences", Context.MODE_PRIVATE)
        val (ip, savedPort) = prefs.getProxyIpAndPort()
        return "$ip:${ByeDpiVpnService.liveProxyPort ?: savedPort}"
    }

    fun socksNote(socksAddress: String?): String? =
        socksAddress?.let { "Для других программ есть SOCKS5: $it. Он работает, пока включён обход." }

    fun note(telegramAddress: String, socksAddress: String?): String {
        val telegram = "Адрес $telegramAddress только для Telegram."
        if (socksAddress == null) return "$telegram Другим программам он не подойдёт."
        return "$telegram Для других программ есть SOCKS5: $socksAddress. Он работает, пока включён обход."
    }
}
