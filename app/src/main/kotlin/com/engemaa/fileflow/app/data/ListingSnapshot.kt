package com.engemaa.fileflow.app.data

import com.engemaa.fileflow.core.model.StorageFile
import org.json.JSONArray
import org.json.JSONObject

/**
 * How a folder's last reading is written down and read back.
 *
 * Kept apart from the store so the shape can be tested without a device: what is
 * written here has to survive a restart, and a field lost on the way back would
 * show a file with no size or a folder that looks like a file.
 */
object ListingSnapshot {

    fun encode(files: List<StorageFile>, readAt: Long): String {
        val array = JSONArray()
        files.forEach { file ->
            array.put(
                JSONObject().apply {
                    put("id", file.id)
                    put("name", file.name)
                    file.parentId?.let { put("parentId", it) }
                    put("dir", file.isDirectory)
                    file.size?.let { put("size", it) }
                    file.modifiedAt?.let { put("modified", it) }
                    file.mimeType?.let { put("mime", it) }
                    put("provider", file.providerId)
                },
            )
        }
        return JSONObject().apply {
            put("readAt", readAt)
            put("files", array)
        }.toString()
    }

    /** The files and when they were read, or null when the text is not a snapshot. */
    fun decode(text: String): Pair<List<StorageFile>, Long>? {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return null
        val readAt = json.optLong("readAt", 0L)
        if (readAt <= 0L) return null
        val array = json.optJSONArray("files") ?: return null
        val files = (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { one ->
                val id = one.optString("id").takeIf { it.isNotEmpty() }
                val name = one.optString("name").takeIf { it.isNotEmpty() }
                if (id == null || name == null) {
                    null
                } else {
                    StorageFile(
                        id = id,
                        name = name,
                        parentId = one.optString("parentId").takeIf { it.isNotEmpty() },
                        isDirectory = one.optBoolean("dir", false),
                        size = if (one.has("size")) one.optLong("size") else null,
                        modifiedAt = if (one.has("modified")) one.optLong("modified") else null,
                        mimeType = one.optString("mime").takeIf { it.isNotEmpty() },
                        providerId = one.optString("provider"),
                    )
                }
            }
        }
        return files to readAt
    }
}
