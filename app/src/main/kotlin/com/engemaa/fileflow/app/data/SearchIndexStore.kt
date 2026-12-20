package com.engemaa.fileflow.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexState
import com.engemaa.fileflow.core.index.IndexUpdateMode

/**
 * The search indexes on the device: one row per named group, and the entries each
 * group holds.
 *
 * SQLite rather than files, because a search has to answer quickly over tens of
 * thousands of rows and because a build should replace a group's rows in one
 * transaction: a group half written is worse than an old one.
 */
class SearchIndexStore(context: Context) {

    private val helper = object : SQLiteOpenHelper(
        context.applicationContext,
        DATABASE_NAME,
        null,
        DATABASE_VERSION,
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $GROUP_TABLE (
                    $COL_GROUP TEXT PRIMARY KEY,
                    $COL_NAME TEXT NOT NULL,
                    $COL_SCOPE_KIND TEXT NOT NULL,
                    $COL_SCOPE_FOLDERS TEXT NOT NULL,
                    $COL_SCOPE_EXTENSIONS TEXT NOT NULL,
                    $COL_UPDATE_MODE TEXT NOT NULL,
                    $COL_FREQUENCY TEXT NOT NULL,
                    $COL_EVERY INTEGER NOT NULL DEFAULT 1,
                    $COL_BUILT_AT INTEGER NOT NULL,
                    $COL_ENTRIES INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE $TABLE (
                    $COL_GROUP TEXT NOT NULL,
                    $COL_FILE TEXT NOT NULL,
                    $COL_PROVIDER TEXT NOT NULL,
                    $COL_NAME_ENTRY TEXT NOT NULL,
                    $COL_FOLDER TEXT NOT NULL,
                    $COL_PATH TEXT NOT NULL,
                    $COL_IS_DIR INTEGER NOT NULL,
                    $COL_SIZE INTEGER NOT NULL,
                    $COL_MODIFIED INTEGER,
                    PRIMARY KEY ($COL_GROUP, $COL_FILE, $COL_PROVIDER)
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // An index is a cache of the device, not a record of anything: throwing
            // it away and building it again is always safe and always correct.
            db.execSQL("DROP TABLE IF EXISTS $TABLE")
            db.execSQL("DROP TABLE IF EXISTS $GROUP_TABLE")
            onCreate(db)
        }
    }

    /** Every group, in the order they were made. */
    fun groups(): List<IndexGroup> = runCatching {
        helper.readableDatabase.query(GROUP_TABLE, null, null, null, null, null, ROW_ID).use { cursor ->
            val groups = mutableListOf<IndexGroup>()
            while (cursor.moveToNext()) groups += readGroup(cursor)
            groups
        }
    }.getOrDefault(emptyList())

    fun group(id: String): IndexGroup? = groups().firstOrNull { it.id == id }

    /**
     * Adds a group or replaces its settings.
     *
     * A group whose scope changed no longer describes what it holds: its entries
     * were found in folders it does not cover any more, so they are emptied and
     * the next build fills it again. Keeping them would answer a search with files
     * the group no longer includes, which is worse than an index that has to be
     * built once more.
     */
    fun saveGroup(group: IndexGroup) {
        val before = groups().firstOrNull { it.id == group.id }
        helper.writableDatabase.insertWithOnConflict(
            GROUP_TABLE,
            null,
            groupValues(group),
            SQLiteDatabase.CONFLICT_REPLACE,
        )
        if (IndexGroupScope.needsClearing(before, group)) clearGroup(group.id)
    }

    /** Removes a group and everything it holds. */
    fun deleteGroup(id: String) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, "$COL_GROUP = ?", arrayOf(id))
            db.delete(GROUP_TABLE, "$COL_GROUP = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * The keys of what a group already holds, before a rebuild replaces it.
     *
     * A rebuild needs to say what it added and what it found already there, and the rows it
     * is about to delete are the only record of what "already there" means.
     */
    fun entryKeys(groupId: String): Set<String> = runCatching {
        val db = helper.readableDatabase
        db.query(
            TABLE,
            arrayOf(COL_PROVIDER, COL_FILE),
            "$COL_GROUP = ?",
            arrayOf(groupId),
            null,
            null,
            null,
        ).use { cursor ->
            buildSet {
                while (cursor.moveToNext()) {
                    add(cursor.getString(0) + "\u0000" + cursor.getString(1))
                }
            }
        }
    }.getOrDefault(emptySet())

    /** The key a build uses to tell a new item from one it already had. */
    fun entryKey(entry: IndexEntry): String = entry.providerId + "\u0000" + entry.fileId

    /** Replaces one group's entries in a single transaction, and records the build. */
    fun replaceEntries(groupId: String, entries: List<IndexEntry>, builtAt: Long) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, "$COL_GROUP = ?", arrayOf(groupId))
            entries.forEach { entry ->
                val values = ContentValues().apply {
                    put(COL_GROUP, groupId)
                    put(COL_FILE, entry.fileId)
                    put(COL_PROVIDER, entry.providerId)
                    put(COL_NAME_ENTRY, entry.name)
                    put(COL_FOLDER, entry.folderId)
                    put(COL_PATH, entry.path)
                    put(COL_IS_DIR, if (entry.isDirectory) 1 else 0)
                    put(COL_SIZE, entry.sizeBytes)
                    put(COL_MODIFIED, entry.modifiedAt)
                }
                db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            val state = ContentValues().apply {
                put(COL_BUILT_AT, builtAt)
                put(COL_ENTRIES, entries.size)
            }
            db.update(GROUP_TABLE, state, "$COL_GROUP = ?", arrayOf(groupId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** Empties one group, for a scope that no longer matches anything. */
    fun clearGroup(groupId: String) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, "$COL_GROUP = ?", arrayOf(groupId))
            val state = ContentValues().apply {
                put(COL_BUILT_AT, 0L)
                put(COL_ENTRIES, 0)
            }
            db.update(GROUP_TABLE, state, "$COL_GROUP = ?", arrayOf(groupId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /**
     * The entries the given groups hold that match [query], newest build first and
     * capped at [limit].
     *
     * A file can sit in more than one group, so the same file is only offered
     * once: two rows for one file would look like two files.
     */
    fun search(groupIds: List<String>, query: IndexQuery, limit: Int = 400): List<IndexEntry> {
        if (groupIds.isEmpty()) return emptyList()
        return runCatching {
            val placeholders = groupIds.joinToString(",") { "?" }
            val hits = LinkedHashMap<String, IndexEntry>()
            helper.readableDatabase.query(
                TABLE,
                null,
                "$COL_GROUP IN ($placeholders)",
                groupIds.toTypedArray(),
                null,
                null,
                null,
            ).use { cursor ->
                while (cursor.moveToNext() && hits.size < limit) {
                    val entry = readEntry(cursor)
                    if (!query.matches(entry)) continue
                    hits.putIfAbsent(entry.providerId + "|" + entry.fileId, entry)
                }
            }
            hits.values.toList()
        }.getOrDefault(emptyList())
    }

    /**
     * Forgets one file everywhere, for a result that turned out to be gone, and
     * corrects the count of every group that held it.
     */
    fun forget(providerId: String, fileId: String) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            val affected = mutableSetOf<String>()
            db.query(
                TABLE,
                arrayOf(COL_GROUP),
                "$COL_FILE = ? AND $COL_PROVIDER = ?",
                arrayOf(fileId, providerId),
                null,
                null,
                null,
            ).use { cursor ->
                while (cursor.moveToNext()) affected += cursor.getString(0)
            }
            if (affected.isEmpty()) return
            db.delete(TABLE, "$COL_FILE = ? AND $COL_PROVIDER = ?", arrayOf(fileId, providerId))
            affected.forEach { groupId ->
                val left = db.rawQuery(
                    "SELECT COUNT(*) FROM $TABLE WHERE $COL_GROUP = ?",
                    arrayOf(groupId),
                ).use { cursor -> if (cursor.moveToFirst()) cursor.getInt(0) else 0 }
                val values = ContentValues().apply { put(COL_ENTRIES, left) }
                db.update(GROUP_TABLE, values, "$COL_GROUP = ?", arrayOf(groupId))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun readGroup(cursor: android.database.Cursor): IndexGroup {
        val extensions = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCOPE_EXTENSIONS))
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()
        return IndexGroup(
            id = cursor.getString(cursor.getColumnIndexOrThrow(COL_GROUP)),
            name = cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
            scope = IndexScope(
                kind = enumOf(
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_SCOPE_KIND)),
                    IndexScopeKind.EVERYTHING,
                ),
                folders = IndexScope.decodeFolders(
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_SCOPE_FOLDERS)),
                ),
                extensions = extensions,
            ),
            updateMode = enumOf(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_UPDATE_MODE)),
                IndexUpdateMode.MANUAL,
            ),
            frequency = enumOf(
                cursor.getString(cursor.getColumnIndexOrThrow(COL_FREQUENCY)),
                IndexFrequency.DAILY,
            ),
            every = cursor.getInt(cursor.getColumnIndexOrThrow(COL_EVERY)).coerceAtLeast(1),
            state = IndexState(
                builtAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_BUILT_AT)),
                entries = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ENTRIES)),
            ),
        )
    }

    private fun readEntry(cursor: android.database.Cursor): IndexEntry = IndexEntry(
        fileId = cursor.getString(cursor.getColumnIndexOrThrow(COL_FILE)),
        providerId = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROVIDER)),
        name = cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME_ENTRY)),
        folderId = cursor.getString(cursor.getColumnIndexOrThrow(COL_FOLDER)),
        path = cursor.getString(cursor.getColumnIndexOrThrow(COL_PATH)),
        isDirectory = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_DIR)) == 1,
        sizeBytes = cursor.getLong(cursor.getColumnIndexOrThrow(COL_SIZE)),
        modifiedAt = cursor.getLongOrNull(COL_MODIFIED),
    )

    private fun groupValues(group: IndexGroup): ContentValues = ContentValues().apply {
        put(COL_GROUP, group.id)
        put(COL_NAME, group.name)
        put(COL_SCOPE_KIND, group.scope.kind.name)
        put(COL_SCOPE_FOLDERS, group.scope.encodeFolders())
        put(COL_SCOPE_EXTENSIONS, group.scope.extensions.joinToString(","))
        put(COL_UPDATE_MODE, group.updateMode.name)
        put(COL_FREQUENCY, group.frequency.name)
        put(COL_EVERY, group.every.coerceAtLeast(1))
        put(COL_BUILT_AT, group.state.builtAt)
        put(COL_ENTRIES, group.state.entries)
    }

    private fun android.database.Cursor.getLongOrNull(column: String): Long? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getLong(index)
    }

    private inline fun <reified T : Enum<T>> enumOf(value: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == value } ?: fallback

    private companion object {
        const val DATABASE_NAME = "search-index.db"
        const val DATABASE_VERSION = 4
        const val GROUP_TABLE = "index_groups"
        const val TABLE = "index_entries"
        const val COL_GROUP = "group_id"
        const val COL_NAME = "name"
        const val COL_SCOPE_KIND = "scope_kind"
        const val COL_SCOPE_FOLDERS = "scope_folders"
        const val COL_SCOPE_EXTENSIONS = "scope_extensions"
        const val COL_UPDATE_MODE = "update_mode"
        const val COL_FREQUENCY = "frequency"
        const val COL_EVERY = "every"
        const val COL_BUILT_AT = "built_at"
        const val COL_ENTRIES = "entries"
        const val COL_FILE = "file_id"
        const val COL_PROVIDER = "provider_id"
        const val COL_NAME_ENTRY = "entry_name"
        const val COL_FOLDER = "folder_id"
        const val COL_PATH = "path"
        const val COL_IS_DIR = "is_directory"
        const val COL_SIZE = "size_bytes"
        const val COL_MODIFIED = "modified_at"
        const val ROW_ID = "rowid"
    }
}

/** When an index group's stored entries stop describing the group. */
internal object IndexGroupScope {

    /**
     * Whether the entries of [before] belong to a different scope than [after].
     *
     * A new group has nothing to clear, and a group whose name or rebuild schedule
     * changed still describes the same folders, so its entries stay.
     */
    fun needsClearing(before: IndexGroup?, after: IndexGroup): Boolean =
        before != null && before.scope != after.scope
}
