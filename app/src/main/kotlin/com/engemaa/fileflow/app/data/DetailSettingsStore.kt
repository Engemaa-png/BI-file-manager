package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.DetailField
import com.engemaa.fileflow.feature.browser.ports.FolderContents
import com.engemaa.fileflow.feature.browser.ports.DetailSettings
import com.engemaa.fileflow.feature.browser.ports.DetailSettingsRepository

/**
 * Which small details appear under a file name, kept in the app's own preferences.
 *
 * The size and the date are on until he says otherwise, because that is what the
 * row said before he could choose.
 */
class DetailSettingsStore(context: Context) : DetailSettingsRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences("row-details", Context.MODE_PRIVATE)

    override fun read(): DetailSettings {
        val stored = preferences.getStringSet(KEY_FIELDS, null) ?: return readContents()
        val fields = stored.mapNotNull { name ->
            DetailField.entries.firstOrNull { it.name == name }
        }.toSet()
        return readContents().let { if (fields.isEmpty()) it else it.copy(fields = fields) }
    }

    override fun write(settings: DetailSettings) {
        preferences.edit()
            .putStringSet(KEY_FIELDS, settings.fields.map { it.name }.toSet())
            .putString(KEY_CONTENTS, settings.folderContents.name)
            .apply()
    }

    /** What a folder row says about what is inside it, on its own key. */
    private fun readContents(): DetailSettings {
        val stored = preferences.getString(KEY_CONTENTS, null)
        val contents = FolderContents.entries.firstOrNull { it.name == stored }
            ?: FolderContents.FOLDERS
        return DetailSettings(folderContents = contents)
    }

    private companion object {
        const val KEY_FIELDS = "fields"
        const val KEY_CONTENTS = "folderContents"
    }
}
