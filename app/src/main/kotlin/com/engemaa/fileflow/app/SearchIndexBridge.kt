package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.feature.browser.IndexBridge

/**
 * Hands the browser the one index the app keeps.
 *
 * The table is created once for the whole app rather than per storage root,
 * because an index is a picture of what the device holds, not of one folder, and
 * a search should not have to know which root it is standing in to read it.
 */
class SearchIndexBridge(private val store: SearchIndexStore) : IndexBridge {

    override fun state(): IndexState = store.state()

    override fun search(query: IndexQuery, limit: Int): List<IndexEntry> =
        store.search(query, limit)

    override fun forget(providerId: String, fileId: String) = store.forget(providerId, fileId)
}
