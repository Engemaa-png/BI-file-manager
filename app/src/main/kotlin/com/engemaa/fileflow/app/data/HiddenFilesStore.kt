package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.list.HiddenFilesRepository

/** Whether he wants the dot files on screen, kept across restarts. */
class HiddenFilesStore(context: Context) : HiddenFilesRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun showHidden(): Boolean = preferences.getBoolean(KEY_SHOW, false)

    override fun save(showHidden: Boolean) {
        preferences.edit().putBoolean(KEY_SHOW, showHidden).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_hidden_files"
        const val KEY_SHOW = "show"
    }
}
