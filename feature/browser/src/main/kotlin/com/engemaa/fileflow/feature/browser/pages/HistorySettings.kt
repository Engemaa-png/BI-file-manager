package com.engemaa.fileflow.feature.browser.pages

import com.engemaa.fileflow.core.model.OperationLogRules

/**
 * What the history keeps, and whether it keeps anything.
 *
 * The history is a record of what the app did, so how long it remembers is his choice: a
 * short list is easier to read, a long one still has last week's move in it.
 */
interface HistorySettingsRepository {
    fun keep(): Int

    fun saveKeep(keep: Int)

    fun recording(): Boolean

    fun saveRecording(recording: Boolean)
}

/** The size to use, kept to one of the choices so a stored odd number cannot grow the list. */
fun keptCount(stored: Int): Int =
    if (stored in OperationLogRules.KEEP_CHOICES) stored else OperationLogRules.MAX_ENTRIES
