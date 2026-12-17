package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.SheetItem

/**
 * Which lines the side sheet offers.
 *
 * The same shape as the tools' own choice: nothing is deleted, a hidden line is one switch away
 * from coming back, and the lines that are the way out of the app are not on the list at all.
 */
class SheetItemStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("browser-sheet", Context.MODE_PRIVATE)

    /** The items to show, in the sheet's own order. */
    fun shown(): List<SheetItem> = SheetItem.shown(SheetItem.entries.map { it.id }.toSet() - hidden())

    private fun hidden(): Set<String> =
        preferences.getStringSet(KEY_HIDDEN, emptySet())?.toSet().orEmpty()

    fun setShown(item: SheetItem, shown: Boolean) {
        val now = hidden().toMutableSet()
        if (shown) now.remove(item.id) else now.add(item.id)
        preferences.edit().putStringSet(KEY_HIDDEN, now).apply()
    }

    fun isShown(item: SheetItem): Boolean = item.id !in hidden()

    private companion object {
        const val KEY_HIDDEN = "hidden"
    }
}
