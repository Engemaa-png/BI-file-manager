package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.feature.browser.search.SavedSearch

/**
 * The searches he asked to keep.
 *
 * The app owns the storage, so the browser asks for the list and hands back the list it wants
 * kept: one place decides what a saved search is, and the screen only draws what it is given.
 */
interface SavedSearchBridge {

    fun all(): List<SavedSearch>

    /** Saves one under a name, and hands back the whole list as it now stands. */
    fun add(name: String, query: String): List<SavedSearch>

    fun remove(id: String): List<SavedSearch>
}
