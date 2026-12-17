package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.pages.BrowserTool

/**
 * Which tools the Tools page offers.
 *
 * A tool he never uses is a row he has to read past every time, so the choice is his and it
 * is kept. Nothing is deleted: a hidden tool is one line in Settings away from coming back,
 * and the last one cannot be hidden - a Tools page with nothing on it is not a tool page.
 */
class ToolVisibilityStore(context: Context) {

    private var preferences = context.applicationContext
        .getSharedPreferences("browser-tools", Context.MODE_PRIVATE)

    /** A store over another preferences name, so tests never share one choice. */
    internal constructor(context: Context, preferencesName: String) : this(context) {
        preferences = context.applicationContext
            .getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
    }

    /** The tools to show, in the list's own order. */
    fun shown(): List<BrowserTool> {
        val hidden = hidden()
        return BrowserTool.shown(BrowserTool.entries.map { it.id }.toSet() - hidden)
    }

    private fun hidden(): Set<String> =
        preferences.getStringSet(KEY_HIDDEN, emptySet())?.toSet().orEmpty()

    /** Shows or hides one tool, refusing to hide the last one that is left. */
    fun setShown(tool: BrowserTool, shown: Boolean): Boolean {
        val now = hidden().toMutableSet()
        if (shown) {
            now.remove(tool.id)
        } else {
            val left = BrowserTool.entries.count { it.id !in now && it != tool }
            if (left == 0) return false
            now.add(tool.id)
        }
        preferences.edit().putStringSet(KEY_HIDDEN, now).apply()
        return true
    }

    fun isShown(tool: BrowserTool): Boolean = tool.id !in hidden()

    private companion object {
        const val KEY_HIDDEN = "hidden"
    }
}
