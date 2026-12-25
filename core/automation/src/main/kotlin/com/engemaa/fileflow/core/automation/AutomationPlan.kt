package com.engemaa.fileflow.core.automation

import java.time.Instant

/**
 * What a rule would do, decided without doing any of it.
 *
 * The document's shape: a rule becomes a plan, the plan is what he approves, and the executor
 * runs the plan and nothing else. That is the only way the promise of a preview can be true -
 * if the runner could decide something of its own on the way, the preview would be a different
 * program from the one that runs.
 *
 * The plan is made from a list of files rather than from the device, so a test, the "test
 * data" button and a real run all go through this one path and cannot disagree.
 */
data class PlannedStep(
    /** What would happen, by its action id. */
    val action: String,
    /** To which file. */
    val file: AutomationFile,
    /** Where it would land, for a move, a copy or a rename. Null when it stays where it is. */
    val to: String? = null,
    /** Why it was picked, in the words the screen shows on the row. */
    val reason: String = "",
)

data class AutomationPlan(
    val ruleId: String,
    val steps: List<PlannedStep> = emptyList(),
    /** Files the rule looked at and left alone, so a preview can say how many it did not take. */
    val leftAlone: Int = 0,
    /** Whether a limit cut the list short, which the screen has to say rather than hide. */
    val truncated: Boolean = false,
    /**
     * Places two steps would land on at once.
     *
     * A name collision is not a reason to refuse the whole rule: it is a line he has to see
     * before approving, because the second file would otherwise take the first one's name.
     */
    val collisions: List<String> = emptyList(),
) {
    /** How many files the plan touches. */
    val files: Int get() = steps.map { it.file.id }.distinct().size

    /** How much it would move or remove, which is the number a preview leads with. */
    val bytes: Long get() = steps.map { it.file }.distinctBy { it.id }.sumOf { it.size }

    val isEmpty: Boolean get() = steps.isEmpty()
}

object AutomationPlanner {

    /** The most files one plan may touch. A rule that would take more asks first. */
    const val DEFAULT_LIMIT = 500

    /**
     * The plan for [rule] over [files].
     *
     * The conditions are the matcher's, unchanged: a preview that decided differently from the
     * run would be worse than no preview. What is added here is the destination - where a move,
     * a copy or a rename would put the file - and the collisions that would come of it.
     */
    fun plan(
        rule: AutomationRule,
        files: List<AutomationFile>,
        now: Instant = Instant.now(),
        limit: Int = DEFAULT_LIMIT,
    ): AutomationPlan {
        val matched = AutomationMatcher.matching(rule, files, now)
        val taken = matched.take(limit.coerceAtLeast(1))
        val steps = mutableListOf<PlannedStep>()
        val landings = mutableMapOf<String, Int>()
        taken.forEach { file ->
            rule.actions.forEach { action ->
                val to = destination(rule, action, file)
                if (to != null) landings[to] = (landings[to] ?: 0) + 1
                steps += PlannedStep(action = action.id, file = file, to = to)
            }
        }
        return AutomationPlan(
            ruleId = rule.id,
            steps = steps,
            leftAlone = files.size - matched.size,
            truncated = matched.size > taken.size,
            collisions = landings.filterValues { count -> count > 1 }.keys.sorted(),
        )
    }

    /**
     * Where an action would put a file, or null when the file stays where it is.
     *
     * Only the three actions that name a place are answered here. A tag, a favourite or a
     * notification does not move anything, and saying where it "would land" would be noise on
     * every row of a preview.
     */
    private fun destination(
        rule: AutomationRule,
        action: AutomationAction,
        file: AutomationFile,
    ): String? = when (action.id) {
        ActionIds.MOVE_TO, ActionIds.COPY_TO -> {
            val folder = action.value(ActionIds.DESTINATION).trimEnd('/')
            if (folder.isEmpty()) null else folder + "/" + file.name
        }
        // A rename's new name comes from the pattern engine, which needs the file's own text
        // for some of its blocks. That is a read per file, so the preview of a rename shows
        // the count now and the names when the rename preview is built - rather than a plan
        // that reads every file to draw a row.
        ActionIds.RENAME -> null
        else -> null
    }
}
