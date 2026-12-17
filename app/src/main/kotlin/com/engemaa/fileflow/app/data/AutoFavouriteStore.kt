package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.AutoFavouriteRepository

/**
 * Which automatic favourites he removed.
 *
 * A set of keys in the app's own preferences, because it is a decision about a
 * row, not a record of anything: the folders themselves stay on the device.
 */
class AutoFavouriteStore(context: Context) : AutoFavouriteRepository {

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    override fun removed(): Set<String> =
        preferences.getStringSet(KEY_REMOVED, emptySet())?.toSet() ?: emptySet()

    override fun remove(key: String) {
        val next = removed() + key
        preferences.edit().putStringSet(KEY_REMOVED, next).apply()
    }

    private companion object {
        const val PREFERENCES = "auto-favourites"
        const val KEY_REMOVED = "removed"
    }
}
