package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationReportsTest {

    private fun run(
        ruleId: String,
        name: String,
        startedAt: Long,
        items: List<RunItem>,
    ) = AutomationRun(
        id = "run-$ruleId-$startedAt",
        ruleId = ruleId,
        ruleName = name,
        ruleSchemaVersion = 1,
        startedAt = startedAt,
        finishedAt = startedAt + 10,
        state = RunState.SUCCEEDED,
        items = items,
    )

    private fun ok(path: String) = RunItem(path, "moveTo", "moved", true)

    private fun no(path: String, why: String) = RunItem(path, "moveTo", why, false)

    @Test
    fun `totals add up per rule, newest rule first`() {
        val totals = AutomationReports.of(
            listOf(
                run("a", "Tidy", 1_000, listOf(ok("/1"), ok("/2"))),
                run("a", "Tidy", 2_000, listOf(ok("/3"), no("/4", "a file with that name is already there"))),
                run("b", "Older", 500, listOf(ok("/5"))),
            ),
        )
        assertEquals(listOf("a", "b"), totals.map { it.ruleId })
        val first = totals.first()
        assertEquals(2, first.runs)
        assertEquals(4, first.matched)
        assertEquals(3, first.done)
        assertEquals(1, first.refused)
        assertEquals(75, first.successRate)
        assertEquals("a file with that name is already there", first.commonRefusal)
    }

    @Test
    fun `the most common refusal is the one named`() {
        val totals = AutomationReports.of(
            listOf(
                run("a", "Tidy", 1_000, listOf(no("/1", "busy"), no("/2", "busy"), no("/3", "gone"))),
            ),
        ).single()
        assertEquals("busy", totals.commonRefusal)
    }

    @Test
    fun `a rule with runs but nothing matched says so instead of dividing by nothing`() {
        val totals = AutomationReports.of(
            listOf(run("a", "Tidy", 1_000, emptyList())),
        ).single()
        assertEquals(0, totals.successRate)
        assertTrue(AutomationReports.summary(totals).contains("nothing matched"))
    }

    @Test
    fun `the summary line carries the numbers a person asks for`() {
        val totals = AutomationReports.of(
            listOf(run("a", "Tidy", 1_000, listOf(ok("/1"), no("/2", "busy")))),
        ).single()
        val line = AutomationReports.summary(totals)
        assertTrue(line.contains("1 run"))
        assertTrue(line.contains("1 done"))
        assertTrue(line.contains("1 refused"))
        assertTrue(line.contains("50% of actions worked"))
        assertTrue(line.contains("busy"))
    }
}

/** Appended: how long a run takes, and how many finished cleanly. */
class AutomationReportsDurationTest {

    private fun run(startedAt: Long, durationMillis: Long, state: RunState, ok: Boolean) =
        AutomationRun(
            id = "run-" + startedAt,
            ruleId = "a",
            ruleName = "Tidy",
            ruleSchemaVersion = 1,
            startedAt = startedAt,
            finishedAt = startedAt + durationMillis,
            state = state,
            items = listOf(RunItem("/f", "moveTo", if (ok) "moved" else "refused", ok)),
        )

    @Test
    fun `the average is taken over the runs that finished`() {
        val totals = AutomationReports.of(
            listOf(
                run(1_000, 2_000, RunState.SUCCEEDED, true),
                run(2_000, 4_000, RunState.SUCCEEDED, true),
                // A run that never finished has no duration and is not averaged in.
                AutomationRun(
                    id = "cut-short",
                    ruleId = "a",
                    ruleName = "Tidy",
                    ruleSchemaVersion = 1,
                    startedAt = 3_000,
                    finishedAt = null,
                    state = RunState.NEEDS_REVIEW,
                ),
            ),
        ).single()
        assertEquals(3_000L, totals.averageMillis)
        assertEquals(2, totals.cleanRuns)
    }

    @Test
    fun `a duration reads as seconds once it is past a second`() {
        assertEquals("850 ms", AutomationReports.duration(850))
        assertEquals("1.2 s", AutomationReports.duration(1_234))
        assertEquals("2 min", AutomationReports.duration(120_000))
        assertEquals("", AutomationReports.duration(0))
    }

    @Test
    fun `the summary carries the time and the clean runs`() {
        val totals = AutomationReports.of(
            listOf(run(1_000, 1_500, RunState.SUCCEEDED, true)),
        ).single()
        val line = AutomationReports.summary(totals)
        assertTrue(line.contains("1 finished cleanly"))
        assertTrue(line.contains("About 1.5 s a run"))
    }
}
