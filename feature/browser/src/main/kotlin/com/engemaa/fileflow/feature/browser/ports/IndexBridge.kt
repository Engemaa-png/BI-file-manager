package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.SearchHit

/**
 * The browser can search stored indexes but does not own them: the app keeps the
 * groups, their entries and their builds, and hands them over through this.
 *
 * Searching is read-only, so a search can never change what a group holds. The
 * one write is [forget], for a result that turned out to be gone.
 */
interface IndexBridge {

    /** The named indexes, in the order they were made. */
    fun groups(): List<IndexGroup>

    /** The entries those groups hold that match [query], capped at [limit]. */
    fun search(groupIds: List<String>, query: IndexQuery, limit: Int = 400): List<IndexEntry>

    /**
     * Drops one file everywhere, for a result that turned out to be gone.
     *
     * A group that keeps pointing at a file that has gone would offer the same
     * dead result every time.
     */
    fun forget(providerId: String, fileId: String)
}

/**
 * An index row as a search result.
 *
 * The folder line is the row's own path with its name taken off, so a result from
 * a group reads the same way a live scan's result does.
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
