package com.engemaa.fileflow.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexState

/**
 * The search index on the device: a table of entries and one row saying when the
 * build happened and what it covered.
 *
 * SQLite rather than a file, because a search has to answer quickly over tens of
 * thousands of rows and because a build should be able to replace the whole table
 * in one transaction: an index half written is worse than an old one.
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
                CREATE TABLE $TABLE (
                    $COL_FILE TEXT NOT NULL,
                    $COL_PROVIDER TEXT NOT NULL,
                    $COL_NAME TEXT NOT NULL,
                    $COL_FOLDER TEXT NOT NULL,
                    $COL_PATH TEXT NOT NULL,
                    $COL_IS_DIR INTEGER NOT NULL,
                    $COL_SIZE INTEGER NOT NULL,
                    $COL_MODIFIED INTEGER,
                    PRIMARY KEY ($COL_FILE, $COL_PROVIDER)
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                CREATE TABLE $STATE_TABLE (
                    $COL_ONLY INTEGER PRIMARY KEY,
                    $COL_BUILT_AT INTEGER NOT NULL,
                    $COL_ENTRIES INTEGER NOT NULL,
                    $COL_SCOPE_KIND TEXT NOT NULL,
                    $COL_SCOPE_FOLDER TEXT,
                    $COL_SCOPE_PATH TEXT NOT NULL,
                    $COL_SCOPE_EXTENSIONS TEXT NOT NULL,
                    $COL_FREQUENCY TEXT NOT NULL
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // An index is a cache of the device, not a record of anything: throwing
            // it away and building it again is always safe and always correct.
            db.execSQL("DROP TABLE IF EXISTS $TABLE")
            db.execSQL("DROP TABLE IF EXISTS $STATE_TABLE")
            onCreate(db)
        }
    }

    /** Replaces the whole index in one transaction. */
    fun replaceAll(entries: List<IndexEntry>, state: IndexState) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, null, null)
            entries.forEach { entry ->
                val values = ContentValues().apply {
                    put(COL_FILE, entry.fileId)
                    put(COL_PROVIDER, entry.providerId)
                    put(COL_NAME, entry.name)
                    put(COL_FOLDER, entry.folderId)
                    put(COL_PATH, entry.path)
                    put(COL_IS_DIR, if (entry.isDirectory) 1 else 0)
                    put(COL_SIZE, entry.sizeBytes)
                    put(COL_MODIFIED, entry.modifiedAt)
                }
                db.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
            }
            saveStateIn(db, state)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clear() {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(TABLE, null, null)
            db.delete(STATE_TABLE, null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun state(): IndexState = runCatching {
        helper.readableDatabase.query(STATE_TABLE, null, null, null, null, null, null).use { cursor ->
            if (!cursor.moveToFirst()) return@use IndexState()
            val extensions = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCOPE_EXTENSIONS))
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.toSet()
                ?: emptySet()
            IndexState(
                builtAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_BUILT_AT)),
                entries = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ENTRIES)),
                scope = IndexScope(
                    kind = enumOf(
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_SCOPE_KIND)),
                        IndexScopeKind.EVERYTHING,
                    ),
                    folderId = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCOPE_FOLDER)),
                    folderPath = cursor.getString(cursor.getColumnIndexOrThrow(COL_SCOPE_PATH)) ?: "",
                    extensions = extensions,
                ),
                frequency = enumOf(
                    cursor.getString(cursor.getColumnIndexOrThrow(COL_FREQUENCY)),
                    IndexFrequency.MANUAL,
                ),
            )
        }
    }.getOrDefault(IndexState())

    fun saveState(state: IndexState) {
        saveStateIn(helper.writableDatabase, state)
    }

    /** The entries a query matches, newest first, capped. */
    fun search(query: IndexQuery, limit: Int = 400): List<IndexEntry> = runCatching {
        helper.readableDatabase.query(TABLE, null, null, null, null, null, null).use { cursor ->
            val hits = mutableListOf<IndexEntry>()
            while (cursor.moveToNext() && hits.size < limit) {
                val entry = IndexEntry(
                    fileId = cursor.getString(cursor.getColumnIndexOrThrow(COL_FILE)),
                    providerId = cursor.getString(cursor.getColumnIndexOrThrow(COL_PROVIDER)),
                    name = cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                    folderId = cursor.getString(cursor.getColumnIndexOrThrow(COL_FOLDER)),
                    path = cursor.getString(cursor.getColumnIndexOrThrow(COL_PATH)),
                    isDirectory = cursor.getInt(cursor.getColumnIndexOrThrow(COL_IS_DIR)) == 1,
                    sizeBytes = cursor.getLong(cursor.getColumnIndexOrThrow(COL_SIZE)),
                    modifiedAt = cursor.getLongOrNull(COL_MODIFIED),
                )
                if (query.matches(entry)) hits += entry
            }
            hits
        }
    }.getOrDefault(emptyList())

    /** Forgets one entry, for a result that turned out to be gone. */
    fun forget(providerId: String, fileId: String) {
        runCatching {
            helper.writableDatabase.delete(
                TABLE,
                "$COL_FILE = ? AND $COL_PROVIDER = ?",
                arrayOf(fileId, providerId),
            )
        }
    }

    private fun saveStateIn(db: SQLiteDatabase, state: IndexState) {
        val values = ContentValues().apply {
            put(COL_ONLY, 1)
            put(COL_BUILT_AT, state.builtAt)
            put(COL_ENTRIES, state.entries)
            put(COL_SCOPE_KIND, state.scope.kind.name)
            put(COL_SCOPE_FOLDER, state.scope.folderId)
            put(COL_SCOPE_PATH, state.scope.folderPath)
            put(COL_SCOPE_EXTENSIONS, state.scope.extensions.joinToString(","))
            put(COL_FREQUENCY, state.frequency.name)
        }
        db.insertWithOnConflict(STATE_TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun android.database.Cursor.getLongOrNull(column: String): Long? {
        val index = getColumnIndexOrThrow(column)
        return if (isNull(index)) null else getLong(index)
    }

    private inline fun <reified T : Enum<T>> enumOf(value: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == value } ?: fallback

    private companion object {
        const val DATABASE_NAME = "search-index.db"
        const val DATABASE_VERSION = 1
        const val TABLE = "index_entries"
        const val STATE_TABLE = "index_state"
        const val COL_FILE = "file_id"
        const val COL_PROVIDER = "provider_id"
        const val COL_NAME = "name"
        const val COL_FOLDER = "folder_id"
        const val COL_PATH = "path"
        const val COL_IS_DIR = "is_directory"
        const val COL_SIZE = "size_bytes"
        const val COL_MODIFIED = "modified_at"
        const val COL_ONLY = "only_row"
        const val COL_BUILT_AT = "built_at"
        const val COL_ENTRIES = "entries"
        const val COL_SCOPE_KIND = "scope_kind"
        const val COL_SCOPE_FOLDER = "scope_folder"
        const val COL_SCOPE_PATH = "scope_path"
        const val COL_SCOPE_EXTENSIONS = "scope_extensions"
        const val COL_FREQUENCY = "frequency"
    }
}
