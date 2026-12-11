package com.engemaa.fileflow.app

import android.content.Context
import com.engemaa.fileflow.feature.browser.Favourite
import com.engemaa.fileflow.feature.browser.FavouritesRepository

/**
 * Favourites kept in the app's own preferences.
 *
 * Each entry is stored as id|name|providerId in a string set. The provider id
 * travels with the entry so a favourite from folder access is never opened
 * with the filesystem provider, or the other way round.
 */
class FavouritesStore(context: Context) : FavouritesRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun all(): List<Favourite> = stored()
        .mapNotNull { entry ->
            val parts = entry.split(SEPARATOR)
            if (parts.size < 3) {
                null
            } else {
                Favourite(id = parts[0], name = parts[1], providerId = parts[2])
            }
        }
        .sortedBy { it.name.lowercase() }

    override fun add(favourite: Favourite) {
        val entries = stored().filterNot { it.startsWith(favourite.id + SEPARATOR) }.toMutableSet()
        entries += favourite.id + SEPARATOR + favourite.name + SEPARATOR + favourite.providerId
        preferences.edit().putStringSet(KEY_FAVOURITES, entries).apply()
    }

    override fun remove(id: String) {
        val entries = stored().filterNot { it.startsWith(id + SEPARATOR) }.toSet()
        preferences.edit().putStringSet(KEY_FAVOURITES, entries).apply()
    }

    private fun stored(): Set<String> =
        preferences.getStringSet(KEY_FAVOURITES, emptySet())?.toSet() ?: emptySet()

    private companion object {
        const val PREFERENCES_NAME = "catfe_favourites"
        const val KEY_FAVOURITES = "favourites"
        const val SEPARATOR = "|"
    }
}
