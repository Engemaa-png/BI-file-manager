package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationHealthTest {

    private fun rule() = AutomationRule(
        id = "rule-1",
        name = "Tidy",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
        actions = listOf(Actions.moveToBin()),
    )

    private fun run(
        matched: Int = 1,
        state: RunState = RunState.SUCCEEDED,
        unreadable: List<String> = emptyList(),
        finishedAt: Long? = 2000L,
        items: List<RunItem> = listOf(RunItem("/a.apk", "moveToBin", RunOutcome.InBin, true)),
    ) = AutomationRun(
        id = "run-" + matched + state.name,
        ruleId = "rule-1",
        ruleName = "Tidy",
        ruleSchemaVersion = 1,
        startedAt = 1000L,
        finishedAt = finishedAt,
        state = state,
        looked = matched,
        unreadable = unreadable,
        items = items,
    )

    @Test
    fun `a healthy rule with a clean last run says nothing`() {
        assertEquals(emptyList<HealthNote>(), AutomationHealth.of(rule(), listOf(run())))
    }

    @Test
    fun `a rule that has never run says so`() {
        assertEquals(listOf(HealthNote.NotRunYet), AutomationHealth.of(rule(), emptyList()))
    }

    @Test
    fun `a rule that no longer passes its own checks says which check`() {
        val broken = rule().copy(actions = emptyList())
        val lines = AutomationHealth.of(broken, listOf(run()))
        assertTrue(lines.any { it is HealthNote.FailsItsOwnChecks })
    }

    @Test
    fun `a folder that could not be read is reported from the last run`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(run(matched = 0, unreadable = listOf("/closed"))),
        )
        assertTrue(lines.contains(HealthNote.FoldersUnreadable(1)))
    }

    @Test
    fun `a run that never finished is reported`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(run(finishedAt = null, state = RunState.NEEDS_REVIEW)),
        )
        assertTrue(lines.contains(HealthNote.StoppedBeforeFinishing(1, 1)))
    }

    @Test
    fun `repeated failures are reported once, in one line`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(
                run(state = RunState.FAILED, items = listOf(RunItem("/a", "moveToBin", RunOutcome.Refused(RefusalReason.DeleteFailed), false))),
                run(state = RunState.FAILED, items = listOf(RunItem("/b", "moveToBin", RunOutcome.Refused(RefusalReason.DeleteFailed), false))),
            ),
        )
        assertEquals(1, lines.count { it == HealthNote.RecentRunsAllFailed(2) })
    }

    @Test
    fun `a rule that suddenly matches nothing is worth a line`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(
                run(matched = 0, items = emptyList()),
                run(
                    matched = 12,
                    items = (1..12).map { RunItem("/f$it.apk", "moveToBin", RunOutcome.InBin, true) },
                ),
            ),
        )
        assertTrue(lines.contains(HealthNote.MatchedNothingAfter(12)))
    }

    @Test
    fun `another rule's runs are not read as this rule's history`() {
        val other = run().copy(ruleId = "rule-2", state = RunState.FAILED)
        assertEquals(emptyList<HealthNote>(), AutomationHealth.of(rule(), listOf(other, run())))
    }
}
