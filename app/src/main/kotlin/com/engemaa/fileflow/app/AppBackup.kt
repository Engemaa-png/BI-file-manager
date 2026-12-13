package com.engemaa.fileflow.app

import android.content.Context
import com.engemaa.fileflow.core.index.IndexFolder
import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.index.IndexUpdateMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * A file the user can keep, holding the parts of the app he chose to save.
 *
 * Five parts, because that is how he thinks about them: themes, automations, index
 * groups, the saved servers, and everything else the app remembers. He ticks what he
 * wants saved, and later ticks what he wants brought back, so the file is his choice
 * rather than a copy of everything.
 *
 * What it never contains: a password, a private key or a key passphrase. Those live in
 * a store that is not on any part's list, and the file records that it holds none.
 */
object AppBackup {

    /** One thing he can save, and the preferences files that hold it. */
    enum class Part(val label: String, val preferences: List<String>, val overwrites: String) {
        THEMES(
            label = "Themes",
            preferences = listOf("catfe_theme"),
            overwrites = "your colours, letter sizes and the background picture",
        ),
        AUTOMATIONS(
            label = "Automations",
            preferences = listOf("automation-rules"),
            overwrites = "every automation rule, and what each one has already copied",
        ),
        INDEX_GROUPS(
            label = "Index groups",
            preferences = emptyList(),
            overwrites = "the named indexes and what each one covers; their contents are " +
                "built again rather than copied",
        ),
        SERVERS(
            label = "SFTP servers",
            preferences = listOf("sftp-connections"),
            overwrites = "the saved servers and the host key each one remembers; their " +
                "passwords are not in the file and are typed once on a new phone",
        ),
        GENERAL(
            label = "App settings",
            preferences = listOf(
                "bin-policy",
                "archive-types",
                "archive-options",
                "row-details",
                "catfe_favourites",
                "catfe_collections",
            ),
            overwrites = "bin settings, archive types and options, what a row shows, " +
                "favourites and collections",
        ),
    }

    /** The version of the file's own shape. Version 1 held every part, unnamed. */
    const val FORMAT = 2

    fun write(
        context: Context,
        chosen: Set<Part> = Part.entries.toSet(),
        groups: List<IndexGroup> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): String {
        val parts = JSONObject()
        Part.entries.filter { it in chosen }.forEach { part ->
            if (part == Part.INDEX_GROUPS) {
                if (groups.isNotEmpty()) {
                    parts.put(part.name, JSONObject().put("groups", encodeGroups(groups)))
                }
                return@forEach
            }
            val files = JSONObject()
            part.preferences.forEach { name ->
                val all = context.applicationContext
                    .getSharedPreferences(name, Context.MODE_PRIVATE)
                    .all
                if (all.isEmpty()) return@forEach
                val values = JSONObject()
                all.forEach { (key, value) ->
                    when (value) {
                        is String, is Boolean, is Int, is Long, is Float -> values.put(key, value)
                    }
                }
                if (values.length() > 0) files.put(name, values)
            }
            if (files.length() > 0) parts.put(part.name, files)
        }
        return JSONObject().apply {
            put("format", FORMAT)
            put("writtenAt", now)
            put("app", context.packageName)
            put("secrets", false)
            put("parts", parts)
        }.toString(2)
    }

    /** The parts a file holds, in the order they are shown. */
    fun partsIn(json: String): List<Part> {
        val parts = partsObject(json) ?: return emptyList()
        return Part.entries.filter { parts.has(it.name) }
    }

    fun labelsIn(json: String): List<String> = partsIn(json).map { it.label }

    /** A short line for the screen: what the file holds, in words. */
    fun describe(json: String): String {
        val read = runCatching { JSONObject(json) }.getOrNull() ?: return "That is not a backup file."
        if (read.optInt("format", 0) !in 1..FORMAT) {
            return "That file is not a backup this app can read."
        }
        val held = labelsIn(json)
        if (held.isEmpty()) return "That backup holds nothing."
        return "It holds: " + held.joinToString(", ") + ". It holds no passwords or keys."
    }

    /** What choosing one part would replace, said before it happens. */
    fun overwrites(part: Part): String = part.label + " replaces " + part.overwrites + "."

    /** How many automation rules a file holds, counted rather than guessed. */
    fun rules(json: String): Int = countIn(json, Part.AUTOMATIONS, "automation-rules", "rules")

    /** How many named indexes a file holds. */
    fun indexGroups(json: String): Int = countIn(json, Part.INDEX_GROUPS, "groups")

    /** The named indexes in a file, or nothing when it holds none. */
    fun groups(json: String): List<IndexGroup> {
        val text = valueOf(json, Part.INDEX_GROUPS, "groups") ?: return emptyList()
        return decodeGroups(text)
    }

