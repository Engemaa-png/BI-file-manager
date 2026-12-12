package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry

/**
 * Where collections live. A collection is a set of references, so creating one
 * never moves or copies a file.
 */
interface CollectionRepository {
    fun all(): List<Collection>

    fun create(name: String): Collection

    fun delete(id: String)

    fun addEntry(collectionId: String, entry: CollectionEntry)

    fun removeEntry(collectionId: String, providerId: String, fileId: String)
}
