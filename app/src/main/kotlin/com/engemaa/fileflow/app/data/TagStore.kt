package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.TagAssignment
import com.engemaa.fileflow.core.model.TagRules
import com.engemaa.fileflow.feature.browser.ports.TagRepository
import org.json.JSONObject

/**
 * Tags kept in the app's own preferences, one JSON object of item key to tags.
 *
 * The key is the provider plus the item id, so a document id from folder access
 * never shares tags with a path from full storage. Nothing is written into the
 * files themselves.
 */
class TagStore(context: Context) : TagRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun assignment(): TagAssignment = TagAssignment(read())

    override fun setTag(providerId: String, fileId: String, tag: String, present: Boolean) {
        val key = TagRules.key(providerId, fileId)
        val current = read().toMutableMap()
        val tags = (current[key] ?: emptySet()).toMutableSet()
        if (present) {
            tags += TagRules.normalize(tag)
        } else {
            tags.removeAll { it.equals(TagRules.normalize(tag), ignoreCase = true) }
        }
        if (tags.isEmpty()) {
            current.remove(key)
        } else {
            current[key] = tags
        }
        write(current)
    }

    private fun read(): Map<String, Set<String>> {
        val raw = preferences.getString(KEY_TAGS, null) ?: return emptyMap()
        return try {
            val json = JSONObject(raw)
            json.keys().asSequence().mapNotNull { key ->
                val list = json.optJSONArray(key) ?: return@mapNotNull null
                val tags = (0 until list.length()).mapNotNull { index ->
                    list.optString(index).takeIf { it.isNotEmpty() }
                }.toSet()
                if (tags.isEmpty()) null else key to tags
            }.toMap()
        } catch (broken: Exception) {
            emptyMap()
        }
    }

    private fun write(tags: Map<String, Set<String>>) {
        val json = JSONObject()
        tags.forEach { (key, values) ->
            val list = org.json.JSONArray()
            values.sortedBy { it.lowercase() }.forEach { list.put(it) }
            json.put(key, list)
        }
        preferences.edit().putString(KEY_TAGS, json.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_tags"
        const val KEY_TAGS = "tags"
    }
}
