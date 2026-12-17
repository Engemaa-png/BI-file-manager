package com.engemaa.fileflow.feature.browser.list

import com.engemaa.fileflow.core.model.StorageFile

/**
 * Whether the browser shows the files whose names begin with a dot.
 *
 * A dot file is one the system and other apps keep out of sight: settings, caches, the
 * leftovers of a deleted app. They are in the folder either way, so hiding them is a
 * choice about what is on screen, not about what is there, and it is remembered.
 */
interface HiddenFilesRepository {
    fun showHidden(): Boolean

    fun save(showHidden: Boolean)
}

/** A name the system keeps out of sight: it starts with a dot, and it is not a folder link. */
internal fun isHiddenName(name: String): Boolean =
    name.length > 1 && name.startsWith(".") && name != "." && name != ".."

/**
 * The files that belong on screen.
 *
 * Filtering here, where the list is built, keeps everything that reads the list in step:
 * the count, the selection, select-all and "everything showing" all see the same files he
 * does, rather than a longer list he cannot see the end of.
 */
internal fun visibleFiles(files: List<StorageFile>, showHidden: Boolean): List<StorageFile> =
    if (showHidden) files else files.filterNot { isHiddenName(it.name) }
