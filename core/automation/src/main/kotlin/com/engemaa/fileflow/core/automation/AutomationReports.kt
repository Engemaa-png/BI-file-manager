package com.engemaa.fileflow.core.automation

/**
 * What a rule has done lately, added up.
 *
 * One run answers "what happened just now". A month of runs answers the question a
 * person actually asks: is this rule working, and if not, what keeps going wrong.
 * The totals come from the run records that are already kept, so nothing new is
 * measured and nothing is guessed: if a run is not in the list, it is not in the
 * numbers.
 */
object AutomationReports {

    /** One rule's totals over the runs given. */
    data class Totals(
        val ruleId: String,
        val ruleName: String,
        val runs: Int,
        val matched: Int,
        val done: Int,
        val refused: Int,
        val lastRunAt: Long,
        /** The refusal seen most often, when anything was refused. */
        val commonRefusal: String?,
    ) {
        /** Files that worked, as a share of the files the rule acted on. */
        val successRate: Int
            get() = if (done + refused == 0) 0 else (done * 100) / (done + refused)
    }

    /**
     * One total per rule, newest rule first, in the words the screen shows.
     *
     * Refusals are counted per file action rather than per file, which is why the
     * rate is of actions and not of files: a rule that moves and tags says two
     * things about the same file, and both can go wrong separately.
     */
    fun of(runs: List<AutomationRun>): List<Totals> = runs
        .groupBy { it.ruleId }
        .map { (ruleId, ofRule) ->
            val items = ofRule.flatMap { it.items }
            Totals(
                ruleId = ruleId,
                ruleName = ofRule.first().ruleName,
                runs = ofRule.size,
                matched = ofRule.sumOf { it.matched },
                done = items.count { it.ok },
                refused = items.count { !it.ok },
                lastRunAt = ofRule.maxOf { it.startedAt },
                commonRefusal = items.filter { !it.ok }
                    .groupingBy { it.outcome }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key,
            )
        }
        .sortedByDescending { it.lastRunAt }

    /** One line for a rule's totals, or the plain truth when there is nothing to add up. */
    fun summary(totals: Totals): String {
        if (totals.runs == 0) return "No runs yet."
        val runs = totals.runs.toString() + (if (totals.runs == 1) " run" else " runs")
        if (totals.done + totals.refused == 0) {
            return runs + ", nothing matched."
        }
        val base = runs + ", " + totals.matched + " matched, " + totals.done + " done, " +
            totals.refused + " refused (" + totals.successRate + "% of actions worked)"
        val common = totals.commonRefusal
        return if (common == null) base else base + ". Most often refused because: " + common
    }
}
