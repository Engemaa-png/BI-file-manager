package com.engemaa.fileflow.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.engemaa.fileflow.core.model.JournalEntry
import com.engemaa.fileflow.core.model.JournalState
import com.engemaa.fileflow.core.model.RepeatRequest
import com.engemaa.fileflow.core.model.OperationJournal

/**
 * The operation journal, kept in SQLite.
 *
 * A journal that lives only in memory cannot do its job: it exists so that an
 * operation which stopped halfway can be explained the next time the app opens,
 * and by then the memory it was in is gone. Each write is its own small
 * transaction, so a checkpoint survives even if the process dies immediately
 * after it.
 *
 * No file contents and no credentials are stored, only what is needed to say
 * what was happening and how far it got.
 */
class JournalStore(context: Context) : OperationJournal {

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
                    $COL_ID TEXT PRIMARY KEY,
                    $COL_OPERATION TEXT NOT NULL,
                    $COL_SOURCE TEXT NOT NULL,
                    $COL_DESTINATION TEXT,
                    $COL_STARTED_AT INTEGER NOT NULL,
                    $COL_UPDATED_AT INTEGER NOT NULL,
                    $COL_TOTAL INTEGER NOT NULL,
                    $COL_COMPLETED INTEGER NOT NULL,
                    $COL_FAILED INTEGER NOT NULL,
                    $COL_STATE TEXT NOT NULL,
                    $COL_MESSAGE TEXT,
                    $COL_REPEATABLE INTEGER NOT NULL,
                    $COL_REPEAT TEXT
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // The journal is a record of things that already happened; a schema
            // change that cannot keep it is better started over than half read.
            db.execSQL("DROP TABLE IF EXISTS $TABLE")
            onCreate(db)
        }
    }

    override fun begin(entry: JournalEntry) {
        val values = ContentValues().apply {
            put(COL_ID, entry.id)
            put(COL_OPERATION, entry.operation)
            put(COL_SOURCE, entry.source)
            put(COL_DESTINATION, entry.destination)
            put(COL_STARTED_AT, entry.startedAt)
            put(COL_UPDATED_AT, entry.updatedAt)
            put(COL_TOTAL, entry.total)
            put(COL_COMPLETED, entry.completed)
            put(COL_FAILED, entry.failed)
            put(COL_STATE, entry.state.name)
            put(COL_MESSAGE, entry.lastMessage)
            put(COL_REPEATABLE, if (entry.repeatable) 1 else 0)
            put(COL_REPEAT, entry.repeat?.encode())
        }
        runCatching { helper.writableDatabase.insertWithOnConflict(TABLE, null, values, SQLiteDatabase.CONFLICT_REPLACE) }
    }

    override fun checkpoint(id: String, completed: Int, failed: Int, lastMessage: String?) {
        val values = ContentValues().apply {
            put(COL_COMPLETED, completed)
            put(COL_FAILED, failed)
            put(COL_UPDATED_AT, System.currentTimeMillis())
            put(COL_STATE, JournalState.RUNNING.name)
            if (lastMessage != null) put(COL_MESSAGE, lastMessage)
        }
        runCatching {
            helper.writableDatabase.update(TABLE, values, "$COL_ID = ?", arrayOf(id))
        }
    }

    override fun finish(
        id: String,
        state: JournalState,
        completed: Int,
        failed: Int,
        lastMessage: String?,
    ) {
        val values = ContentValues().apply {
            put(COL_COMPLETED, completed)
            put(COL_FAILED, failed)
            put(COL_STATE, state.name)
            put(COL_UPDATED_AT, System.currentTimeMillis())
            if (lastMessage != null) put(COL_MESSAGE, lastMessage)
        }
        runCatching {
            helper.writableDatabase.update(TABLE, values, "$COL_ID = ?", arrayOf(id))
        }
    }

    override fun entry(id: String): JournalEntry? = runCatching {
        helper.readableDatabase.query(
            TABLE,
            null,
            "$COL_ID = ?",
            arrayOf(id),
            null,
            null,
            null,
        ).use { cursor ->
            if (cursor.moveToFirst()) read(cursor) else null
        }
    }.getOrNull()

    override fun open(): List<JournalEntry> = runCatching {
        val openStates = JournalState.entries.filter { it.isOpen }.map { it.name }
        val placeholders = openStates.joinToString(",") { "?" }
        helper.readableDatabase.query(
            TABLE,
            null,
            "$COL_STATE IN ($placeholders)",
            openStates.toTypedArray(),
            null,
            null,
            "$COL_STARTED_AT DESC",
        ).use { cursor -> readAll(cursor) }
    }.getOrElse { emptyList() }

    override fun recent(limit: Int): List<JournalEntry> = runCatching {
        helper.readableDatabase.query(
            TABLE,
            null,
            null,
            null,
            null,
            null,
            "$COL_STARTED_AT DESC",
            limit.toString(),
        ).use { cursor -> readAll(cursor) }
    }.getOrElse { emptyList() }

    override fun prune(keep: Int) {
        runCatching {
            // Open work is never dropped: it is the only record of what happened.
            val openStates = JournalState.entries.filter { it.isOpen }.map { it.name }
            val placeholders = openStates.joinToString(",") { "?" }
            helper.writableDatabase.delete(
                TABLE,
                "$COL_STATE NOT IN ($placeholders) AND $COL_ID NOT IN (" +
                    "SELECT $COL_ID FROM $TABLE WHERE $COL_STATE NOT IN ($placeholders) " +
                    "ORDER BY $COL_STARTED_AT DESC LIMIT $keep)",
                openStates.toTypedArray() + openStates.toTypedArray(),
            )
        }
    }

    private fun readAll(cursor: android.database.Cursor): List<JournalEntry> {
        val entries = mutableListOf<JournalEntry>()
        while (cursor.moveToNext()) entries += read(cursor)
        return entries
    }

    private fun read(cursor: android.database.Cursor): JournalEntry = JournalEntry(
        id = cursor.getString(cursor.getColumnIndexOrThrow(COL_ID)),
        operation = cursor.getString(cursor.getColumnIndexOrThrow(COL_OPERATION)),
        source = cursor.getString(cursor.getColumnIndexOrThrow(COL_SOURCE)),
        destination = cursor.getString(cursor.getColumnIndexOrThrow(COL_DESTINATION)),
        startedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_STARTED_AT)),
        updatedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_UPDATED_AT)),
        total = cursor.getInt(cursor.getColumnIndexOrThrow(COL_TOTAL)),
        completed = cursor.getInt(cursor.getColumnIndexOrThrow(COL_COMPLETED)),
        failed = cursor.getInt(cursor.getColumnIndexOrThrow(COL_FAILED)),
        state = JournalState.fromName(
            cursor.getString(cursor.getColumnIndexOrThrow(COL_STATE)),
        ),
        lastMessage = cursor.getString(cursor.getColumnIndexOrThrow(COL_MESSAGE)),
        repeat = RepeatRequest.decode(
            cursor.getString(cursor.getColumnIndexOrThrow(COL_REPEAT)),
        ),
    )

    private companion object {
        const val DATABASE_NAME = "operation_journal.db"
        const val DATABASE_VERSION = 2
        const val TABLE = "operations"
        const val COL_ID = "id"
        const val COL_OPERATION = "operation"
        const val COL_SOURCE = "source"
        const val COL_DESTINATION = "destination"
        const val COL_STARTED_AT = "started_at"
        const val COL_UPDATED_AT = "updated_at"
        const val COL_TOTAL = "total"
        const val COL_COMPLETED = "completed"
        const val COL_FAILED = "failed"
        const val COL_STATE = "state"
        const val COL_MESSAGE = "last_message"
        const val COL_REPEATABLE = "repeatable"
        const val COL_REPEAT = "repeat"
    }
}
