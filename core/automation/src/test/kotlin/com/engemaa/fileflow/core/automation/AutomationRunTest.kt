package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationRunTest {

    private fun item(ok: Boolean, path: String = "a.txt") =
        RunItem(
            path = path,
            action = "rename",
            outcome = if (ok) {
                RunOutcome.Renamed("b.txt")
            } else {
                RunOutcome.Refused(RefusalReason.NameTaken)
            },
            ok = ok,
        )

    @Test
    fun `a run whose items all worked succeeded`() {
        assertEquals(
            RunState.SUCCEEDED,
            AutomationRuns.stateOf(2, listOf(item(true, "a"), item(true, "b"))),
        )
    }

    @Test
    fun `one refusal among successes is partly succeeded, not succeeded`() {
        assertEquals(
            RunState.PARTIALLY_SUCCEEDED,
            AutomationRuns.stateOf(2, listOf(item(true, "a"), item(false, "b"))),
        )
    }

    @Test
    fun `every item refused is a failure`() {
        assertEquals(RunState.FAILED, AutomationRuns.stateOf(1, listOf(item(false))))
    }

    @Test
    fun `nothing matched is a success with nothing done`() {
        assertEquals(RunState.SUCCEEDED, AutomationRuns.stateOf(0, emptyList()))
    }

    @Test
    fun `files matched but nothing recorded needs a look rather than a clean bill`() {
        assertEquals(RunState.NEEDS_REVIEW, AutomationRuns.stateOf(4, emptyList()))
    }

    @Test
    fun `the summary counts files once and says the state`() {
        val run = AutomationRun(
            id = "run-1",
            ruleId = "rule-1",
            ruleName = "Tidy",
            ruleSchemaVersion = AutomationRule.SCHEMA_VERSION,
            startedAt = 1L,
            finishedAt = 2L,
            state = RunState.PARTIALLY_SUCCEEDED,
            items = listOf(
                item(true, "a"),
                item(false, "b"),
                // Two actions on the same file are one file, still counted per result.
                item(true, "a"),
            ),
        )
        assertEquals(2, run.matched)
        assertEquals(2, run.succeeded)
        assertEquals(1, run.failed)
        assertTrue(AutomationRuns.summary(run).contains("partly succeeded"))
    }
}

/** Appended: a run that could not look at any of its folders is not a clean result. */
class AutomationRunUnreadableTest {

    @Test
    fun `every folder refused needs a look rather than reading as nothing matched`() {
        assertEquals(
            RunState.NEEDS_REVIEW,
            AutomationRuns.stateOf(
                matched = 0,
                items = emptyList(),
                unreadable = listOf("/closed"),
                watched = 1,
            ),
        )
        assertEquals(
            RunState.SUCCEEDED,
            AutomationRuns.stateOf(
                matched = 0,
                items = emptyList(),
                unreadable = listOf("/closed"),
                watched = 2,
            ),
        )
    }
}
