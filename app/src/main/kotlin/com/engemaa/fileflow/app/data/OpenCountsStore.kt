package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.OpensBridge

/**
 * How often each file has been opened, for the search to rank with.
 *
 * A count per file, kept small on purpose: once a file has been opened ten times it has told
 * the ranking everything it can, so the counts are capped and the oldest keys are dropped when
 * the map grows past what is worth keeping.
 */
class OpenCountsStore(context: Context) : OpensBridge {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun count(providerId: String, fileId: String): Int =
        preferences.getInt(key(providerId, fileId), 0)

    override fun record(providerId: String, fileId: String) {
        val key = key(providerId, fileId)
        val now = minOf(preferences.getInt(key, 0) + 1, MOST_THAT_COUNTS)
        val all = preferences.all
        if (all.size >= MOST_KEYS && key !in all) {
            // The least-opened entries go first: a file he opened once and never again is
            // not what he means when he searches today.
            val oldest = all.entries
                .filter { it.value is Int }
                .sortedBy { it.value as Int }
                .take(all.size - MOST_KEYS + 1)
                .map { it.key }
            preferences.edit().apply {
                oldest.forEach { remove(it) }
                putInt(key, now)
            }.apply()
            return
        }
        preferences.edit().putInt(key, now).apply()
    }

    private fun key(providerId: String, fileId: String): String = providerId + "|" + fileId

    private companion object {
        const val PREFERENCES_NAME = "browser-opens"

        /** Past this, more opens say nothing new about what he means. */
        const val MOST_THAT_COUNTS = 10

        /** How many files are remembered at once. */
        const val MOST_KEYS = 2000
    }
}
