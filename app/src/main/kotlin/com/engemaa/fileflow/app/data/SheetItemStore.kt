package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.SelectionAction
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

/**
 * Which actions the row above a selection shows.
 *
 * The same shape as the sheet's own list: turning one off hides it, turning it back on is one
 * switch, and copy, cut and delete are never hidden whatever the store says.
 */
class SelectionActionStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("browser-selection", Context.MODE_PRIVATE)

    fun shown(): List<SelectionAction> =
        SelectionAction.shown(SelectionAction.entries.map { it.id }.toSet() - hidden())

    private fun hidden(): Set<String> =
        preferences.getStringSet(KEY_HIDDEN, emptySet())?.toSet().orEmpty()

    fun setShown(action: SelectionAction, shown: Boolean) {
        if (action in SelectionAction.ALWAYS) return
        val now = hidden().toMutableSet()
        if (shown) now.remove(action.id) else now.add(action.id)
        preferences.edit().putStringSet(KEY_HIDDEN, now).apply()
    }

    private companion object {
        const val KEY_HIDDEN = "hidden"
    }
}
