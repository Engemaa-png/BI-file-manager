package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.LastFolderRepository

/**
 * Remembers where the app was left in each storage root.
 *
 * The chain is stored as id and name pairs, so the breadcrumbs can be rebuilt
 * without asking the provider about every folder on the way down, and a folder
 * that has gone is detected by trying to open it rather than by trusting what was
 * written last time.
 */
class LastFolderStore(context: Context) : LastFolderRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun last(providerId: String, rootId: String): List<Pair<String, String>> {
        val raw = preferences.getString(key(providerId, rootId), null) ?: return emptyList()
        if (raw.isEmpty()) return emptyList()
        return raw.split(ENTRY_SEPARATOR).mapNotNull { entry ->
            val parts = entry.split(FIELD_SEPARATOR)
            if (parts.size < 2) null else parts[0] to parts[1]
        }
    }

    override fun save(providerId: String, rootId: String, crumbs: List<Pair<String, String>>) {
        val value = crumbs.joinToString(ENTRY_SEPARATOR) { (id, name) ->
            id + FIELD_SEPARATOR + name
        }
        preferences.edit().putString(key(providerId, rootId), value).apply()
    }

    private fun key(providerId: String, rootId: String): String = providerId + "|" + rootId

    private companion object {
        const val PREFERENCES_NAME = "catfe_last_folder"
        const val ENTRY_SEPARATOR = "\u0001"
        const val FIELD_SEPARATOR = "\u0002"
    }
}
