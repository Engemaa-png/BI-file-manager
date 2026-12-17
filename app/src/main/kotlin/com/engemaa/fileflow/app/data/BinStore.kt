package com.engemaa.fileflow.app.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.engemaa.fileflow.core.bin.BinIndex
import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.bin.BinKind
import com.engemaa.fileflow.core.bin.BinPayloads
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.bin.BinScratch
import com.engemaa.fileflow.core.bin.BinStorage
import com.engemaa.fileflow.core.bin.BinTrigger
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Where the bin actually keeps things on the device.
 *
 * The index is SQLite, the same way the operation journal is: a bin that lives
 * in memory would lose every held file the moment the app closes, which is the
 * one thing a bin exists to prevent. The payloads live under the app's own files
 * directory, which no other app can read and no permission can revoke, and they
 * are written to a scratch name first so a half-written file is never an entry.
 */
class BinStore(context: Context) : BinIndex, BinPayloads {

    private val appContext = context.applicationContext
    private val payloadDirectory: File
        get() = File(appContext.filesDir, PAYLOAD_DIRECTORY).apply { mkdirs() }

    private val helper = object : SQLiteOpenHelper(
        appContext,
        DATABASE_NAME,
        null,
        DATABASE_VERSION,
    ) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE $TABLE (
                    $COL_ID TEXT PRIMARY KEY,
                    $COL_NAME TEXT NOT NULL,
                    $COL_FOLDER TEXT NOT NULL,
                    $COL_PATH TEXT NOT NULL,
                    $COL_KIND TEXT NOT NULL,
                    $COL_DELETED_AT INTEGER NOT NULL,
                    $COL_ORIGINAL_BYTES INTEGER NOT NULL,
                    $COL_STORED_BYTES INTEGER NOT NULL,
                    $COL_STORAGE TEXT NOT NULL,
                    $COL_TRIGGER TEXT NOT NULL
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // The bin is a record of files that are still somewhere. Losing the
            // index means losing track of the payloads, so a schema change starts
            // the payload folder over with it rather than leaving orphans.
            db.execSQL("DROP TABLE IF EXISTS $TABLE")
            payloadDirectory.listFiles()?.forEach { it.delete() }
            onCreate(db)
        }
    }

    override fun add(item: BinItem) {
        val values = ContentValues().apply {
            put(COL_ID, item.id)
            put(COL_NAME, item.name)
            put(COL_FOLDER, item.originalFolderId)
            put(COL_PATH, item.originalPath)
            put(COL_KIND, item.kind.name)
            put(COL_DELETED_AT, item.deletedAt)
            put(COL_ORIGINAL_BYTES, item.originalBytes)
            put(COL_STORED_BYTES, item.storedBytes)
            put(COL_STORAGE, item.storage.name)
            put(COL_TRIGGER, item.trigger.name)
        }
        runCatching {
            helper.writableDatabase.insertWithOnConflict(
                TABLE,
                null,
                values,
                SQLiteDatabase.CONFLICT_REPLACE,
            )
        }
    }

    override fun all(): List<BinItem> = runCatching {
        helper.readableDatabase.query(TABLE, null, null, null, null, null, null).use { cursor ->
            val items = mutableListOf<BinItem>()
            while (cursor.moveToNext()) {
                items += BinItem(
                    id = cursor.getString(cursor.getColumnIndexOrThrow(COL_ID)),
                    name = cursor.getString(cursor.getColumnIndexOrThrow(COL_NAME)),
                    originalFolderId = cursor.getString(cursor.getColumnIndexOrThrow(COL_FOLDER)),
                    originalPath = cursor.getString(cursor.getColumnIndexOrThrow(COL_PATH)),
                    kind = enumOf(
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_KIND)),
                        BinKind.FILE,
                    ),
                    deletedAt = cursor.getLong(cursor.getColumnIndexOrThrow(COL_DELETED_AT)),
                    originalBytes = cursor.getLong(
                        cursor.getColumnIndexOrThrow(COL_ORIGINAL_BYTES),
                    ),
                    storedBytes = cursor.getLong(cursor.getColumnIndexOrThrow(COL_STORED_BYTES)),
                    storage = enumOf(
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_STORAGE)),
                        BinStorage.STORED,
                    ),
                    trigger = enumOf(
                        cursor.getString(cursor.getColumnIndexOrThrow(COL_TRIGGER)),
                        BinTrigger.DELETE,
                    ),
                )
            }
            items
        }
    }.getOrDefault(emptyList())

    override fun removeEntry(id: String): Boolean {
        val deleted = runCatching {
            helper.writableDatabase.delete(TABLE, "$COL_ID = ?", arrayOf(id)) > 0
        }.getOrDefault(false)
        return deleted
    }

    override fun scratch(write: (OutputStream) -> Unit): BinScratch {
        val target = File(payloadDirectory, "scratch-" + UUID.randomUUID() + ".bin")
        var bytes = 0L
        try {
            target.outputStream().use { output ->
                val counting = CountingOutputStream(output)
                write(counting)
                counting.flush()
                bytes = counting.count
            }
        } catch (error: Exception) {
            target.delete()
            throw error
        }
        return object : BinScratch {
            override val bytes: Long = bytes

            override fun keepAs(id: String) {
                val destination = File(payloadDirectory, id + PAYLOAD_SUFFIX)
                if (destination.exists()) destination.delete()
                if (!target.renameTo(destination)) {
                    target.copyTo(destination, overwrite = true)
                    target.delete()
                }
            }

            override fun discard() {
                target.delete()
            }
        }
    }

    override fun read(id: String): InputStream =
        FileInputStream(File(payloadDirectory, id + PAYLOAD_SUFFIX))

    override fun removePayload(id: String): Boolean {
        val file = File(payloadDirectory, id + PAYLOAD_SUFFIX)
        return file.delete()
    }

    /** Drops payload files the index does not know about, after a crash mid-write. */
    fun removeOrphans(knownIds: Set<String>) {
        payloadDirectory.listFiles()?.forEach { file ->
            val name = file.name
            if (!name.endsWith(PAYLOAD_SUFFIX)) {
                // A scratch file from a run that was killed before it finished.
                if (name.startsWith("scratch-")) file.delete()
                return@forEach
            }
            val id = name.removeSuffix(PAYLOAD_SUFFIX)
            if (id !in knownIds) file.delete()
        }
    }

    private class CountingOutputStream(private val inner: OutputStream) : OutputStream() {
        var count = 0L

        override fun write(b: Int) {
            inner.write(b)
            count++
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            inner.write(b, off, len)
            count += len
        }

        override fun flush() = inner.flush()

        override fun close() = inner.close()
    }

    private inline fun <reified T : Enum<T>> enumOf(value: String?, fallback: T): T =
        enumValues<T>().firstOrNull { it.name == value } ?: fallback

    private companion object {
        const val DATABASE_NAME = "bin.db"
        const val DATABASE_VERSION = 1
        const val TABLE = "bin_items"
        const val COL_ID = "id"
        const val COL_NAME = "name"
        const val COL_FOLDER = "original_folder"
        const val COL_PATH = "original_path"
        const val COL_KIND = "kind"
        const val COL_DELETED_AT = "deleted_at"
        const val COL_ORIGINAL_BYTES = "original_bytes"
        const val COL_STORED_BYTES = "stored_bytes"
        const val COL_STORAGE = "storage"
        const val COL_TRIGGER = "trigger"
        const val PAYLOAD_DIRECTORY = "bin"
        const val PAYLOAD_SUFFIX = ".payload"
    }
}

