package com.engemaa.fileflow.app.data

import com.engemaa.fileflow.feature.browser.ports.Favourite

/**
 * One favourite as the single line of text the app keeps in its preferences.
 *
 * The format grew: it began as three fields, a folder, and now carries whether the entry is a
 * file and, when it is, the folder that holds it. An entry written by an older build has to
 * keep working, because a favourite is something he chose and an app that forgets his choices
 * when it updates is worse than one that never offered them.
 */
internal object FavouriteEntry {

    private const val SEPARATOR = "|"
    private const val FILE = "file"
    private const val FOLDER = "folder"

    fun encode(favourite: Favourite): String = listOf(
        favourite.id,
        favourite.name,
        favourite.providerId,
        if (favourite.isFile) FILE else FOLDER,
        favourite.parentId.orEmpty(),
        favourite.parentName.orEmpty(),
    ).joinToString(SEPARATOR)

    /** The favourite a line describes, or null when the line is not one this app wrote. */
    fun decode(entry: String): Favourite? {
        val parts = entry.split(SEPARATOR)
        if (parts.size < 3) return null
        return Favourite(
            id = parts[0],
            name = parts[1],
            providerId = parts[2],
            // Three fields means an entry from before files could be bookmarked: a folder.
            isFile = parts.size > 3 && parts[3] == FILE,
            parentId = parts.getOrNull(4)?.takeIf { it.isNotEmpty() },
            parentName = parts.getOrNull(5)?.takeIf { it.isNotEmpty() },
        )
    }
}
