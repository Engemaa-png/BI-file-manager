package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.LoggedEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.model.OperationLogRules
import com.engemaa.fileflow.feature.browser.pages.HistorySettingsRepository
import com.engemaa.fileflow.feature.browser.ports.OperationHistoryRepository
import com.engemaa.fileflow.feature.browser.pages.keptCount
import org.json.JSONArray
import org.json.JSONObject

/**
 * The record of finished operations, kept in the app's own preferences.
 *
 * It is a list of what the app did, not a journal that can recover an
 * interrupted operation: the app writes it after an operation finished. That
 * keeps the promise small enough to keep.
 */
class OperationHistoryStore(context: Context) :
    OperationHistoryRepository,
    HistorySettingsRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun all(): List<LoggedOperation> = read()

    override fun record(operation: LoggedOperation) {
        // Recording can be turned off without losing what is already there.
        if (!recording()) return
        write(OperationLogRules.withOperation(read(), operation, keep()))
    }

    override fun keep(): Int = keptCount(preferences.getInt(KEY_KEEP, OperationLogRules.MAX_ENTRIES))

    override fun saveKeep(keep: Int) {
        preferences.edit().putInt(KEY_KEEP, keptCount(keep)).apply()
        // Shortening the list takes effect at once rather than at the next operation.
        write(read().take(keptCount(keep)))
    }

    override fun recording(): Boolean = preferences.getBoolean(KEY_RECORDING, true)

    override fun saveRecording(recording: Boolean) {
        preferences.edit().putBoolean(KEY_RECORDING, recording).apply()
    }

    override fun remove(id: String) {
        write(OperationLogRules.without(read(), id))
    }

    private fun read(): List<LoggedOperation> {
        val raw = preferences.getString(KEY_HISTORY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val json = array.optJSONObject(index) ?: return@mapNotNull null
                val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val entries = json.optJSONArray("entries") ?: JSONArray()
                LoggedOperation(
                    id = id,
                    kind = LoggedOperationKind.entries.firstOrNull {
                        it.name == json.optString("kind")
                    } ?: return@mapNotNull null,
                    atMillis = json.optLong("atMillis"),
                    destinationParentId = json.optString("destinationParentId")
                        .takeIf { it.isNotEmpty() },
                    destinationName = json.optString("destinationName")
                        .takeIf { it.isNotEmpty() },
                    madeFolder = json.optBoolean("madeFolder"),
                    heldUntil = json.optLong("heldUntil").takeIf { it > 0L },
                    // Rows written before the record kept facts carry a finished sentence.
                    legacySummary = json.optString("summary").takeIf { it.isNotEmpty() },
                    saved = json.optBoolean("saved"),
                    hidden = json.optBoolean("hidden"),
                    entries = (0 until entries.length()).mapNotNull { entryIndex ->
                        val entry = entries.optJSONObject(entryIndex) ?: return@mapNotNull null
                        LoggedEntry(
                            fileId = entry.optString("fileId").takeIf { it.isNotEmpty() },
                            name = entry.optString("name"),
                            originalParentId = entry.optString("originalParentId")
                                .takeIf { it.isNotEmpty() },
                            originalName = entry.optString("originalName")
                                .takeIf { it.isNotEmpty() },
                            previousText = entry.optString("previousText")
                                .takeIf { it.isNotEmpty() },
                            replacedPlaces = entry.optInt("replacedPlaces"),
                            fromPath = entry.optString("fromPath").takeIf { it.isNotEmpty() },
                            toPath = entry.optString("toPath").takeIf { it.isNotEmpty() },
                        )
                    },
                )
            }
        } catch (broken: Exception) {
            emptyList()
        }
    }

    private fun write(history: List<LoggedOperation>) {
        val array = JSONArray()
        history.forEach { operation ->
            val entries = JSONArray()
            operation.entries.forEach { entry ->
                entries.put(
                    JSONObject()
                        .put("fileId", entry.fileId ?: "")
                        .put("name", entry.name)
                        .put("originalParentId", entry.originalParentId ?: "")
                        .put("originalName", entry.originalName ?: "")
                        .put("previousText", entry.previousText ?: "")
                        .put("replacedPlaces", entry.replacedPlaces)
                        .put("fromPath", entry.fromPath ?: "")
                        .put("toPath", entry.toPath ?: ""),
                )
            }
            array.put(
                JSONObject()
                    .put("id", operation.id)
                    .put("kind", operation.kind.name)
                    .put("atMillis", operation.atMillis)
                    .put("destinationParentId", operation.destinationParentId ?: "")
                    .put("destinationName", operation.destinationName ?: "")
                    .put("madeFolder", operation.madeFolder)
                    .put("heldUntil", operation.heldUntil ?: 0L)
                    .put("saved", operation.saved)
                    .put("hidden", operation.hidden)
                    .put("entries", entries),
            )
        }
        preferences.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_history"
        const val KEY_HISTORY = "history"
        const val KEY_KEEP = "keep"
        const val KEY_RECORDING = "recording"
    }
}