/**
 * The user's bin settings, kept where the app's other small preferences live so
 * they survive a restart without a database of their own.
 */
class BinPolicyStore(context: Context) {

    private val preferences =
        context.applicationContext.getSharedPreferences("bin-policy", Context.MODE_PRIVATE)

    fun read(): BinPolicy = BinPolicy(
        enabled = preferences.getBoolean(KEY_ENABLED, false),
        retentionDays = preferences.getInt(KEY_RETENTION, 7),
        cutCountsAsDelete = preferences.getBoolean(KEY_CUT, false),
        editCountsAsDelete = preferences.getBoolean(KEY_EDIT, false),
    )

    /** Whether the one-time introduction has been shown. */
    fun introSeen(): Boolean = preferences.getBoolean(KEY_INTRO, false)

    fun markIntroSeen() {
        preferences.edit().putBoolean(KEY_INTRO, true).apply()
    }

    fun write(policy: BinPolicy) {
        preferences.edit()
            .putBoolean(KEY_ENABLED, policy.enabled)
            .putInt(KEY_RETENTION, policy.retentionDays)
            .putBoolean(KEY_CUT, policy.cutCountsAsDelete)
            .putBoolean(KEY_EDIT, policy.editCountsAsDelete)
            .apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_RETENTION = "retention-days"
        const val KEY_CUT = "cut-counts"
        const val KEY_EDIT = "edit-counts"
        const val KEY_INTRO = "intro-seen"
    }
}
