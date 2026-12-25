package com.rupleide.netfix.core.debug

import java.io.File
import java.io.IOException

class JournalStore(
    private val dir: File,
    private val maxFileBytes: Long = 1_000_000L,
    private val maxFiles: Int = 8
) {
    private val lock = Any()

    private fun files(): List<File> =
        dir.listFiles().orEmpty()
            .filter { numberOf(it) != null }
            .sortedBy { numberOf(it) }

    private fun numberOf(file: File): Int? =
        file.name.takeIf { it.startsWith(PREFIX) && it.endsWith(SUFFIX) }
            ?.removePrefix(PREFIX)?.removeSuffix(SUFFIX)?.toIntOrNull()

    fun append(lines: List<String>): Boolean = synchronized(lock) {
        if (lines.isEmpty()) return true
        try {
            dir.mkdirs()
            val last = files().lastOrNull()
            val target = when {
                last == null -> fileFor(1)
                last.length() >= maxFileBytes -> fileFor((numberOf(last) ?: 0) + 1)
                else -> last
            }
            target.appendText(lines.joinToString("\n", postfix = "\n"))
            files().dropLast(maxFiles).forEach { it.delete() }
            true
        } catch (_: IOException) {
            false
        }
    }

    fun readAll(): List<String> = synchronized(lock) {
        files().flatMap { file ->
            try {
                file.readLines()
            } catch (_: IOException) {
                emptyList()
            }
        }
    }

    fun clear() = synchronized(lock) { files().forEach { it.delete() } }

    private fun fileFor(number: Int) = File(dir, "$PREFIX$number$SUFFIX")

    companion object {
        private const val PREFIX = "journal-"
        private const val SUFFIX = ".txt"

        fun beforeRun(lines: List<String>, runHeader: String): List<String> {
            val start = lines.lastIndexOf(runHeader)
            return if (start >= 0) lines.subList(0, start) else lines
        }
    }
}
