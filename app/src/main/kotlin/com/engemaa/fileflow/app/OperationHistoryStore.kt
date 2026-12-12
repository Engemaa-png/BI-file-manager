package com.engemaa.fileflow.app

import android.content.Context
import com.engemaa.fileflow.core.model.LoggedEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.model.OperationLogRules
import com.engemaa.fileflow.feature.browser.OperationHistoryRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * The record of finished operations, kept in the app's own preferences.
 *
 * It is a list of what the app did, not a journal that can recover an
 * interrupted operation: the app writes it after an operation finished. That
 * keeps the promise small enough to keep.
 */
class OperationHistoryStore(context: Context) : OperationHistoryRepository {

    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    override fun all(): List<LoggedOperation> = read()

    override fun record(operation: LoggedOperation) {
        write(OperationLogRules.withOperation(read(), operation))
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
                    summary = json.optString("summary"),
                    atMillis = json.optLong("atMillis"),
                    destinationParentId = json.optString("destinationParentId")
                        .takeIf { it.isNotEmpty() },
                    entries = (0 until entries.length()).mapNotNull { entryIndex ->
                        val entry = entries.optJSONObject(entryIndex) ?: return@mapNotNull null
                        LoggedEntry(
                            fileId = entry.optString("fileId").takeIf { it.isNotEmpty() },
                            name = entry.optString("name"),
                            originalParentId = entry.optString("originalParentId")
                                .takeIf { it.isNotEmpty() },
                            originalName = entry.optString("originalName")
                                .takeIf { it.isNotEmpty() },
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
                        .put("originalName", entry.originalName ?: ""),
                )
            }
            array.put(
                JSONObject()
                    .put("id", operation.id)
                    .put("kind", operation.kind.name)
                    .put("summary", operation.summary)
                    .put("atMillis", operation.atMillis)
                    .put("destinationParentId", operation.destinationParentId ?: "")
                    .put("entries", entries),
            )
        }
        preferences.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    private companion object {
        const val PREFERENCES_NAME = "catfe_history"
        const val KEY_HISTORY = "history"
    }
}
