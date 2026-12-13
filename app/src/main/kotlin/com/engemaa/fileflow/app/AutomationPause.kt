package com.engemaa.fileflow.app

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The stop switch, and the one place runs are let through.
 *
 * Automation that cannot be stopped is not automation a person can trust with a
 * delete. Two things live here:
 *
 * - [AutomationPauseStore] keeps the switch itself. While it is on, nothing runs:
 *   not a rule he presses, not the folder watch, not the periodic check. The
 *   switch is kept in the app's own preferences so it survives the app being
 *   closed, because a pause that a restart clears is not a pause.
 * - [AutomationQueue] is one gate that every run goes through, so two rules never
 *   act on the same files at the same moment. The second run waits for the first
 *   instead of running beside it.
 */
internal class AutomationPauseStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("automation-pause", Context.MODE_PRIVATE)

    fun paused(): Boolean = preferences.getBoolean(KEY_PAUSED, false)

    fun setPaused(paused: Boolean) {
        preferences.edit().putBoolean(KEY_PAUSED, paused).apply()
    }

    private companion object {
        const val KEY_PAUSED = "paused"
    }
}

internal object AutomationQueue {

    /** One run at a time, whichever rule asked and however it was triggered. */
    private val gate = Mutex()

    suspend fun <T> run(block: suspend () -> T): T = gate.withLock { block() }
}
