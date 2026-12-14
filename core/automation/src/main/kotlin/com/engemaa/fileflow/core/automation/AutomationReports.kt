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
        /** How long a run takes on average, from the runs that finished. Zero when none did. */
        val averageMillis: Long = 0L,
        /** Runs that finished with nothing refused. */
        val cleanRuns: Int = 0,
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
                averageMillis = ofRule.mapNotNull { run ->
                    run.finishedAt?.let { finished -> (finished - run.startedAt).coerceAtLeast(0L) }
                }.averageOrNull(),
                cleanRuns = ofRule.count { run ->
                    run.state == RunState.SUCCEEDED && run.finishedAt != null
                },
            )
        }
        .sortedByDescending { it.lastRunAt }

    private fun List<Long>.averageOrNull(): Long =
        if (isEmpty()) 0L else (sum() / size)

    /** A duration in the words a person reads: 1.2 s rather than 1234 ms. */
    fun duration(millis: Long): String = when {
        millis <= 0L -> ""
        millis < 1_000L -> millis.toString() + " ms"
        millis < 60_000L -> String.format("%.1f s", millis / 1000.0)
        else -> (millis / 60_000L).toString() + " min"
    }

    /** One line for a rule's totals, or the plain truth when there is nothing to add up. */
    fun summary(totals: Totals): String {
        if (totals.runs == 0) return "No runs yet."
        val runs = totals.runs.toString() + (if (totals.runs == 1) " run" else " runs")
        if (totals.done + totals.refused == 0) {
            return runs + ", nothing matched."
        }
        val base = runs + ", " + totals.matched + " matched, " + totals.done + " done, " +
            totals.refused + " refused (" + totals.successRate + "% of actions worked)" +
            if (totals.cleanRuns > 0) ", " + totals.cleanRuns + " finished cleanly" else ""
        val time = duration(totals.averageMillis).let {
            if (it.isEmpty()) "" else ". About " + it + " a run"
        }
        val common = totals.commonRefusal
        return base + time + (if (common == null) "" else ". Most often refused because: " + common)
    }
}
