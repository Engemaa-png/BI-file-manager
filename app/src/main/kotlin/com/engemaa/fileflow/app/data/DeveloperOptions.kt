package com.engemaa.fileflow.app.data

import android.content.Context

/**
 * Whether the diagnostics drawer is open on this phone.
 *
 * It is not a preference and not a feature: three taps on the version number in Settings open a
 * few lines a tester needs and nobody else does, and it stays open once it has been opened so a
 * second visit does not need the taps again. Nothing here changes what the app does.
 */
object DeveloperOptions {

    private const val FILE = "developer-options"
    private const val KEY = "unlocked"

    /** How many taps on the version number open it. */
    const val TAPS = 3

    fun unlocked(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .getBoolean(KEY, false)
    }.getOrDefault(false)

    fun unlock(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY, true)
                .apply()
        }
    }

    /** Closes it again, which is what a test does so one run does not open it for the next. */
    fun lock(context: Context) {
        runCatching {
            context.applicationContext
                .getSharedPreferences(FILE, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY)
                .apply()
        }
    }
}
