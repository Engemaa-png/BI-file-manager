package com.engemaa.fileflow.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * A file the user can keep, holding the settings and rules a wiped phone would
 * otherwise take with it.
 *
 * It copies whole preference files rather than re-describing each setting: a second
 * description would drift from the first, and a setting added later would silently be
 * left out of the copy. What it never contains is a password, a private key or a key
 * passphrase: those live in the secrets store, which is not on the list, and the file
 * says so in its own words.
 */
object AppBackup {

    /** One preferences file, with the name it is shown by. */
    data class Part(val preferences: String, val label: String)

    val parts: List<Part> = listOf(
        Part("automation-rules", "Automation rules"),
        Part("sftp-connections", "Saved servers"),
        Part("bin-policy", "Bin settings"),
        Part("archive-types", "Archive types"),
        Part("archive-options", "Archive options"),
        Part("row-details", "Rows and details"),
        Part("catfe_favourites", "Favourites"),
        Part("catfe_collections", "Collections"),
        Part("catfe_theme", "Theme"),
    )

    /** The version of the file's own shape, so a later one can be read knowingly. */
    const val FORMAT = 1

    fun write(context: Context, now: Long = System.currentTimeMillis()): String {
        val saved = JSONObject()
        parts.forEach { part ->
            val all = context.applicationContext
                .getSharedPreferences(part.preferences, Context.MODE_PRIVATE)
                .all
            if (all.isEmpty()) return@forEach
            val values = JSONObject()
            all.forEach { (key, value) ->
                // Only the types a preference can hold, and only those that survive a
                // round trip: anything else would come back as something it never was.
                when (value) {
                    is String, is Boolean, is Int, is Long, is Float -> values.put(key, value)
                }
            }
            if (values.length() > 0) saved.put(part.preferences, values)
        }
        return JSONObject().apply {
            put("format", FORMAT)
            put("writtenAt", now)
            put("app", context.packageName)
            put("secrets", false)
            put("saved", saved)
        }.toString(2)
    }

    /** The parts a file holds, in the order they are shown. */
    fun labels(json: String): List<String> {
        val saved = savedPart(json) ?: return emptyList()
        return parts.filter { saved.has(it.preferences) }.map { it.label }
    }

    /** A short line for the screen: what the file holds, in words. */
    fun describe(json: String): String {
        val read = runCatching { JSONObject(json) }.getOrNull() ?: return "That is not a backup file."
        if (read.optInt("format", 0) != FORMAT) {
            return "That file is not a backup this app can read."
        }
        val held = labels(json)
        if (held.isEmpty()) return "That backup holds nothing."
        return "It holds: " + held.joinToString(", ") + ". It holds no passwords or keys."
    }

    /** How many automation rules a file holds, counted rather than guessed. */
    fun rules(json: String): Int {
        val values = savedPart(json)?.optJSONObject("automation-rules") ?: return 0
        val stored = values.optString("rules")
        if (stored.isEmpty()) return 0
        return runCatching { JSONArray(stored).length() }.getOrDefault(0)
    }

    /** Every value in a file, by preferences file and key, for the import to write back. */
    fun entries(json: String): Map<String, Map<String, Any>> {
        val saved = savedPart(json) ?: return emptyMap()
        val out = LinkedHashMap<String, Map<String, Any>>()
        parts.forEach { part ->
            val values = saved.optJSONObject(part.preferences) ?: return@forEach
            val one = LinkedHashMap<String, Any>()
            val keys = values.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = values.opt(key) ?: continue
                one[key] = value
            }
            if (one.isNotEmpty()) out[part.preferences] = one
        }
        return out
    }

    private fun savedPart(json: String): JSONObject? {
        val read = runCatching { JSONObject(json) }.getOrNull() ?: return null
        if (read.optInt("format", 0) != FORMAT) return null
        return read.optJSONObject("saved")
    }
}
