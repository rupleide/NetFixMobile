package com.rupleide.netfix.core.dpibypass

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import java.net.Inet4Address

private const val LAST_OPERATOR_KEY = "byedpi_mobile_operator"

fun Context.mobileOperatorCode(): String? = try {
    val telephony = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    val subscription = SubscriptionManager.getDefaultDataSubscriptionId()
    val forData = if (subscription != SubscriptionManager.INVALID_SUBSCRIPTION_ID) telephony.createForSubscriptionId(subscription) else telephony
    forData.simOperator?.takeIf { it.isNotBlank() }
} catch (_: Exception) {
    null
}

fun Context.networkIdentity(kind: NetworkKind): String? {
    if (kind == NetworkKind.Mobile) return mobileOperatorCode()
    return try {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val properties = manager.allNetworks.firstNotNullOfOrNull { network ->
            val capabilities = manager.getNetworkCapabilities(network) ?: return@firstNotNullOfOrNull null
            val physical = !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
            if (physical) manager.getLinkProperties(network) else null
        } ?: return null
        val gateway = properties.routes.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }?.gateway?.hostAddress
        val dns = properties.dnsServers.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }.sorted()
        if (gateway == null && dns.isEmpty()) null else Integer.toHexString((listOfNotNull(gateway) + dns).joinToString("|").hashCode())
    } catch (_: Exception) {
        null
    }
}

fun switchOperatorStrategy(prefs: SharedPreferences, operator: String?): Boolean {
    if (operator.isNullOrBlank()) return false
    val last = prefs.getString(LAST_OPERATOR_KEY, null)
    if (last == operator) return false
    val current = prefs.strategyForNetwork(NetworkKind.Mobile)
    val remembered = prefs.getString(operatorStrategyKey(operator), null)
    val editor = prefs.edit().putString(LAST_OPERATOR_KEY, operator)
    if (last != null && current != null) editor.putString(operatorStrategyKey(last), current)
    editor.apply()
    if (remembered == null || remembered == current) return false
    prefs.rememberStrategyForNetwork(NetworkKind.Mobile, remembered)
    return true
}

private fun operatorStrategyKey(operator: String) = "${ACTIVE_STRATEGY_KEY}_operator_$operator"

fun checkedAgo(at: Long, now: Long): String {
    val minutes = (now - at).coerceAtLeast(0) / 60_000
    return when {
        minutes < 1 -> "только что"
        minutes < 60 -> "$minutes мин назад"
        minutes < 24 * 60 -> "${minutes / 60} ч назад"
        else -> "${minutes / (24 * 60)} дн назад"
    }
}
