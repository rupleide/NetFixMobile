package com.rupleide.netfix.core.dpibypass

data class SitePlan(
    val leading: List<String>,
    val strategy: List<String>,
    val keepPassthrough: Boolean = true,
    val keepVideo: Boolean = true,
    val unsupported: Boolean = false
) {
    fun leadingArgs(passthrough: List<String>, video: List<String>): List<String> =
        leading + (if (keepPassthrough) passthrough else emptyList()) + (if (keepVideo) video else emptyList())
}

object SiteArgs {
    private const val RECHECK_SECONDS = "60"
    private const val VIDEO_DOMAIN = "googlevideo.com"
    private const val NO_HOST = "none.invalid"
    private const val TCP_ONLY = "-Kt,h"
    private const val DESYNC = "sdoqfMrm"
    private const val WITH_VALUE = "wipIbcxALuTByKHVRsdoqfntlOQeMrmagWPjC#/GJkz@^&"

    private val youtubeDomains = listOf(
        "youtube.com",
        VIDEO_DOMAIN,
        "ytimg.com",
        "ggpht.com",
        "youtu.be",
        "youtube-nocookie.com",
        "youtubei.googleapis.com",
        "youtube.googleapis.com",
        "yt3.googleusercontent.com"
    )

    private val longWithValue = mapOf(
        "pidfile" to 'w', "ip" to 'i', "port" to 'p', "conn-ip" to 'I', "buf-size" to 'b', "max-conn" to 'c', "debug" to 'x',
        "auto" to 'A', "auto-mode" to 'L', "cache-ttl" to 'u', "timeout" to 'T', "copy" to 'B', "cache-file" to 'y',
        "proto" to 'K', "hosts" to 'H', "pf" to 'V', "round" to 'R', "split" to 's', "disorder" to 'd', "oob" to 'o',
        "disoob" to 'q', "fake" to 'f', "fake-sni" to 'n', "ttl" to 't', "fake-data" to 'l', "fake-offset" to 'O',
        "fake-tls-mod" to 'Q', "oob-data" to 'e', "mod-http" to 'M', "tlsrec" to 'r', "tlsminor" to 'm', "udp-fake" to 'a',
        "def-ttl" to 'g', "await-int" to 'W', "protect-path" to 'P', "ipset" to 'j', "connect-to" to 'C', "comment" to '#',
        "cache-merge" to '/', "redirect-to" to 'G', "redirect-set" to 'J', "dns-to" to 'k', "quic-giveup" to 'z',
        "keep-timeout-suffix" to '@', "dead-ttl" to '^', "reply-timeout" to '&'
    )
    private val longFlags = setOf(
        "daemon", "no-domain", "no-ipv6", "no-udp", "help", "version", "transparent", "tfo", "md5sig", "wait-send", "drop-sack",
        "quic-block", "skip-client-close", "keep-when-full", "dead-connect"
    )

    private class Piece(val name: Char?, val value: String, val tokens: List<String>)

    private class Group(val header: Piece?, val pieces: MutableList<Piece> = mutableListOf()) {
        fun has(name: Char): Boolean = pieces.any { it.name == name }

        fun values(name: Char): List<String> = pieces.filter { it.name == name }.map { it.value }

        val protocols: Set<Char>
            get() = values('K').flatMap { it.split(',') }.mapNotNull { it.firstOrNull() }.toSet()

        val servesUdp: Boolean
            get() = 'u' in protocols

        val changesTraffic: Boolean
            get() = pieces.any { it.name != null && it.name in DESYNC }

        val waitsForFailure: Boolean
            get() = header != null && header.value.split(',').any { it.firstOrNull() in setOf('t', 'r', 's', 'c') }

        val servesHttps: Boolean
            get() = values('V').all { range ->
                val from = range.substringBefore('-').toIntOrNull()
                val to = range.substringAfter('-').toIntOrNull()
                from != null && to != null && 443 in from..to
            }
    }

    fun unchanged(strategyArgs: List<String>): SitePlan = SitePlan(emptyList(), strategyArgs)

    fun build(mode: SiteMode, sites: List<String>, strategyArgs: List<String>): SitePlan {
        if (sites.isEmpty()) return unchanged(strategyArgs)
        val hosts = withCompanions(sites)
        if (mode == SiteMode.Skip) return SitePlan(skipGroups(hosts), strategyArgs)
        val groups = groups(strategyArgs) ?: return SitePlan(emptyList(), strategyArgs, unsupported = true)
        return if (mode == SiteMode.Only) only(groups, hosts) else add(groups, hosts, strategyArgs)
    }

