package com.rupleide.netfix.core.debug

import java.util.Locale

class CoreVideoTrace(
    private val addressLabel: (String) -> String,
    private val emit: (String) -> Unit
) {
    private class Connection(val client: Int, var remote: Int, var address: String, val openedAt: Long) {
        var host: String? = null
        var guessed = false
        var group: Int? = null
        var attempts = 1
        var helloAt = 0L
        var firstReplyAt = 0L
        var lastDataAt = 0L
        var longestPauseMs = 0L
        var problem: String? = null
        var allFailed = false
        var announced = false
    }

    private class Total {
        var opened = 0
        var silent = 0
        var retried = 0
        var bytes = 0L
        val replies = ArrayList<Long>()
    }

    private val byClient = HashMap<Int, Connection>()
    private val byRemote = HashMap<Int, Connection>()
    private val hostByAddress = HashMap<String, String>()
    private val totals = LinkedHashMap<String, Total>()
    private var desyncRemote = -1
    private var resolvedHost: String? = null
    private var lastError: String? = null
    private var nextGroup: Int? = null
    private var allFailed = false
    private var quicOpened = 0
    private var quicRefused = 0
    private var quicToldAt = 0L

    @Synchronized
    fun clear() {
        forgetConnections()
        totals.clear()
        hostByAddress.clear()
    }

    private fun forgetConnections() {
        byClient.clear()
        byRemote.clear()
        desyncRemote = -1
        resolvedHost = null
        lastError = null
        nextGroup = null
        allFailed = false
    }

    @Synchronized
    fun accept(line: String): Boolean {
        val mark = line.indexOf(TAG_MARK)
        if (mark < 0) return false
        val text = line.substring(mark + TAG_MARK.length).trimEnd()
        val now = timeOf(line) ?: return false
        if (text.startsWith("new event: ")) {
            if (byRemote.isNotEmpty()) onEvent(text, now)
            return true
        }
        when {
            text.startsWith("new conn: ") -> onConnection(text, now)
            text.startsWith("desync TCP: ") -> onDesync(text, now)
            text.startsWith("host: ") -> onHost(text.substring(6).substringBeforeLast(" ("), now)
            text.startsWith("resolve: ") -> resolvedHost = text.substring(9)
            text.startsWith("close: ") -> onClose(text, now)
            text.startsWith("save: ") -> nextGroup = number(text, "id=")
            text.startsWith("unreach ip") -> allFailed = true
            text.startsWith("no reply in time") -> mark(text, "нет ответа вовремя")
            text.startsWith("timeout ") -> mark(text, "данные не дошли вовремя")
            text.startsWith("recv: ") || text.startsWith("send: ") && !text.startsWith("send: pos") -> lastError = text
            text.startsWith("connect") -> lastError = text
            text.startsWith("dead ip, refused") -> emit("сервер недавно не отвечал, ядро сразу отказало, чтобы YouTube взял запасной")
            text.startsWith("not resolved: ") -> text.substring(14).takeIf(YoutubeTrace::isYoutube)?.let { emit("адрес $it не нашёлся") }
            text.startsWith("no free descriptors") -> emit("ядру не хватило свободных соединений, запрос отклонён")
            text.startsWith("udp addr: ") -> if (text.endsWith(":443")) quicOpened += 1
            text.startsWith("quic give up") -> quicRefused += 1
            text.startsWith("group: ") -> onGroup(text)
            text.startsWith("starting proxy") -> forgetConnections()
        }
        tellQuic(now)
        return true
    }

    private fun onConnection(text: String, now: Long) {
        val remote = number(text, "fd=") ?: return
        val client = number(text, "pair=") ?: return
        val address = text.substringAfter("addr=").substringBeforeLast(':')
        val previous = byClient[client]
        if (previous != null) {
            previous.host?.takeIf(YoutubeTrace::isYoutube)?.let { host ->
                val why = previous.problem ?: lastError ?: "ядро не назвало причину"
                emit("$host: приём ${previous.group ?: "?"} не прошёл ($why), пробую приём ${nextGroup ?: "следующий"}")
                total(host).retried += 1
            }
            previous.remote = remote
            previous.address = address
            previous.attempts += 1
            previous.group = nextGroup ?: previous.group
            previous.problem = null
            previous.helloAt = 0L
            previous.firstReplyAt = 0L
            previous.lastDataAt = 0L
            byRemote[remote] = previous
        } else {
            val connection = Connection(client, remote, address, now)
            connection.host = resolvedHost ?: hostByAddress[address]?.also { connection.guessed = true }
            byClient[client] = connection
            byRemote[remote] = connection
        }
        resolvedHost = null
        lastError = null
        nextGroup = null
    }

    private fun onDesync(text: String, now: Long) {
        desyncRemote = number(text, "fd=") ?: return
        val connection = byRemote[desyncRemote] ?: return
        connection.group = number(text, "group=")
        if (connection.helloAt == 0L) connection.helloAt = now
    }

    private fun onHost(host: String, now: Long) {
        val connection = byRemote[desyncRemote] ?: return
        connection.host = host
        connection.guessed = false
        if (YoutubeTrace.isYoutube(host) && hostByAddress.size < MAX_HOSTS) hostByAddress[connection.address] = host
        if (connection.helloAt == 0L) connection.helloAt = now
    }

    private fun onEvent(text: String, now: Long) {
        val type = number(text, "type: ") ?: return
        if (type and DATA_EVENT == 0) return
        val connection = byRemote[number(text, "fd: ") ?: return] ?: return
        if (connection.helloAt == 0L) return
        if (connection.firstReplyAt == 0L) connection.firstReplyAt = now
        else connection.longestPauseMs = maxOf(connection.longestPauseMs, now - connection.lastDataAt)
        connection.lastDataAt = now
        val host = connection.host
        if (!connection.announced && host != null && now - connection.openedAt >= LONG_MS) {
            connection.announced = true
            if (YoutubeTrace.isYoutube(host)) emit("$host: долгое соединение, данные идут, приём ${connection.group ?: "?"}, ${addressLabel(connection.address)}")
        }
    }

    private fun mark(text: String, problem: String) {
        val fd = number(text, "fd=") ?: return
        (byRemote[fd] ?: byClient[fd])?.problem = problem
    }

    private fun onClose(text: String, now: Long) {
        val fd = number(text, "fd=") ?: return
        val connection = byRemote.remove(fd) ?: return
        if (connection.remote != fd) return
        byClient.remove(connection.client)
        val bytes = LONG_AFTER_RECV.find(text)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
        val error = connection.problem ?: lastError
        val everythingFailed = allFailed
        lastError = null
        allFailed = false
        val host = connection.host?.takeIf(YoutubeTrace::isYoutube) ?: return
        val lasted = now - connection.openedAt
        val cancelled = bytes == 0L && error == null && !everythingFailed && lasted < CANCEL_MS
        val reply = if (connection.firstReplyAt > 0) connection.firstReplyAt - connection.helloAt else null
        total(host).apply {
            opened += 1
            this.bytes += bytes
            if (bytes == 0L && !cancelled) silent += 1
            if (reply != null && replies.size < MAX_REPLIES) replies += reply
        }
        emit(buildList {
            add(
                when {
                    cancelled -> "$host: закрыто через ${seconds(lasted)}, ответа ещё не было"
                    bytes == 0L -> "$host: ⚠ сервер ничего не прислал за ${seconds(lasted)}"
                    else -> "$host: ${size(bytes)} за ${seconds(lasted)}"
                }
            )
            if (reply != null && bytes > 0) add("первый ответ $reply мс")
            if (connection.longestPauseMs >= PAUSE_MS) add("самая долгая пауза ${seconds(connection.longestPauseMs)}")
            add("приём ${connection.group ?: "не применялся"}")
            if (connection.attempts > 1) add("попыток ${connection.attempts}")
            if (everythingFailed) add("все приёмы не прошли")
            if (error != null) add(error)
            add(addressLabel(connection.address))
            if (connection.guessed) add("сервер определён по адресу")
        }.joinToString(", "))
    }

    private fun onGroup(text: String) {
        val failed = number(text, "triggered: ") ?: return
        if (failed > 0) emit("за работу ядра приём ${number(text, "group: ")} не прошёл $failed раз, считая все сайты")
    }

    private fun tellQuic(now: Long) {
        if (quicOpened == 0 && quicRefused == 0) return
        if (quicToldAt == 0L) quicToldAt = now
        if (now - quicToldAt < QUIC_EVERY_MS) return
        emit("QUIC за ${seconds(now - quicToldAt)}, считая все приложения: соединений $quicOpened, отказов от ядра $quicRefused")
        quicOpened = 0
        quicRefused = 0
        quicToldAt = 0L
    }

    private fun total(host: String): Total = totals.getOrPut(if (totals.size < MAX_HOSTS || host in totals) host else "остальные") { Total() }

    @Synchronized
    fun summary(): String = totals.entries.sortedByDescending { it.value.opened }.joinToString("\n") { (host, total) ->
        val middle = total.replies.sorted().let { if (it.isEmpty()) null else it[it.size / 2] }
        "$host: соединений ${total.opened}, без ответа ${total.silent}, смен приёма ${total.retried}, получено ${size(total.bytes)}" +
            (middle?.let { ", обычный первый ответ $it мс" } ?: "")
    }

    companion object {
        private const val TAG_MARK = " proxy   : "
        private const val DATA_EVENT = 1
        private const val LONG_MS = 10_000L
        private const val CANCEL_MS = 1_000L
        private const val PAUSE_MS = 1_000L
        private const val QUIC_EVERY_MS = 30_000L
        private const val MAX_HOSTS = 200
        private const val MAX_REPLIES = 500
        private val LONG_AFTER_RECV = Regex("recv: (\\d+)")

        internal fun timeOf(line: String): Long? {
            val dot = line.indexOf('.')
            if (dot <= 0 || dot + 4 > line.length) return null
            val whole = line.substring(0, dot).trim().toLongOrNull() ?: return null
            val part = line.substring(dot + 1, dot + 4).toLongOrNull() ?: return null
            return whole * 1_000 + part
        }

        internal fun number(text: String, name: String): Int? {
            var position = text.indexOf(name)
            if (position < 0) return null
            position += name.length
            val start = position
            while (position < text.length && text[position].isDigit()) position += 1
            return text.substring(start, position).toIntOrNull()
        }

        internal fun size(bytes: Long): String = when {
            bytes < 1_024 -> "$bytes Б"
            bytes < 1_048_576 -> "${bytes / 1_024} КБ"
            else -> String.format(Locale.US, "%.1f МБ", bytes / 1_048_576.0)
        }

        internal fun seconds(ms: Long): String = String.format(Locale.US, "%.1f с", ms / 1_000.0)
    }
}
