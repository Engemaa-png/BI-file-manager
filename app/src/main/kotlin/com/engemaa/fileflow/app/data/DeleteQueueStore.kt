package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.automation.AutomationFile
import com.engemaa.fileflow.core.automation.QueueState
import com.engemaa.fileflow.app.automation.DeleteQueueSink
import com.engemaa.fileflow.core.automation.QueuedForDeletion
import org.json.JSONArray
import org.json.JSONObject

/**
 * The delete queue, kept on the phone.
 *
 * A rule that wants a file deleted puts it here and nothing more: the file stays where it is
 * until he says yes. The queue is a list, small and written whole on every change, because a
 * half-written queue is worse than a slow save - the same reason the rules themselves are
 * kept that way.
 *
 * Refusals are kept separately from the list. Clearing the queue takes the entries away, and
 * the memory of what he refused has to outlive that: a rule that proposes the same file again
 * next run is a rule he stops trusting.
 */
internal class DeleteQueueStore(context: Context) : DeleteQueueSink {

    private val preferences =
        context.applicationContext.getSharedPreferences("delete-queue", Context.MODE_PRIVATE)

    fun read(): List<QueuedForDeletion> {
        val stored = preferences.getString(KEY_QUEUE, null) ?: return emptyList()
        val array = runCatching { JSONArray(stored) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { runCatching { decode(it) }.getOrNull() }
        }
    }

    fun write(queue: List<QueuedForDeletion>) {
        val array = JSONArray()
        queue.forEach { array.put(encode(it)) }
        preferences.edit().putString(KEY_QUEUE, array.toString()).apply()
    }

    /** Adds what a rule wants deleted, leaving anything already there as it is. */
    override fun add(entry: QueuedForDeletion) {
        val queue = read()
        if (queue.any { it.id == entry.id }) return
        if (entry.rejectionKey in rejections()) return
        write(queue + entry)
    }

    /** The files he refused, by [QueuedForDeletion.rejectionKey]. */
    fun rejections(): Set<String> =
        preferences.getStringSet(KEY_REJECTIONS, emptySet())?.toSet() ?: emptySet()

    /** Remembers refusals so the next run does not propose them again. */
    fun remember(keys: Set<String>) {
        if (keys.isEmpty()) return
        preferences.edit()
            .putStringSet(KEY_REJECTIONS, rejections() + keys)
            .apply()
    }

    /** One file's state, or nothing when it is no longer in the queue. */
    fun setState(ids: Set<String>, state: QueueState) {
        val queue = read()
        if (state == QueueState.REJECTED) {
            remember(queue.filter { it.id in ids }.map { it.rejectionKey }.toSet())
        }
        write(queue.map { if (it.id in ids) it.copy(state = state) else it })
    }

    /** Takes the entries away, which is what clearing after an approval does. */
    fun remove(ids: Set<String>) {
        write(read().filterNot { it.id in ids })
    }

    private fun encode(entry: QueuedForDeletion): JSONObject = JSONObject()
        .put(KEY_ID, entry.id)
        .put(KEY_RULE_ID, entry.ruleId)
        .put(KEY_RULE_NAME, entry.ruleName)
        .put(KEY_REASON, entry.reason)
        .put(KEY_STATE, entry.state.name)
        .put(KEY_QUEUED_AT, entry.queuedAt)
        .put(
            KEY_FILE,
            JSONObject()
                .put(KEY_ID, entry.file.id)
                .put(KEY_NAME, entry.file.name)
                .put(KEY_FOLDER, entry.file.folderPath)
                .put(KEY_DIRECTORY, entry.file.isDirectory)
                .put(KEY_SIZE, entry.file.size)
                .put(KEY_MODIFIED, entry.file.modifiedAt ?: -1L),
        )

    private fun decode(json: JSONObject): QueuedForDeletion {
        val file = json.getJSONObject(KEY_FILE)
        val modified = file.optLong(KEY_MODIFIED, -1L)
        return QueuedForDeletion(
            id = json.getString(KEY_ID),
            ruleId = json.optString(KEY_RULE_ID),
            ruleName = json.optString(KEY_RULE_NAME),
            reason = json.optString(KEY_REASON),
            file = AutomationFile(
                id = file.getString(KEY_ID),
                name = file.optString(KEY_NAME),
                folderPath = file.optString(KEY_FOLDER),
                isDirectory = file.optBoolean(KEY_DIRECTORY),
                size = file.optLong(KEY_SIZE),
                modifiedAt = if (modified < 0) null else modified,
            ),
            state = runCatching { QueueState.valueOf(json.optString(KEY_STATE)) }
                .getOrDefault(QueueState.WAITING),
            queuedAt = json.optLong(KEY_QUEUED_AT),
        )
    }

    private companion object {
        const val KEY_QUEUE = "queue"
        const val KEY_REJECTIONS = "rejections"
        const val KEY_ID = "id"
        const val KEY_RULE_ID = "ruleId"
        const val KEY_RULE_NAME = "ruleName"
        const val KEY_REASON = "reason"
        const val KEY_STATE = "state"
        const val KEY_QUEUED_AT = "queuedAt"
        const val KEY_FILE = "file"
        const val KEY_NAME = "name"
        const val KEY_FOLDER = "folder"
        const val KEY_DIRECTORY = "directory"
        const val KEY_SIZE = "size"
        const val KEY_MODIFIED = "modified"
    }
}
