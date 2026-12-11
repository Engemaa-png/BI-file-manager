package com.engemaa.fileflow.feature.browser

/**
 * A folder the user pinned. Stored with its provider id so a path from one
 * provider is never mistaken for a path from another.
 */
data class Favourite(
    val id: String,
    val name: String,
    val providerId: String,
)

/**
 * Where favourites live. The browser does not care how they are stored; the
 * app supplies an implementation backed by its own preferences.
 */
interface FavouritesRepository {
    fun all(): List<Favourite>

    fun add(favourite: Favourite)

    fun remove(id: String)
}
