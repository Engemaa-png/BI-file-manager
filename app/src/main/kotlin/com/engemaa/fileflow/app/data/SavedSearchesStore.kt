package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.SavedSearchBridge
import com.engemaa.fileflow.feature.browser.search.SavedSearch
import com.engemaa.fileflow.feature.browser.search.SavedSearches
import java.util.UUID

/**
 * The saved searches, in the app's own storage.
 *
 * They are one string in one preference, written by the codec in the browser module, so what
 * is stored and what the screen reads are the same shape and neither can drift.
 */
class SavedSearchesStore(context: Context) : SavedSearchBridge {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun all(): List<SavedSearch> = SavedSearches.decode(preferences.getString(KEY, null))

    override fun add(name: String, query: String): List<SavedSearch> {
        val cleanName = name.trim()
        val cleanQuery = query.trim()
        if (cleanName.isEmpty() || cleanQuery.isEmpty()) return all()
        // Saving the same question twice would put two rows that answer the same thing; the
        // name he just chose is the newer one, so it replaces the old.
        val added = all().filterNot { it.query == cleanQuery } + SavedSearch(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            query = cleanQuery,
        )
        write(added)
        return added.take(SavedSearches.MOST)
    }

    override fun remove(id: String): List<SavedSearch> {
        val kept = all().filterNot { it.id == id }
        write(kept)
        return kept
    }

    private fun write(searches: List<SavedSearch>) {
        preferences.edit()
            .putString(KEY, SavedSearches.encode(searches.take(SavedSearches.MOST)))
            .apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "saved-searches"
        const val KEY = "list"
    }
}
