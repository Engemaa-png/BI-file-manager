package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.FileIconKey
import com.engemaa.fileflow.core.model.IconOverrides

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

/**
 * Where chosen icons live. The browser asks for the whole set and hands it to
 * the list, so nothing here has to know how the choices are stored.
 */
interface IconRepository {
    fun overrides(): IconOverrides

    /** Sets, or clears with null, the icon for one file or folder. */
    fun setItemIcon(providerId: String, fileId: String, key: FileIconKey?)

    /** Sets, or clears with null, the icon for everything with one extension. */
    fun setExtensionIcon(extension: String, key: FileIconKey?)
}
