package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.feature.browser.ports.DetailField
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
        val stored = preferences.getStringSet(KEY_FIELDS, null) ?: return DetailSettings()
        val fields = stored.mapNotNull { name ->
            DetailField.entries.firstOrNull { it.name == name }
        }.toSet()
        return if (fields.isEmpty()) DetailSettings() else DetailSettings(fields)
    }

    override fun write(settings: DetailSettings) {
        preferences.edit()
            .putStringSet(KEY_FIELDS, settings.fields.map { it.name }.toSet())
            .apply()
    }

    private companion object {
        const val KEY_FIELDS = "fields"
    }
}
