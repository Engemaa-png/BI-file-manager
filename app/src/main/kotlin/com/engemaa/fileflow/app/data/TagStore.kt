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

        /** Where the places are kept, beside the tags themselves. */
        const val KEY_PLACES = "tag_places"
    }

    /**
     * What a tagged item is called and where it was when it was tagged.
     *
     * Kept beside the tags rather than inside them: the tags are a set of names per item,
     * and this is one note per item, so a screen can say "planning - Internal/Documents"
     * without walking the whole storage to find out.
     */
    data class TagPlace(val name: String, val place: String?)

    override fun note(providerId: String, fileId: String, name: String, place: String?) {
        val key = com.engemaa.fileflow.core.model.TagRules.key(providerId, fileId)
        val raw = preferences.getString(KEY_PLACES, null)
        val all = try {
            if (raw == null) JSONObject() else JSONObject(raw)
        } catch (error: Exception) {
            JSONObject()
        }
        all.put(
            key,
            JSONObject().apply {
                put("name", name)
                if (place != null) put("place", place)
            },
        )
        preferences.edit().putString(KEY_PLACES, all.toString()).apply()
    }

    /** Every place noted so far, by the same key the tags use. */
    fun places(): Map<String, TagPlace> {
        val raw = preferences.getString(KEY_PLACES, null) ?: return emptyMap()
        val all = try {
            JSONObject(raw)
        } catch (error: Exception) {
            return emptyMap()
        }
        val out = mutableMapOf<String, TagPlace>()
        all.keys().forEach { key ->
            val item = all.optJSONObject(key) ?: return@forEach
            val name = item.optString("name", "")
            if (name.isEmpty()) return@forEach
            out[key] = TagPlace(name, item.optString("place", "").ifEmpty { null })
        }
        return out
    }
}
