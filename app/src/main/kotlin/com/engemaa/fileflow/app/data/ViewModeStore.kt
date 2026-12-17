package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ViewMode
import com.engemaa.fileflow.feature.browser.ports.ViewModeRepository

/** Remembers whether the list or the grid was last used. */
class ViewModeStore(context: Context) : ViewModeRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun viewMode(): ViewMode? {
        val stored = preferences.getString(KEY_MODE, null) ?: return null
        return ViewMode.entries.firstOrNull { it.name == stored }
    }

    override fun save(mode: ViewMode) {
        preferences.edit().putString(KEY_MODE, mode.name).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_view_mode"
        const val KEY_MODE = "mode"
    }
}
