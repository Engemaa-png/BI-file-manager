package com.engemaa.fileflow.app.automation

import android.content.Context
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunState
import org.json.JSONArray
import org.json.JSONObject

/** Where a finished run is kept, so its per-file results survive the app closing. */
internal interface RunRecorder {

    /** The run as it starts, so a run cut short is still a record that it began. */
    fun started(run: AutomationRun)

    /** The run as it ended, with everything it did or refused. */
    fun finished(run: AutomationRun)
}

/**
 * The runs, as JSON in the app's own preferences, newest first.
 *
 * A run is written twice: once when it starts and once when it ends. A run that
 * never gets its second write is still there as RUNNING, which is what the screen
 * shows rather than quietly forgetting that it happened. File contents are never
 * stored, only what was done to which path.
 *
 * The list is capped, oldest gone first: a phone cannot keep every run for ever,
 * and a record nobody can scroll to is not a record. JSON rather than a database
 * because the cap keeps it small and because the whole list is written at once,
 * so a half-written record cannot be read back as a whole one.
 */
internal class AutomationRunStore(context: Context) : RunRecorder {

    private val preferences = context.applicationContext
        .getSharedPreferences("automation-runs", Context.MODE_PRIVATE)

    override fun started(run: AutomationRun) = write(run)

    override fun finished(run: AutomationRun) = write(run)

    /** Adds or replaces one run, then drops whatever is past the cap. */
    private fun write(run: AutomationRun) {
        val runs = read()
        val updated = (listOf(run) + runs.filterNot { it.id == run.id })
            .sortedByDescending { it.startedAt }
            .take(MAX_RUNS)
        val array = JSONArray()
        updated.forEach { array.put(encode(it)) }
        preferences.edit().putString(KEY_RUNS, array.toString()).apply()
    }

    /**
     * Closes the runs that were still going when the app stopped.
     *
     * A run writes itself down twice, at the start and at the end. One that never
     * got its second write was cut short by the app being killed, and the files it
     * reached are exactly the ones in its record: the rest were never touched. It
     * is marked as needing a look rather than left saying it is still running,
     * because nothing is running any more, and rather than called a failure,
     * because some of it may well have happened.
     */
    fun closeOpenRuns(): Int {
        val runs = read()
        val open = runs.filter { it.finishedAt == null && it.state == RunState.RUNNING }
        if (open.isEmpty()) return 0
        val closed = runs.map { run ->
            if (open.any { it.id == run.id }) run.copy(state = RunState.NEEDS_REVIEW) else run
        }
        val array = JSONArray()
        closed.sortedByDescending { it.startedAt }.forEach { array.put(encode(it)) }
        preferences.edit().putString(KEY_RUNS, array.toString()).apply()
        return open.size
    }

    /** The newest runs first, with everything each one did. */
    fun runs(limit: Int = LIST_LIMIT): List<AutomationRun> = read().take(limit)

    /** One run with everything it did, file by file, in the order it happened. */
    fun run(id: String): AutomationRun? = read().firstOrNull { it.id == id }

    private fun read(): List<AutomationRun> {
        val stored = preferences.getString(KEY_RUNS, null) ?: return emptyList()
        val array = runCatching { JSONArray(stored) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { decode(it) }
        }
    }

    private fun encode(run: AutomationRun): JSONObject = JSONObject().apply {
        put("id", run.id)
        put("ruleId", run.ruleId)
        put("ruleName", run.ruleName)
        put("ruleSchema", run.ruleSchemaVersion)
        put("startedAt", run.startedAt)
        run.finishedAt?.let { put("finishedAt", it) }
        put("state", run.state.name)
        put("looked", run.looked)
        put("unreadable", JSONArray(run.unreadable))
        put(
            "items",
            JSONArray().apply {
                run.items.forEach { item ->
                    put(
                        JSONObject()
                            .put("path", item.path)
                            .put("action", item.action)
                            .put("outcome", RunOutcomeJson.encode(item.outcome))
                            .put("ok", item.ok),
                    )
                }
            },
        )
    }

    private fun decode(json: JSONObject): AutomationRun? {
        val id = json.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val items = json.optJSONArray("items")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { item ->
                    RunItem(
                        path = item.optString("path"),
                        action = item.optString("action"),
                        outcome = RunOutcomeJson.decode(item.opt("outcome")),
                        ok = item.optBoolean("ok", false),
                    )
                }
            }
        }.orEmpty()
        return AutomationRun(
            id = id,
            ruleId = json.optString("ruleId"),
            ruleName = json.optString("ruleName"),
            ruleSchemaVersion = json.optInt("ruleSchema", 1),
            startedAt = json.optLong("startedAt", 0L),
            finishedAt = if (json.has("finishedAt")) json.optLong("finishedAt") else null,
            // A state this build does not know is not guessed at: the run needs a look.
            state = RunState.entries.firstOrNull { it.name == json.optString("state") }
                ?: RunState.NEEDS_REVIEW,
            looked = json.optInt("looked", 0),
            unreadable = json.optJSONArray("unreadable")?.let { array ->
                (0 until array.length()).mapNotNull { index ->
                    array.optString(index).takeIf { path -> path.isNotEmpty() }
                }
            }.orEmpty(),
            items = items,
        )
    }

    private companion object {
        const val KEY_RUNS = "runs"
        const val MAX_RUNS = 200
        const val LIST_LIMIT = 50
    }
}
