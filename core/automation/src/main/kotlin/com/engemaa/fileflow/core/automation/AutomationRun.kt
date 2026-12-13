package com.engemaa.fileflow.core.automation

/**
 * A run of a rule, kept after it finished.
 *
 * A result shown once and then thrown away cannot answer the question he will ask
 * later: what did this rule do last Tuesday, and which file did it refuse. The
 * record holds the rule's name and its schema version as they were at the start,
 * because a rule can be edited or deleted and its past runs still happened.
 *
 * Nothing here holds file contents, and no path is treated as a permanent identity
 * for a file: a path is what the run saw at the time.
 */
data class AutomationRun(
    val id: String,
    val ruleId: String,
    val ruleName: String,
    /** The rule schema the run was made with, so an old record can be read later. */
    val ruleSchemaVersion: Int,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val state: RunState = RunState.RUNNING,
    /** How many files the walk looked at, matched or not. */
    val looked: Int = 0,
    /** Folders the run was not allowed to look inside, so it never saw their files. */
    val unreadable: List<String> = emptyList(),
    val items: List<RunItem> = emptyList(),
) {
    /** Files the rule acted on, counted once each however many actions ran. */
    val matched: Int get() = items.map { it.path }.distinct().size

    val succeeded: Int get() = items.count { it.ok }

    val failed: Int get() = items.count { !it.ok }
}

/** One thing that happened to one file, or one thing that was refused. */
data class RunItem(
    val path: String,
    val action: String,
    val outcome: String,
    val ok: Boolean,
)

/**
 * How a run ended.
 *
 * [PARTIALLY_SUCCEEDED] is a state of its own rather than a kind of success: a run
 * that moved 19 files and refused 1 is not a run that worked, and saying so is the
 * whole point of keeping per-file results.
 */
enum class RunState {
    RUNNING,
    SUCCEEDED,
    PARTIALLY_SUCCEEDED,
    FAILED,
    CANCELLED,
    NEEDS_REVIEW,
}

object AutomationRuns {

    /**
     * The state the recorded items add up to.
     *
     * A run that matched files but recorded nothing about them is [RunState.NEEDS_REVIEW]
     * rather than a success: it means the record is incomplete, and claiming a clean run
     * from an incomplete record is the one answer that could hide a failure.
     */
    fun stateOf(
        matched: Int,
        items: List<RunItem>,
        unreadable: List<String> = emptyList(),
        watched: Int = 0,
    ): RunState {
        if (items.isEmpty()) {
            // Every folder refused is not a run that found nothing: it is a run that
            // was never allowed to look, and a permission problem must not read as a
            // clean result.
            if (watched > 0 && unreadable.size >= watched) return RunState.NEEDS_REVIEW
            return if (matched == 0) RunState.SUCCEEDED else RunState.NEEDS_REVIEW
        }
        val ok = items.count { it.ok }
        return when {
            ok == items.size -> RunState.SUCCEEDED
            ok == 0 -> RunState.FAILED
            else -> RunState.PARTIALLY_SUCCEEDED
        }
    }

    /** One line for a list: what happened, in the numbers a person cares about. */
    fun summary(run: AutomationRun): String {
        val state = when (run.state) {
            RunState.RUNNING -> "still running"
            RunState.SUCCEEDED -> "succeeded"
            RunState.PARTIALLY_SUCCEEDED -> "partly succeeded"
            RunState.FAILED -> "failed"
            RunState.CANCELLED -> "cancelled"
            RunState.NEEDS_REVIEW -> "needs a look"
        }
        if (run.items.isEmpty() && run.state == RunState.SUCCEEDED) {
            return "Nothing matched, so nothing was done"
        }
        val folders = if (run.unreadable.isEmpty()) {
            ""
        } else {
            ", " + run.unreadable.size + (if (run.unreadable.size == 1) " folder" else " folders") +
                " could not be read"
        }
        return run.matched.toString() + (if (run.matched == 1) " file, " else " files, ") +
            run.succeeded + " done, " + run.failed + " refused: " + state + folders
    }
}
