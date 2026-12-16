package com.engemaa.fileflow.app

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * What the app wrote down when it stopped.
 *
 * A crash that happens before anything is on screen is otherwise invisible: the app closes,
 * the phone offers to send a report to somebody who never sees it, and the only description
 * left is what the person remembers. This keeps the trace in the app's own storage, so the
 * next launch can show it and it can be copied and sent.
 *
 * It is also the honest way to fix a startup crash: instrument once, read the trace, fix the
 * line - rather than guess at what a phone did.
 */
object CrashLog {

    private const val DIRECTORY = "crashes"

    /** How many are kept. One is enough to fix a bug; three covers a bug with two faces. */
    private const val KEEP = 3

    private const val CURRENT = "last-crash.txt"

    /**
     * Records every crash from here on.
     *
     * The handler the app had before is called afterwards, so the system still does whatever
     * it does with a crash. Nothing here may throw: a handler that fails would replace the
     * crash it was meant to explain.
     */
    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { write(app, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The newest trace, or null when the app has not crashed since it was last read. */
    fun read(context: Context): String? {
        val file = File(directory(context), CURRENT)
        if (!file.exists()) return null
        return runCatching { file.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    /** Forgets the trace, so the next launch is the app itself. */
    fun clear(context: Context) {
        runCatching { File(directory(context), CURRENT).delete() }
    }

    /** Writes one crash, keeping the newest few and this one as the one to show. */
    internal fun write(context: Context, thread: Thread, error: Throwable) {
        val dir = directory(context)
        if (!dir.exists()) dir.mkdirs()
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())
        val trace = StringWriter().also { writer ->
            PrintWriter(writer).use { error.printStackTrace(it) }
        }.toString()
        val entry = buildString {
            append(stamp)
            append("  ")
            append(thread.name)
            append('\n')
            append(trace)
            append('\n')
        }
        val dated = File(dir, "crash-" + stamp.replace(" ", "-").replace(":", "") + ".txt")
        runCatching { dated.writeText(entry) }
        runCatching { File(dir, CURRENT).writeText(entry) }
        // Oldest first, so the ones over the limit are the first to go.
        runCatching {
            dir.listFiles()
                ?.filter { it.name.startsWith("crash-") }
                ?.sortedBy { it.name }
                ?.dropLast(KEEP)
                ?.forEach { it.delete() }
        }
    }

    private fun directory(context: Context): File = File(context.filesDir, DIRECTORY)
}
