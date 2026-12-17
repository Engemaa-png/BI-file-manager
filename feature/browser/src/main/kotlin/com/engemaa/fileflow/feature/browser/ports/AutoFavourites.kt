package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.StorageFile

/**
 * The folders the device already has, offered as favourites.
 *
 * Downloads, DCIM, Pictures and the rest are where people actually go, and making
 * him pin them by hand is work the app can do for him. They are rows in the side
 * sheet like his own favourites, and removing one sticks: a folder that came back
 * every launch after he removed it would be a nag rather than a convenience.
 */
interface AutoFavouriteRepository {

    /** The keys of the automatic favourites he removed. */
    fun removed(): Set<String>

    /** Remembers that one automatic favourite is not wanted. */
    fun remove(key: String)
}

/** The rules for which automatic favourites are shown, and under what key. */
object AutoFavourites {

    /** What one folder is remembered by: its place and its id, so two storages cannot clash. */
    fun key(file: StorageFile): String = file.providerId + "|" + file.id

    /**
     * The automatic favourites still worth showing.
     *
     * One he removed stays gone. One he pinned himself is left to his own list, so
     * the sheet never shows the same folder twice under two headings.
     */
    fun visible(
        deviceFolders: List<StorageFile>,
        pinned: List<Favourite>,
        removed: Set<String>,
    ): List<StorageFile> {
        val pinnedIds = pinned.map { it.providerId + "|" + it.id }.toSet()
        return deviceFolders.filter { file ->
            val key = key(file)
            key !in removed && key !in pinnedIds
        }
    }
}
