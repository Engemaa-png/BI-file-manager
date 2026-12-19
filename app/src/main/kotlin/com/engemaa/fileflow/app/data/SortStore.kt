package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.SortDirection
import com.engemaa.fileflow.core.model.FolderOrder
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.SortSpec
import com.engemaa.fileflow.feature.browser.ports.SortRepository

/**
 * Remembers the chosen sort. One choice for the whole app, because somebody who
 * sorts by date wants date order in every folder; the manual arrangement is the
 * part that is kept per folder.
 */
class SortStore(context: Context) : SortRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun sort(): SortSpec? {
        val field = preferences.getString(KEY_FIELD, null) ?: return null
        val direction = preferences.getString(KEY_DIRECTION, null)
        val sortField = SortField.entries.firstOrNull { it.name == field } ?: return null
        val sortDirection = SortDirection.entries.firstOrNull { it.name == direction }
            ?: SortDirection.ASCENDING
        val folders = FolderOrder.entries
            .firstOrNull { it.name == preferences.getString(KEY_FOLDERS, null) }
            ?: FolderOrder.FOLDERS_FIRST
        return SortSpec(field = sortField, direction = sortDirection, folders = folders)
    }

    override fun save(sort: SortSpec) {
        preferences.edit()
            .putString(KEY_FIELD, sort.field.name)
            .putString(KEY_DIRECTION, sort.direction.name)
            .putString(KEY_FOLDERS, sort.folders.name)
            .apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_sort"
        const val KEY_FIELD = "field"
        const val KEY_DIRECTION = "direction"
        const val KEY_FOLDERS = "folders"
    }
}
