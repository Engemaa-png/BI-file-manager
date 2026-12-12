package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit

/**
 * The browser can search a stored index but does not own it: the app keeps the
 * table and the build, and hands them over through this.
 *
 * Both calls are read-only, so searching can never change what the index holds.
 * [state] says whether there is an index at all and how old it is, which is what
 * the results need in order to say where they came from.
 */
interface IndexBridge {

    /** What the stored index knows about itself; an empty state means there is none. */
    fun state(): IndexState

    /** The entries a query matches, capped at [limit]. */
    fun search(query: IndexQuery, limit: Int = 400): List<IndexEntry>

    /**
     * Drops one entry, for a result that turned out to be gone.
     *
     * This is the only write the browser makes to the index, and it only ever
     * removes: an index that keeps pointing at a file that has gone would offer
     * the same dead result every time.
     */
    fun forget(providerId: String, fileId: String)
}

/**
 * An index row as a search result.
 *
 * The folder line is the row's own path with its name taken off, so a result from
 * the index reads the same way a live scan's result does.
 */
internal fun IndexEntry.asSearchHit(): SearchHit = SearchHit(
    file = StorageFile(
        id = fileId,
        name = name,
        parentId = folderId,
        isDirectory = isDirectory,
        size = sizeBytes,
        modifiedAt = modifiedAt,
        mimeType = null,
        providerId = providerId,
    ),
    folderPath = path.substringBeforeLast('/', ""),
)