    fun withCompanions(sites: List<String>): List<String> {
        val youtube = sites.any { it == "youtube.com" || it.endsWith(".youtube.com") || it == "youtu.be" }
        return if (youtube) (sites + youtubeDomains).distinct() else sites
    }

    private fun hostValue(hosts: List<String>): String = ":" + hosts.joinToString(" ")

    private fun skipGroups(hosts: List<String>): List<String> {
        val group = listOf(TCP_ONLY, "-H", hostValue(hosts))
        return group + "-An" + group + listOf("-u", RECHECK_SECONDS, "-An")
    }

    private fun only(groups: List<Group>, hosts: List<String>): SitePlan {
        val strategy = groups.flatMap { group -> group.header?.tokens.orEmpty() + limited(group, hosts) }
        return SitePlan(
            leading = emptyList(),
            strategy = strategy + listOf("-An", "-u", RECHECK_SECONDS),
            keepPassthrough = false,
            keepVideo = VIDEO_DOMAIN in hosts
        )
    }

    private fun limited(group: Group, hosts: List<String>): List<String> {
        if (group.servesUdp) return group.pieces.filter { it.name != 'a' }.flatMap { it.tokens }
        val kept = group.pieces.filter { it.name != 'H' }.flatMap { it.tokens }
        val protocol = if ('t' in group.protocols || 'h' in group.protocols) emptyList() else listOf(TCP_ONLY)
        val allowed = if (group.has('H')) common(hosts, inlineHosts(group)).ifEmpty { listOf(NO_HOST) } else hosts
        return kept + protocol + listOf("-H", hostValue(allowed))
    }

    private fun add(groups: List<Group>, hosts: List<String>, strategyArgs: List<String>): SitePlan {
        val tcp = groups.filter { !it.servesUdp && it.changesTraffic }
        val alreadyServed = tcp.any { !it.waitsForFailure && !it.has('H') && !it.has('j') && it.servesHttps }
        if (alreadyServed) return unchanged(strategyArgs)
        val strategy = groups.flatMap { group ->
            val tokens = group.header?.tokens.orEmpty() + group.pieces.flatMap { it.tokens }
            if (group in tcp && group.has('H')) tokens + listOf("-H", hostValue(hosts)) else tokens
        }
        return unchanged(strategy)
    }

    private fun inlineHosts(group: Group): List<String> = group.values('H')
        .filter { it.startsWith(":") }
        .flatMap { it.drop(1).split(' ', '\n', '\r') }
        .filter { it.isNotEmpty() }
        .map { it.lowercase() }

    private fun common(sites: List<String>, groupHosts: List<String>): List<String> = sites.flatMap { site ->
        if (groupHosts.any { site == it || site.endsWith(".$it") }) listOf(site)
        else groupHosts.filter { it.endsWith(".$site") }
    }.distinct()

    private fun groups(args: List<String>): List<Group>? {
        val pieces = pieces(args) ?: return null
        val groups = mutableListOf(Group(null))
        for (piece in pieces) {
            if (piece.name == 'A') groups += Group(piece) else groups.last().pieces += piece
        }
        return groups
    }

    private fun pieces(args: List<String>): List<Piece>? {
        val found = mutableListOf<Piece>()
        var index = 0
        while (index < args.size) {
            val token = args[index++]
            if (!token.startsWith("-") || token.length < 2) {
                found += Piece(null, "", listOf(token))
                continue
            }
            if (token.startsWith("--")) {
                val option = token.drop(2).substringBefore('=')
                val short = longWithValue[option]
                when {
                    short == null && option in longFlags -> found += Piece(null, "", listOf(token))
                    short == null -> return null
                    '=' in token -> found += Piece(short, token.substringAfter('='), listOf(token))
                    else -> {
                        val value = args.getOrNull(index++) ?: return null
                        found += Piece(short, value, listOf(token, value))
                    }
                }
                continue
            }
            val name = token[1]
            when {
                name !in WITH_VALUE -> if (token.length > 2) return null else found += Piece(name, "", listOf(token))
                token.length > 2 -> found += Piece(name, token.drop(2), listOf(token))
                else -> {
                    val value = args.getOrNull(index++) ?: return null
                    found += Piece(name, value, listOf(token, value))
                }
            }
        }
        return found
    }
}
