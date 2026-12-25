package com.rupleide.netfix.core.debug

class ReportCompactor {
    private class Entry(val date: String, val time: String, val message: String, val extra: MutableList<String> = ArrayList()) {
        val stamp: String get() = if (date.isEmpty()) time else "$date $time"
    }

    private class Repeat(var seen: Int = 0, var hidden: Int = 0, var last: String = "") {
        val replies = ArrayList<Int>()
        val speeds = ArrayList<Int>()
    }

    private val commands = LinkedHashMap<String, Int>()

    fun shorten(text: String): String = COMMAND.replace(text) { found ->
        "[С${commands.getOrPut(readable(found.value.trim())) { commands.size + 1 }}]"
    }

    private fun readable(command: String): String =
        SITE_LIST.replace(DNS_PORT.replace(command, "$1…")) { list ->
            val sites = list.value.split(' ')
            "${sites.first()}…(сайтов: ${sites.size})"
        }

    fun commandList(shownIn: CharSequence? = null): List<String> {
        val shown = shownIn?.let { text -> COMMAND_NUMBER.findAll(text).map { it.groupValues[1].toInt() }.toSet() }
        return commands.filterValues { shown == null || it in shown }.map { (command, number) -> "С$number: $command" }
    }

    fun compact(lines: List<String>): List<String> {
        val out = ArrayList<String>()
        val repeats = LinkedHashMap<String, Repeat>()
        val checked = HashMap<String, String>()
        val refused = LinkedHashMap<String, LinkedHashMap<String, LinkedHashSet<String>>>()
        var window = ""
        var lastStamp = ""

        fun refusedText(strategy: String): String? = refused.remove(strategy)?.entries
            ?.joinToString("; ") { (error, hosts) -> "$error: ${hostText(hosts)}" }

        fun closeWindow() {
            refused.keys.toList().forEach { strategy ->
                out += "[$lastStamp] $strategy не открылись: ${refusedText(strategy)}"
            }
            repeats.forEach { (sample, repeat) ->
                if (repeat.hidden > 0) {
                    out += "[${repeat.last}] ↳ ещё ${repeat.hidden} таких: $sample" +
                        range(repeat.replies, "первый ответ", "мс") + range(repeat.speeds, "скорость", "КБ/с")
                }
            }
            repeats.clear()
        }

        entries(lines).forEach { entry ->
            if (entry.message.startsWith(RUN_MARK)) {
                closeWindow()
                checked.clear()
                window = ""
                out += entry.message
                return@forEach
            }
            val current = "${entry.date} ${entry.time.take(2)}:${(entry.time.substring(3, 5).toIntOrNull() ?: 0) / WINDOW_MINUTES}"
            if (current != window) {
                closeWindow()
                window = current
            }
            lastStamp = entry.stamp
            if (isRoutine(entry.message)) return@forEach
            val message = shorten(entry.message)
            SCAN_ERROR.find(message)?.let { found ->
                val (host, error, strategy) = found.destructured
                refused.getOrPut(strategy) { LinkedHashMap() }.getOrPut(error) { LinkedHashSet() } += host
                return@forEach
            }
            SCAN_START.find(message)?.let { found ->
                checked[found.groupValues[1]] = found.groupValues[2]
                return@forEach
            }
            SCAN_RESULT.find(message)?.let { found ->
                val strategy = checked.remove(found.groupValues[1])
                out += "[${entry.stamp}] Способ №${found.groupValues[1]}${strategy?.let { " $it" }.orEmpty()}: ${found.groupValues[2]}" +
                    strategy?.let(::refusedText)?.let { ", не открылись: $it" }.orEmpty()
                return@forEach
            }
            if (alwaysKept.none { message.startsWith(it) || message.contains(": $it") }) {
                val repeat = repeats.getOrPut(template(message)) { Repeat() }
                repeat.seen += 1
                if (repeat.seen > limitFor(message)) {
                    repeat.hidden += 1
                    repeat.last = entry.stamp
                    REPLY.find(message)?.groupValues?.get(1)?.toIntOrNull()?.let(repeat.replies::add)
                    SPEED.find(message)?.groupValues?.get(1)?.toIntOrNull()?.let(repeat.speeds::add)
                    return@forEach
                }
            }
            out += "[${entry.stamp}] $message"
            entry.extra.take(MAX_EXTRA_LINES).forEach { out += shorten(it) }
            if (entry.extra.size > MAX_EXTRA_LINES) out += "    … ещё строк: ${entry.extra.size - MAX_EXTRA_LINES}"
        }
        closeWindow()
        return out
    }

    fun frequent(lines: List<String>, isError: (String) -> Boolean, limit: Int): List<String> {
        class Group(var count: Int, var last: Entry)

        val groups = LinkedHashMap<String, Group>()
        entries(lines).filter { isError(it.message) && !SCAN_ERROR.containsMatchIn(it.message) }.forEach { entry ->
            val group = groups.getOrPut(template(COMMAND.replace(entry.message, "[С]"))) { Group(0, entry) }
            group.count += 1
            group.last = entry
        }
        val shown = groups.values.sortedByDescending { it.count }.take(limit)
        return shown.map { "${it.count} раз, последний в ${it.last.stamp}: ${shorten(it.last.message)}" } +
            listOfNotNull((groups.size - shown.size).takeIf { it > 0 }?.let { "И ещё разных ошибок: $it" })
    }

    private fun hostText(hosts: Set<String>): String {
        val (video, sites) = hosts.partition { VIDEO_NODE.matches(it) && NODE_NUMBER.containsMatchIn(it) }
        val more = video.size - MAX_NODES
        return (sites + video.take(MAX_NODES) + listOfNotNull(more.takeIf { it > 0 }?.let { "ещё серверов видео: $it" })).joinToString()
    }

