package com.rupleide.netfix.core.dnscheck

import android.content.SharedPreferences
import com.rupleide.netfix.core.compat.CompatibilityManager
import com.rupleide.netfix.core.compat.TunnelDnsMode

data class SavedDns(val name: String, val servers: List<String>) {
    val key: String get() = "$KEY_PREFIX$name"

    companion object {
        const val KEY_PREFIX = "saved:"
    }
}

object DnsBackup {
    const val KEY_SAVED = "dns_backup_saved"
    const val MAX_SAVED = 5

    fun parse(raw: String?): List<SavedDns> =
        raw.orEmpty().lineSequence().mapNotNull { line ->
            val name = line.substringBefore('|').trim()
            val servers = CompatibilityManager.parseDnsServers(line.substringAfter('|', ""))
            if (name.isEmpty() || servers.isEmpty()) null else SavedDns(name, servers)
        }.distinctBy { it.name }.take(MAX_SAVED).toList()

    fun format(saved: List<SavedDns>): String =
        saved.joinToString("\n") { "${it.name}|${it.servers.joinToString(", ")}" }

    fun with(saved: List<SavedDns>, entry: SavedDns): List<SavedDns> =
        if (saved.any { it.name == entry.name }) {
            saved.map { if (it.name == entry.name) entry else it }
        } else {
            (saved + entry).takeLast(MAX_SAVED)
        }

    fun saved(prefs: SharedPreferences): List<SavedDns> = parse(prefs.getString(KEY_SAVED, null))

    fun current(prefs: SharedPreferences): SavedDns? {
        if (CompatibilityManager.tunnelDnsMode(prefs) != TunnelDnsMode.Custom) return null
        val servers = CompatibilityManager.parseDnsServers(CompatibilityManager.customTunnelDns(prefs))
        if (servers.isEmpty()) return null
        val name = CompatibilityManager.customTunnelDnsName(prefs) ?: servers.joinToString(", ")
        if ('|' in name || TunnelDnsCatalog.preset(name) != null) return null
        return SavedDns(name, servers)
    }

    fun rememberCurrent(prefs: SharedPreferences) {
        if (!CompatibilityManager.dnsBackupListEnabled(prefs)) return
        val entry = current(prefs) ?: return
        val before = saved(prefs)
        val after = with(before, entry)
        if (after != before) prefs.edit().putString(KEY_SAVED, format(after)).apply()
    }

    fun remove(prefs: SharedPreferences, name: String) {
        prefs.edit().putString(KEY_SAVED, format(saved(prefs).filter { it.name != name })).apply()
    }

    fun others(prefs: SharedPreferences): List<SavedDns> {
        if (!CompatibilityManager.dnsBackupListEnabled(prefs)) return emptyList()
        val currentName = current(prefs)?.name
        return saved(prefs).filter { it.name != currentName }
    }

    fun backupServers(prefs: SharedPreferences): List<String> {
        if (CompatibilityManager.tunnelDnsMode(prefs) != TunnelDnsMode.Custom) return emptyList()
        return others(prefs).flatMap { it.servers }.distinct()
    }
}
