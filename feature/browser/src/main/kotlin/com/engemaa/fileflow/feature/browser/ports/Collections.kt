package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry

/**
 * Where collections live. A collection is a set of references, so creating one
 * never moves or copies a file.
 */
interface CollectionRepository {
    fun all(): List<Collection>

    fun create(name: String): Collection

    /**
     * Sets the folder a collection creates things in, or clears it with null.
     *
     * Kept on the collection rather than passed at creation only, so a collection made
     * before this existed can be given one later.
     */
    fun setDestination(collectionId: String, folderId: String?, folderName: String?)

    fun delete(id: String)

    fun addEntry(collectionId: String, entry: CollectionEntry)

    fun removeEntry(collectionId: String, providerId: String, fileId: String)

    /**
     * Points every collection that held a file at where it is now.
     *
     * Called after a move or a rename, because a pointer that keeps the old id
     * would look like a file that has gone.
     */
    fun followFile(providerId: String, fileId: String, newFileId: String, newName: String)
}
