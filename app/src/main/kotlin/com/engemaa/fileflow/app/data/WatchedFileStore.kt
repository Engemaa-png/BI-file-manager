package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.TrackChange
import com.engemaa.fileflow.core.model.TrackEntry
import com.engemaa.fileflow.core.model.TrackEvent
import com.engemaa.fileflow.feature.browser.ports.WatchedFile
import com.engemaa.fileflow.feature.browser.ports.WatchedFilesRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * The files he follows, kept in the app's own preferences.
 *
 * A small list of facts, not a service: nothing runs in the background. The browser reads it
 * when a place opens, asks the place about each file once, and says what changed.
 */
class WatchedFileStore(context: Context) : WatchedFilesRepository {

    private val prefs = context.applicationContext
        .getSharedPreferences("watched-files", Context.MODE_PRIVATE)

    override fun all(providerId: String): List<WatchedFile> = read()
        .filter { it.providerId == providerId }

    override fun add(file: WatchedFile) {
        val kept = read().filterNot { it.providerId == file.providerId && it.fileId == file.fileId }
        write(kept + file)
    }

    override fun remove(providerId: String, fileId: String) {
        write(read().filterNot { it.providerId == providerId && it.fileId == fileId })
    }

    override fun isWatched(providerId: String, fileId: String): Boolean =
        read().any { it.providerId == providerId && it.fileId == fileId }

    private fun read(): List<WatchedFile> {
        val text = prefs.getString(KEY, null) ?: return emptyList()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val row = array.optJSONObject(index) ?: return@mapNotNull null
            val providerId = row.optString("providerId").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val fileId = row.optString("fileId").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            WatchedFile(
                providerId = providerId,
                fileId = fileId,
                name = row.optString("name"),
                size = if (row.has("size") && !row.isNull("size")) row.optLong("size") else null,
                modifiedAt = if (row.has("modifiedAt") && !row.isNull("modifiedAt")) {
                    row.optLong("modifiedAt")
                } else {
                    null
                },
                parentId = row.optString("parentId").takeIf { it.isNotEmpty() },
                isFolder = row.optBoolean("isFolder"),
                sha = row.optString("sha").takeIf { it.isNotEmpty() },
                log = row.optJSONArray("log")?.let { lines ->
                    (0 until lines.length()).mapNotNull { index ->
                        val line = lines.optJSONObject(index) ?: return@mapNotNull null
                        // A log written by a build that still said "deleted" reads as what
                        // this one can honestly say: it was not there.
                        val saved = line.optString("change")
                        val change = TrackChange.entries.firstOrNull {
                            it.name == if (saved == "DELETED") "NOT_FOUND" else saved
                        } ?: return@mapNotNull null
                        TrackEvent(
                            change = change,
                            id = line.optString("id"),
                            name = line.optString("name"),
                            from = line.optString("from").takeIf { it.isNotEmpty() },
                            to = line.optString("to").takeIf { it.isNotEmpty() },
                            isFolder = line.optBoolean("isFolder"),
                            atMillis = line.optLong("atMillis"),
                        )
                    }
                }.orEmpty(),
                inside = row.optJSONArray("inside")?.let { children ->
                    (0 until children.length()).mapNotNull { index ->
                        val child = children.optJSONObject(index) ?: return@mapNotNull null
                        val id = child.optString("id").takeIf { it.isNotEmpty() }
                            ?: return@mapNotNull null
                        TrackEntry(
                            id = id,
                            name = child.optString("name"),
                            isFolder = child.optBoolean("isFolder"),
                            parentId = child.optString("parentId").takeIf { it.isNotEmpty() },
                            size = if (child.has("size") && !child.isNull("size")) {
                                child.optLong("size")
                            } else {
                                null
                            },
                            modifiedAt = if (child.has("modifiedAt") && !child.isNull("modifiedAt")) {
                                child.optLong("modifiedAt")
                            } else {
                                null
                            },
                        )
                    }
                }.orEmpty(),
            )
        }
    }

    private fun write(files: List<WatchedFile>) {
        val array = JSONArray()
        files.forEach { file ->
            array.put(
                JSONObject().apply {
                    put("providerId", file.providerId)
                    put("fileId", file.fileId)
                    put("name", file.name)
                    put("size", file.size ?: JSONObject.NULL)
                    put("modifiedAt", file.modifiedAt ?: JSONObject.NULL)
                    put("parentId", file.parentId ?: "")
                    put("isFolder", file.isFolder)
                    put("sha", file.sha ?: "")
                    put(
                        "inside",
                        JSONArray().apply {
                            file.inside.forEach { child ->
                                put(
                                    JSONObject().apply {
                                        put("id", child.id)
                                        put("name", child.name)
                                        put("isFolder", child.isFolder)
                                        put("parentId", child.parentId ?: "")
                                        put("size", child.size ?: JSONObject.NULL)
                                        put("modifiedAt", child.modifiedAt ?: JSONObject.NULL)
                                    },
                                )
                            }
                        },
                    )
                    put(
                        "log",
                        JSONArray().apply {
                            file.log.forEach { line ->
                                put(
                                    JSONObject().apply {
                                        put("change", line.change.name)
                                        put("id", line.id)
                                        put("name", line.name)
                                        put("from", line.from ?: "")
                                        put("to", line.to ?: "")
                                        put("isFolder", line.isFolder)
                                        put("atMillis", line.atMillis)
                                    },
                                )
                            }
                        },
                    )
                },
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private companion object {
        const val KEY = "files"
    }
}
