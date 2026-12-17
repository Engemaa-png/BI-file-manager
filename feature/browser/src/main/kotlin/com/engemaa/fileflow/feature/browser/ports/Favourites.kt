package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.SortSpec
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.feature.browser.ViewMode

/**
 * A folder or a file the user pinned. Stored with its provider id so a path from one
 * provider is never mistaken for a path from another.
 *
 * A file bookmark also keeps the folder it sits in, because opening it means going where the
 * file is: the app cannot open a file it has not listed, and guessing the folder from the id
 * would be wrong for every provider that does not use paths.
 */
data class Favourite(
    val id: String,
    val name: String,
    val providerId: String,
    /** True when this points at a file rather than a folder. */
    val isFile: Boolean = false,
    /** The folder holding a bookmarked file, so opening it lands somewhere real. */
    val parentId: String? = null,
    /** That folder's name, for the trail and the tab. */
    val parentName: String? = null,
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
    fun setItemIcon(providerId: String, fileId: String, choice: FileIconChoice?)

    /** Sets, or clears with null, the icon for everything with one extension. */
    fun setExtensionIcon(extension: String, choice: FileIconChoice?)
}

/**
 * Where the chosen sort is remembered. Manual order is stored per folder, but
 * the sort itself is one choice for the whole app: somebody who sorts by date
 * wants it by date in every folder.
 */
interface SortRepository {
    fun sort(): SortSpec?

    fun save(sort: SortSpec)
}

/**
 * Remembers where somebody was in each storage root, so opening the app again
 * lands in the folder they left rather than at the top of the device.
 */
interface LastFolderRepository {
    /** The chain of folders from the root down, as id to name. */
    fun last(providerId: String, rootId: String): List<Pair<String, String>>

    fun save(providerId: String, rootId: String, crumbs: List<Pair<String, String>>)
}

/** Where the chosen layout is remembered, so the list does not come back as a grid. */
interface ViewModeRepository {
    fun viewMode(): ViewMode?

    fun save(mode: ViewMode)
}