    /** Writes back only the parts he chose, and leaves every other part alone. */
    fun restore(
        context: Context,
        json: String,
        chosen: Set<Part> = partsIn(json).toSet(),
        store: SearchIndexStore? = null,
    ): RestoreResult {
        val parts = partsObject(json)
        if (parts == null || parts.length() == 0) {
            return RestoreResult(emptyList(), 0, 0, refused = true)
        }
        val done = mutableListOf<Part>()
        var rules = 0
        var groups = 0
        Part.entries.filter { it in chosen && parts.has(it.name) }.forEach { part ->
            if (part == Part.INDEX_GROUPS) {
                val inFile = groups(json)
                if (store != null) {
                    store.groups().forEach { store.deleteGroup(it.id) }
                    inFile.forEach { store.saveGroup(it) }
                    groups = inFile.size
                    done += part
                }
                return@forEach
            }
            val files = parts.optJSONObject(part.name) ?: return@forEach
            part.preferences.forEach { name ->
                val values = files.optJSONObject(name) ?: return@forEach
                val preferences = context.applicationContext
                    .getSharedPreferences(name, Context.MODE_PRIVATE)
                val editor = preferences.edit().clear()
                val keys = values.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    when (val value = values.opt(key)) {
                        is Boolean -> editor.putBoolean(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        else -> editor.putString(key, value.toString())
                    }
                }
                editor.apply()
            }
            if (part == Part.AUTOMATIONS) rules = rules(json)
            done += part
        }
        return RestoreResult(done, rules, groups, refused = done.isEmpty())
    }

    /** What a restore did, in words the screen can use. */
    data class RestoreResult(
        val written: List<Part>,
        val rules: Int,
        val groups: Int,
        val refused: Boolean,
    ) {
        fun describe(): String = when {
            refused -> "Nothing was put back: either nothing was chosen or the file held " +
                "none of what was chosen."
            else -> {
                val said = "Put back " + written.joinToString(", ") { it.label } + "."
                val counts = buildList {
                    if (rules > 0) add(rules.toString() + if (rules == 1) " rule" else " rules")
                    if (groups > 0) {
                        add(groups.toString() + if (groups == 1) " index group" else " index groups")
                    }
                }
                if (counts.isEmpty()) {
                    said + " Reopen the app so every screen reads the new settings."
                } else {
                    said + " That includes " + counts.joinToString(" and ") +
                        ". Reopen the app so every screen reads the new settings."
                }
            }
        }
    }

    /** Version 1 held every part at once, so every part it can be read as. */
    private fun partsObject(json: String): JSONObject? {
        val read = runCatching { JSONObject(json) }.getOrNull() ?: return null
        return when (read.optInt("format", 0)) {
            FORMAT -> read.optJSONObject("parts")
            1 -> read.optJSONObject("saved")?.let { saved ->
                val parts = JSONObject()
                Part.entries.forEach { part ->
                    val files = JSONObject()
                    part.preferences.forEach { name ->
                        saved.optJSONObject(name)?.let { files.put(name, it) }
                    }
                    if (files.length() > 0) parts.put(part.name, files)
                }
                parts
            }
            else -> null
        }
    }

    private fun countIn(json: String, part: Part, name: String, key: String? = null): Int {
        val text = valueOf(json, part, name, key) ?: return 0
        return runCatching { JSONArray(text).length() }.getOrDefault(0)
    }

    private fun valueOf(json: String, part: Part, name: String, key: String? = null): String? {
        val parts = partsObject(json) ?: return null
        val one = parts.optJSONObject(part.name) ?: return null
        if (part == Part.INDEX_GROUPS) return one.optString("groups").takeIf { it.isNotEmpty() }
        val values = one.optJSONObject(name) ?: return null
        return values.optString(key.orEmpty()).takeIf { it.isNotEmpty() }
    }

    private fun encodeGroups(groups: List<IndexGroup>): String {
        val array = JSONArray()
        groups.forEach { group ->
            array.put(
                JSONObject().apply {
                    put("id", group.id)
                    put("name", group.name)
                    put("scopeKind", group.scope.kind.name)
                    put("scopeFolders", group.scope.encodeFolders())
                    put("scopeExtensions", group.scope.extensions.joinToString(","))
                    put("updateMode", group.updateMode.name)
                    put("frequency", group.frequency.name)
                    put("builtAt", group.state.builtAt)
                    put("entries", group.state.entries)
                },
            )
        }
        return array.toString()
    }

    private fun decodeGroups(text: String): List<IndexGroup> {
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val one = array.optJSONObject(index) ?: return@mapNotNull null
            val id = one.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            IndexGroup(
                id = id,
                name = one.optString("name"),
                scope = IndexScope(
                    kind = runCatching { IndexScopeKind.valueOf(one.optString("scopeKind")) }
                        .getOrDefault(IndexScopeKind.EVERYTHING),
                    folders = IndexScope.decodeFolders(one.optString("scopeFolders")),
                    extensions = one.optString("scopeExtensions")
                        .split(",")
                        .filter { it.isNotEmpty() }
                        .toSet(),
                ),
                updateMode = runCatching { IndexUpdateMode.valueOf(one.optString("updateMode")) }
                    .getOrDefault(IndexUpdateMode.MANUAL),
                frequency = runCatching { IndexFrequency.valueOf(one.optString("frequency")) }
                    .getOrDefault(IndexFrequency.DAILY),
                state = IndexState(
                    builtAt = one.optLong("builtAt", 0L),
                    entries = one.optInt("entries", 0),
                ),
            )
        }
    }
}
