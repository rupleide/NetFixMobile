package com.rupleide.netfix.core.debug

import android.content.Context
import com.rupleide.netfix.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashLog {
    private const val FILE = "crashes.txt"
    private const val SEPARATOR = "=== Сбой "
    private const val MAX_CRASHES = 3
    private const val MAX_STACK_LINES = 150
    private var installed = false

    private fun file(context: Context) = File(context.applicationContext.noBackupFilesDir, FILE)

    @Synchronized
    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val system = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val stack = android.util.Log.getStackTraceString(error).ifBlank { error.toString() }
                val time = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.US).format(Date())
                val title = "$time, NetFix ${BuildConfig.VERSION_NAME}, поток ${thread.name}"
                val target = file(app)
                target.writeText(add(if (target.isFile) target.readText() else "", title, DiagnosticMasker.mask(stack)))
                AppDebugManager.log("Сбой приложения, поток ${thread.name}: $error")
                Journal.flush()
            } catch (_: Throwable) {
            }
            system?.uncaughtException(thread, error)
        }
    }

    fun read(context: Context): String = file(context).takeIf { it.isFile }?.readText().orEmpty()

    fun clear(context: Context) {
        file(context).delete()
    }

    fun add(saved: String, title: String, stack: String): String {
        val old = saved.split(SEPARATOR).filter { it.isNotBlank() }
        val fresh = "$title ===\n" + stack.trim().lineSequence().take(MAX_STACK_LINES).joinToString("\n") + "\n"
        return (old + fresh).takeLast(MAX_CRASHES).joinToString("") { SEPARATOR + it }
    }
}
