package com.rupleide.netfix.core.debug

import android.content.Context
import com.rupleide.netfix.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicInteger

object Journal {
    private const val FOLDER = "journal"
    private const val WRITE_DELAY_MS = 2_000L
    private const val MAX_WAITING = 10_000
    private val waiting = LinkedBlockingQueue<String>(MAX_WAITING)
    private val skipped = AtomicInteger(0)
    private val signal = Semaphore(0)
    private val writeLock = Any()

    @Volatile
    private var store: JournalStore? = null
    private var writer: Thread? = null
    private var runHeader = ""

    private fun storeFor(context: Context): JournalStore =
        store ?: synchronized(writeLock) {
            store ?: JournalStore(File(context.applicationContext.noBackupFilesDir, FOLDER)).also { store = it }
        }

    @Synchronized
    fun start(context: Context) {
        storeFor(context)
        if (runHeader.isEmpty()) {
            val time = SimpleDateFormat("dd.MM.yyyy HH:mm:ss.SSS", Locale.US).format(Date())
            runHeader = "=== Запуск $time, NetFix ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}), " +
                "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}, " +
                "процесс ${android.os.Process.myPid()} ==="
            add(runHeader)
        }
        if (writer != null) return
        writer = Thread({
            while (true) {
                signal.acquireUninterruptibly()
                try {
                    Thread.sleep(WRITE_DELAY_MS)
                } catch (_: InterruptedException) {
                }
                signal.drainPermits()
                flush()
            }
        }, "netfix-journal").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    fun add(line: String) {
        if (!waiting.offer(line)) skipped.incrementAndGet()
        if (signal.availablePermits() == 0) signal.release()
    }

    fun flush() {
        val target = store ?: return
        synchronized(writeLock) {
            val lines = ArrayList<String>()
            waiting.drainTo(lines)
            val lost = skipped.getAndSet(0)
            if (lost > 0) lines.add("Журнал не успел записать строк: $lost")
            target.append(lines.map(DiagnosticMasker::mask))
        }
    }

    fun previousRuns(context: Context, maxLines: Int): List<String> {
        flush()
        val all = storeFor(context).readAll()
        val header = DiagnosticMasker.mask(runHeader)
        return (if (runHeader.isEmpty()) all else JournalStore.beforeRun(all, header)).takeLast(maxLines)
    }

    fun clear(context: Context) {
        synchronized(writeLock) {
            waiting.clear()
            storeFor(context).clear()
        }
        if (!AppDebugManager.isLoggingEnabled()) runHeader = "" else if (runHeader.isNotEmpty()) add(runHeader)
    }
}
