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

    fun of(rule: AutomationRule, runs: List<AutomationRun>): List<HealthNote> {
        val lines = mutableListOf<HealthNote>()

        val problems = AutomationRules.problems(rule)
        if (problems.isNotEmpty()) {
            lines += HealthNote.FailsItsOwnChecks(problems.first())
        }

        val recent = runs.filter { it.ruleId == rule.id }.take(RUNS_LOOKED_AT)
        if (recent.isEmpty()) {
            lines += HealthNote.NotRunYet
            return lines
        }

        val latest = recent.first()
        if (latest.unreadable.isNotEmpty()) {
            lines += HealthNote.FoldersUnreadable(latest.unreadable.size)
        }

        val unfinished = recent.count { it.finishedAt == null }
        if (unfinished > 0) {
            lines += HealthNote.StoppedBeforeFinishing(unfinished, recent.size)
        }

        val failed = recent.count {
            it.state == RunState.FAILED || it.state == RunState.PARTIALLY_SUCCEEDED
        }
        if (failed == recent.size && recent.size > 1) {
            lines += HealthNote.RecentRunsAllFailed(recent.size)
        } else if (failed == 1 && latest.state == RunState.FAILED) {
            lines += HealthNote.LastRunFailed
        }

        // A rule that used to match and now matches nothing is usually a renamed
        // folder or a condition that no longer fits, not an empty folder.
        val previous = recent.getOrNull(1)
        if (previous != null && previous.matched > 0 && latest.matched == 0) {
            lines += HealthNote.MatchedNothingAfter(previous.matched)
        }

        return lines
    }
}

/**
 * One thing worth a second look, as a reason rather than a sentence.
 *
 * The words are in the app, in each language: core has no resources and one language
 * would be a guess. Each case carries the counts the sentence needs.
 */
sealed interface HealthNote {

    /** The rule no longer passes its own checks; [problem] is the first one. */
    data class FailsItsOwnChecks(val problem: RuleProblem) : HealthNote

    /** It has never run, so there is nothing to say about how it went. */
    data object NotRunYet : HealthNote

    /** The last run could not read [folders] folder(s). */
    data class FoldersUnreadable(val folders: Int) : HealthNote

    /** [unfinished] of the last [runs] runs stopped before they finished. */
    data class StoppedBeforeFinishing(val unfinished: Int, val runs: Int) : HealthNote

    /** The last [runs] runs all had files they could not handle. */
    data class RecentRunsAllFailed(val runs: Int) : HealthNote

    /** The last run failed. */
    data object LastRunFailed : HealthNote

    /** It matched nothing last time, after matching [files] file(s) the run before. */
    data class MatchedNothingAfter(val files: Int) : HealthNote
}
