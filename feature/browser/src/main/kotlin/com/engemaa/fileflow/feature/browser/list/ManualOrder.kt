package com.engemaa.fileflow.feature.browser.list

/**
 * The order the user arranged by hand, kept per folder and per provider.
 *
 * This is stored on its own and never touched by changing the active sort, so
 * a manual arrangement survives switching to name or date and back.
 */
interface ManualOrderRepository {

    /** Saved order for this folder, or an empty list when none was arranged yet. */
    fun order(providerId: String, folderId: String): List<String>

    fun saveOrder(providerId: String, folderId: String, orderedIds: List<String>)
}
