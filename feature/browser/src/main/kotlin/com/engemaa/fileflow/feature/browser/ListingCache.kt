package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.StorageFile

/** What one folder looked like when it was last read, and when that was. */
data class CachedListing(val files: List<StorageFile>, val readAt: Long)

/**
 * The last reading of a folder, kept so it can be shown while a fresh one is read.
 *
 * A server can take seconds to answer, and showing nothing for those seconds is
 * worse than showing what was there a minute ago, as long as the screen says that
 * is what it is doing. Nothing here decides what is old: the browser asks for a
 * snapshot and labels it with the time it was read.
 */
interface ListingCache {
    fun read(providerId: String, folderId: String): CachedListing?
    fun write(providerId: String, folderId: String, files: List<StorageFile>)
    fun forget(providerId: String, folderId: String)
}

/** How a snapshot is described on screen, in words rather than a timestamp. */
object ListingAge {

    fun of(readAt: Long, now: Long): String {
        val seconds = ((now - readAt) / 1000L).coerceAtLeast(0L)
        return when {
            seconds < 45 -> "a moment ago"
            seconds < 90 -> "a minute ago"
            seconds < 3600 -> (seconds / 60L).toString() + " minutes ago"
            seconds < 7200 -> "an hour ago"
            seconds < 86_400 -> (seconds / 3600L).toString() + " hours ago"
            else -> (seconds / 86_400L).toString() + " days ago"
        }
    }

    /** The line above the list, saying what is on screen and what is happening. */
    fun notice(readAt: Long, now: Long, reading: Boolean, failed: Boolean): String {
        val whenItWas = "read " + of(readAt, now)
        return when {
            failed -> "This is what the folder held when it was " + whenItWas +
                ". It could not be read again just now."
            reading -> "Showing what was " + whenItWas + ". Reading the folder again."
            else -> "Showing what was " + whenItWas + "."
        }
    }
}