    private fun entries(lines: List<String>): List<Entry> {
        val result = ArrayList<Entry>()
        lines.asSequence().flatMap { it.lineSequence() }.forEach { line ->
            val found = STAMP.find(line)
            when {
                found != null -> result += Entry(found.groupValues[1], found.groupValues[2], line.substring(found.range.last + 1))
                line.startsWith(RUN_MARK) -> result += Entry("", "", line)
                line.isNotBlank() -> result.lastOrNull()?.extra?.add(line)
            }
        }
        return result.map { entry ->
            if (!entry.message.contains(SCAN_ERROR_MARK) || entry.message.contains(STRATEGY_MARK)) entry
            else Entry(entry.date, entry.time, (listOf(entry.message) + entry.extra).joinToString(" "))
        }
    }

    private fun isRoutine(message: String): Boolean = when {
        message.contains("Ядро «проверка способов» запускается") -> true
        message.contains("Ядро «проверка способов» завершилось: код 0,") -> true
        message.startsWith(AppDebugManager.CORE_PROBLEM_MARK) -> false
        message.startsWith(AppDebugManager.CORE_LOG_PREFIX) -> ROUTINE_TELEGRAM.containsMatchIn(message)
        else -> false
    }

    private fun limitFor(message: String): Int = when {
        message.startsWith(AppDebugManager.CORE_PROBLEM_MARK) -> 2
        message.startsWith(AppDebugManager.CORE_LOG_PREFIX) || onceInWindow.any(message::contains) -> 1
        RECEIVED.containsMatchIn(message) -> 1
        else -> 2
    }

    private fun template(message: String): String {
        RECEIVED.find(message)?.let { found ->
            val host = VIDEO_NODE.replace(found.groupValues[1], "сервер видео")
            return "${YoutubeTrace.PREFIX} $host: получено ${if (found.groupValues[2] == "Б") "меньше 1 КБ" else "больше 1 КБ"}"
        }
        val nodes = VIDEO_NODE.replace(DESCRIPTOR.replace(message, ""), "сервер видео")
        val hosts = if (message.startsWith(AppDebugManager.CORE_LOG_PREFIX)) ANY_HOST.replace(nodes, "сайт") else nodes
        return NUMBER.replace(hosts, "N").take(MAX_TEMPLATE)
    }

    private fun range(values: List<Int>, name: String, unit: String): String = when {
        values.isEmpty() -> ""
        values.min() == values.max() -> ", $name ${values.min()} $unit"
        else -> ", $name ${values.min()}–${values.max()} $unit"
    }

    companion object {
        private const val RUN_MARK = "=== "
        private const val WINDOW_MINUTES = 5
        private const val MAX_EXTRA_LINES = 12
        private const val MAX_TEMPLATE = 110
        private const val MAX_NODES = 2
        private const val SCAN_ERROR_MARK = "[SCANNER] [ERROR]"
        private const val STRATEGY_MARK = " | Strategy: "
        private val DNS_PORT = Regex("(--dns-to [\\w.]+:)\\d+")
        private val SITE_LIST = Regex(":[\\w.-]+(?: [\\w-]+(?:\\.[\\w-]+)+){4,}")
        private val NODE_NUMBER = Regex("^rr?\\d")
        private val DESCRIPTOR = Regex(" \\(fd=\\d+\\)")
        private val RECEIVED = Regex("^YouTube: ([\\w.-]+): [\\d.]+ (Б|КБ|МБ) за ")
        private val onceInWindow = listOf(
            "Статистика ядра TG", "Питание", "Экран включён: ", "Экран выключен: ", "YouTube: QUIC за ", "YouTube: DNS ",
            "за работу ядра приём", "долгое соединение, данные идут"
        )
        private val STAMP = Regex("^\\[(?:(\\d\\d\\.\\d\\d) )?(\\d\\d:\\d\\d:\\d\\d)\\.\\d{3}\\] ")
        private val COMMAND = Regex("(?<=[\\s\"])-[A-Za-z][^\"\\n«»А-яЁё]{10,}?(?=\"|\\s*$)")
        private val COMMAND_NUMBER = Regex("\\[С(\\d+)\\]")
        private val SCAN_ERROR = Regex("\\[SCANNER\\] \\[ERROR\\] Host: (\\S+) \\| Error: (\\S+) \\|.*\\| Strategy: (.+)$")
        private val SCAN_START = Regex("Быстрая проверка стратегии №(\\d+): \"?(\\[С\\d+\\])")
        private val SCAN_RESULT = Regex("Быстрый результат стратегии №(\\d+): (.+)$")
        private val REPLY = Regex("первый (?:ответ|байт) (\\d+) мс")
        private val SPEED = Regex("(\\d+) КБ/с")
        private val VIDEO_NODE = Regex("[\\w-]+(?:\\.[\\w-]+)*\\.googlevideo\\.com")
        private val ANY_HOST = Regex("\\b(?:[\\w-]+\\.)+[a-z]{2,}\\b")
        private val NUMBER = Regex("0x[0-9a-f]+|\\d+(?:\\.\\d+)*")
        private val ROUTINE_TELEGRAM = Regex(
            "CF try |CF ok |CF fallback |акт:\\d|Telegram подключился к прокси|рукопожатие пришло через \\d{1,3} мс|" +
                "только через Cloudflare|подключен через CF|Cloudflare из пула|\\(raw -?\\d+\\)"
        )
        private val alwaysKept = listOf(
            "Настройка ", "Настройки ", "Сеть по умолчанию", "Подключение: ", "Прошлый раз NetFix", "Проверка способа: ",
            "Итог стратегии №", "Видеопоток стратегии №", "Полная проверка стратегии №"
        )
    }
}
