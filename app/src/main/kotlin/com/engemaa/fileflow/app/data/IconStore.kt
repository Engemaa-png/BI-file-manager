package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.IconRules
import com.engemaa.fileflow.feature.browser.ports.IconRepository
import org.json.JSONObject

/**
 * Chosen icons, kept in the app's own preferences.
 *
 * Nothing is written next to the files: an icon is a note the app keeps about a
 * file, not something the file carries. Both maps are stored as JSON because
 * file ids can contain almost any character, and a separator would eventually
 * collide with one of them.
 */
class IconStore(context: Context) : IconRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun overrides(): IconOverrides = IconOverrides(
        byItem = readMap(KEY_ITEM_ICONS),
        byExtension = readMap(KEY_EXTENSION_ICONS),
    )

    override fun setItemIcon(providerId: String, fileId: String, choice: FileIconChoice?) {
        writeMap(KEY_ITEM_ICONS, IconRules.itemKey(providerId, fileId), choice)
    }

    override fun setExtensionIcon(extension: String, choice: FileIconChoice?) {
        writeMap(KEY_EXTENSION_ICONS, extension.lowercase(), choice)
    }

    private fun readMap(key: String): Map<String, FileIconChoice> {
        val raw = preferences.getString(key, null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            json.keys().asSequence().mapNotNull { name ->
                FileIconChoice.decode(json.optString(name))?.let { icon -> name to icon }
            }.toMap()
        } catch (broken: Exception) {
            // A stored map that cannot be read is dropped rather than crashing
            // the app over a decoration.
            emptyMap()
        }
    }

    private fun writeMap(key: String, entry: String, choice: FileIconChoice?) {
        val current = readMap(key).toMutableMap()
        if (choice == null) {
            current.remove(entry)
        } else {
            current[entry] = choice
        }
        val json = JSONObject()
        current.forEach { (name, value) -> json.put(name, value.encode()) }
        preferences.edit().putString(key, json.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_icons"
        const val KEY_ITEM_ICONS = "item_icons"
        const val KEY_EXTENSION_ICONS = "extension_icons"
    }
}
