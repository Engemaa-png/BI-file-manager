package com.engemaa.fileflow.app.screens

import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.engemaa.fileflow.app.screens.describe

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
            append(describe(context))
            append('\n')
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

    /**
     * What the app was when it stopped: the build, the phone, and the language it was
     * carrying.
     *
     * A stack trace alone does not say which of those mattered. This is the part that makes
     * a crash on somebody else's phone something that can be acted on, especially when the
     * language is the thing that changed.
     */
    internal fun describe(context: Context): String = buildString {
        append("Catfe ")
        append(runCatching {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val code = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            info.versionName + " (" + code + ")"
        }.getOrDefault("unknown"))
        append("\nAndroid ")
        append(android.os.Build.VERSION.RELEASE)
        append(" (API ")
        append(android.os.Build.VERSION.SDK_INT)
        append("), ")
        append(android.os.Build.MANUFACTURER)
        append(' ')
        append(android.os.Build.MODEL)
        append('\n')
        append(languageState(context))
    }

    /** The language the app was carrying: what it was set to, and whether it was proving it. */
    private fun languageState(context: Context): String = runCatching {
        val preferences =
            context.applicationContext.getSharedPreferences("catfe_language", Context.MODE_PRIVATE)
        val chosen = preferences.getString("language", null) ?: "SYSTEM"
        val pending = preferences.getString("language_pending", null) ?: "none"
        val phone = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val manager = context.getSystemService(android.app.LocaleManager::class.java)
            manager?.applicationLocales?.toLanguageTags().orEmpty().ifEmpty { "none" }
        } else {
            "none (below Android 13)"
        }
        "language: chosen=" + chosen + " pending=" + pending + " phone=" + phone
    }.getOrDefault("language: unknown")

    private fun directory(context: Context): File = File(context.filesDir, DIRECTORY)
}
