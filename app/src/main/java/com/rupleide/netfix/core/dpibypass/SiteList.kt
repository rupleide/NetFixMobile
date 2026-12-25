package com.rupleide.netfix.core.dpibypass

import android.content.SharedPreferences
import com.rupleide.netfix.core.compat.CompatibilityManager
import java.net.IDN
import java.util.Locale

enum class SiteMode(val storedValue: String) {
    Skip("skip"),
    Only("only"),
    Add("add")
}

data class SiteInput(val accepted: List<String>, val rejected: List<String>)

object SiteList {
    const val KEY = "site_list"
    const val MODE_KEY = "site_list_mode"
    const val MAX_SITES = 100
    private const val MAX_DOMAIN_LENGTH = 253
    private const val MAX_INPUT_LENGTH = 20_000

    private val label = Regex("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?")
    private val separators = Regex("[\\s,;]+")

    fun sites(prefs: SharedPreferences): List<String> = parse(prefs.getString(KEY, null).orEmpty()).accepted

    fun mode(prefs: SharedPreferences): SiteMode {
        val stored = prefs.getString(MODE_KEY, null)
        return SiteMode.entries.firstOrNull { it.storedValue == stored } ?: SiteMode.Skip
    }

    fun save(prefs: SharedPreferences, sites: List<String>, mode: SiteMode) {
        prefs.edit()
            .putString(KEY, sites.joinToString("\n"))
            .putString(MODE_KEY, mode.storedValue)
            .apply()
    }

    fun parse(text: String): SiteInput {
        val accepted = LinkedHashSet<String>()
        val rejected = mutableListOf<String>()
        text.take(MAX_INPUT_LENGTH).split(separators).filter { it.isNotEmpty() }.forEach { raw ->
            val domain = domainOf(raw)
            if (domain == null || (accepted.size >= MAX_SITES && domain !in accepted)) rejected += raw else accepted += domain
        }
        return SiteInput(accepted.toList(), rejected)
    }

    fun domainOf(raw: String): String? {
        val host = raw.trim()
            .substringAfter("://")
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        val port = host.substringAfter(':', "")
        if (':' in host && (port.isEmpty() || port.any { it !in '0'..'9' })) return null
        val name = host.substringBefore(':')
            .lowercase(Locale.ROOT)
            .removePrefix("*.")
            .removeSuffix(".")
        val ascii = try {
            IDN.toASCII(name, IDN.USE_STD3_ASCII_RULES).lowercase(Locale.ROOT)
        } catch (_: IllegalArgumentException) {
            return null
        }
        val domain = if (ascii.count { it == '.' } > 1) ascii.removePrefix("www.") else ascii
        val labels = domain.split('.')
        if (domain.length > MAX_DOMAIN_LENGTH || labels.size < 2) return null
        if (labels.any { !label.matches(it) } || labels.last().all { it in '0'..'9' }) return null
        return domain
    }

    fun shown(domain: String): String = runCatching { IDN.toUnicode(domain) }.getOrDefault(domain)

    fun leavesOutYoutube(prefs: SharedPreferences): Boolean {
        if (!CompatibilityManager.siteListEnabled(prefs)) return false
        val sites = sites(prefs)
        val listed = "googlevideo.com" in SiteArgs.withCompanions(sites)
        return sites.isNotEmpty() && if (mode(prefs) == SiteMode.Only) !listed else mode(prefs) == SiteMode.Skip && listed
    }

    fun plan(prefs: SharedPreferences, strategyArgs: List<String>): SitePlan =
        if (CompatibilityManager.siteListEnabled(prefs)) SiteArgs.build(mode(prefs), sites(prefs), strategyArgs)
        else SiteArgs.unchanged(strategyArgs)
}
