package com.engemaa.fileflow.core.automation

/**
 * The things about a rule that are worth a second look.
 *
 * A rule runs in the background, so the only way a person finds out it has been
 * failing for a week is if something says so. These are the states worth saying:
 * the rule no longer passes its own checks, a folder it needs can no longer be
 * read, the last runs did not finish cleanly, or it suddenly matched nothing when
 * it used to match plenty.
 *
 * Nothing here changes a rule or stops it. It says what it sees, in the words the
 * screen shows, and leaves the decision where it belongs.
 */
object AutomationHealth {

    /** How many recent runs are looked at, newest first. */
    const val RUNS_LOOKED_AT = 3

    fun of(rule: AutomationRule, runs: List<AutomationRun>): List<String> {
        val lines = mutableListOf<String>()

        val problems = AutomationRules.problems(rule)
        if (problems.isNotEmpty()) {
            lines += "This rule no longer passes its own checks: " + problems.first()
        }

        val recent = runs.filter { it.ruleId == rule.id }.take(RUNS_LOOKED_AT)
        if (recent.isEmpty()) {
            lines += "It has not run yet."
            return lines
        }

        val latest = recent.first()
        if (latest.unreadable.isNotEmpty()) {
            lines += "The last run could not read " + latest.unreadable.size +
                (if (latest.unreadable.size == 1) " folder" else " folders") +
                ", so nothing in " + (if (latest.unreadable.size == 1) "it" else "them") +
                " was looked at."
        }

        val unfinished = recent.count { it.finishedAt == null }
        if (unfinished > 0) {
            lines += unfinished.toString() + " of the last " + recent.size +
                (if (recent.size == 1) " run" else " runs") +
                " stopped before finishing. The app was most likely closed while it was going."
        }

        val failed = recent.count {
            it.state == RunState.FAILED || it.state == RunState.PARTIALLY_SUCCEEDED
        }
        if (failed == recent.size && recent.size > 1) {
            lines += "The last " + recent.size + " runs all had files they could not do."
        } else if (failed == 1 && latest.state == RunState.FAILED) {
            lines += "The last run failed."
        }

        // A rule that used to match and now matches nothing is usually a renamed
        // folder or a condition that no longer fits, not an empty folder.
        val previous = recent.getOrNull(1)
        if (previous != null && previous.matched > 0 && latest.matched == 0) {
            lines += "It matched nothing last time, after matching " + previous.matched +
                (if (previous.matched == 1) " file" else " files") + " the run before."
        }

        return lines
    }
}
