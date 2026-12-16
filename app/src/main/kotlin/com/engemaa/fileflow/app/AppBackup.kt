package com.engemaa.fileflow.app

import android.content.Context
import com.engemaa.fileflow.core.index.IndexFolder
import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.index.IndexUpdateMode
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.feature.browser.ICON_PICTURE_DIRECTORY
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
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
        ICONS(
            label = "File icons",
            preferences = listOf("catfe_icons"),
            overwrites = "the icon chosen for each kind of file, and the pictures chosen for them",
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

    /** The entry a zip backup keeps its json in. */
    private const val ENTRY_JSON = "catfe-backup.json"

    /** The folder inside the zip that holds the pictures chosen for icons. */
    const val PICTURE_FOLDER = ".catfe"

    /**
     * The same backup as a zip, with the pictures chosen for icons inside it.
     *
     * The json alone cannot carry a picture, so a backup that holds icons is a zip: the json
     * entry is the file it always was, and each picture sits in [PICTURE_FOLDER] beside it. The
     * json says which entry belongs to which icon, so reading it back does not have to guess.
     */
    fun writeZip(
        context: Context,
        chosen: Set<Part> = Part.entries.toSet(),
        groups: List<IndexGroup> = emptyList(),
        now: Long = System.currentTimeMillis(),
    ): ByteArray {
        val json = JSONObject(write(context, chosen, groups, now))
        val pictures = if (Part.ICONS in chosen) iconPictures(context) else emptyList()
        val entries = JSONObject()
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            pictures.forEachIndexed { index, file ->
                val entry = PICTURE_FOLDER + "/" + index + "-" + file.name
                entries.put(file.absolutePath, entry)
                zip.putNextEntry(ZipEntry(entry))
                runCatching { zip.write(file.readBytes()) }
                zip.closeEntry()
            }
            json.put("iconPictures", entries)
            zip.putNextEntry(ZipEntry(ENTRY_JSON))
            zip.write(json.toString(2).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return bytes.toByteArray()
    }

    /** Whether these bytes are a zip rather than a plain json backup. */
    fun isZip(bytes: ByteArray): Boolean =
        bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

    /** The json inside a backup, whether it arrived as a zip or as the text it used to be. */
    fun jsonOf(bytes: ByteArray): String {
        if (!isZip(bytes)) return bytes.toString(Charsets.UTF_8)
        return readZip(bytes).first ?: ""
    }

    /** The pictures a zip backup holds, by the entry name the json gives them. */
    fun picturesIn(bytes: ByteArray): Map<String, ByteArray> =
        if (isZip(bytes)) readZip(bytes).second else emptyMap()

    private fun readZip(bytes: ByteArray): Pair<String?, Map<String, ByteArray>> {
        var json: String? = null
        val pictures = mutableMapOf<String, ByteArray>()
        runCatching {
            ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    val content = zip.readBytes()
                    if (name == ENTRY_JSON) {
                        json = content.toString(Charsets.UTF_8)
                    } else if (name.startsWith(PICTURE_FOLDER + "/")) {
                        pictures[name] = content
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
        return json to pictures
    }

    /** The picture files the current icon choices point at. */
    private fun iconPictures(context: Context): List<File> {
        val overrides = IconStore(context).overrides()
        return (overrides.byItem.values + overrides.byExtension.values)
            .filterIsInstance<FileIconChoice.Picture>()
            .map { File(it.uri) }
            .filter { it.isFile }
            .distinctBy { it.absolutePath }
    }

    /**
     * Puts the pictures back and points the icons at their new copies.
     *
     * A path on this phone is not a path on the next one, so the pictures are written into
     * the app's own folder again and every icon that pointed at the old path is pointed at
     * the new one. A picture that did not travel is left as it was, rather than pointed at a
     * file that is not there.
     */
    private fun restoreIconPictures(
        context: Context,
        json: String,
        pictures: Map<String, ByteArray>,
    ) {
        val mapping = runCatching {
            JSONObject(json).optJSONObject("iconPictures") ?: JSONObject()
        }.getOrDefault(JSONObject())
        if (mapping.length() == 0 || pictures.isEmpty()) return
        val directory = File(context.applicationContext.filesDir, ICON_PICTURE_DIRECTORY)
        directory.mkdirs()
        val replaced = mutableMapOf<String, String>()
        mapping.keys().asSequence().forEach { oldPath ->
            val entry = mapping.optString(oldPath)
            val content = pictures[entry] ?: return@forEach
            val target = File(directory, "restored-" + System.nanoTime() + "-" + File(oldPath).name)
            runCatching {
                target.writeBytes(content)
                replaced[oldPath] = target.absolutePath
            }
        }
        if (replaced.isEmpty()) return
        val preferences = context.applicationContext
            .getSharedPreferences("catfe_icons", Context.MODE_PRIVATE)
        val editor = preferences.edit()
        listOf("item_icons", "extension_icons").forEach { key ->
            val raw = preferences.getString(key, null) ?: return@forEach
            var text = raw
            replaced.forEach { (oldPath, newPath) ->
                // The stored map is json, so its paths are written with escaped slashes: the
                // old path has to be looked for in both forms or nothing is replaced.
                text = text
                    .replace(oldPath, newPath)
                    .replace(oldPath.replace("/", "\\/"), newPath.replace("/", "\\/"))
            }
            if (text != raw) editor.putString(key, text)
        }
        editor.apply()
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
        pictures: Map<String, ByteArray> = emptyMap(),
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
        // After the settings are back, not before: the part above writes the old paths in,
        // and this is what points them at the copies that exist on this phone. It decides for
        // itself whether there is anything to put back, so it does not depend on the icons
        // part having been counted.
        if (Part.ICONS in chosen) {
            restoreIconPictures(context, json, pictures)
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
