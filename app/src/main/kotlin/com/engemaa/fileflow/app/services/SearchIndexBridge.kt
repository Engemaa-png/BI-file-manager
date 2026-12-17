package com.engemaa.fileflow.app.services

import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.feature.browser.ports.IndexBridge
import com.engemaa.fileflow.app.data.SearchIndexStore

/**
 * Hands the browser the indexes the app keeps.
 *
 * They live once for the whole app rather than per storage root, because an index
 * is a picture of what the device holds, not of one folder, and a search should
 * not have to know which root it is standing in to read it.
 */
class SearchIndexBridge(private val store: SearchIndexStore) : IndexBridge {

    override fun groups(): List<IndexGroup> = store.groups()

    override fun search(groupIds: List<String>, query: IndexQuery, limit: Int): List<IndexEntry> =
        store.search(groupIds, query, limit)

    override fun forget(providerId: String, fileId: String) = store.forget(providerId, fileId)
}
