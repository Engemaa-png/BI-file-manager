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
        items: List<RunItem> = listOf(RunItem("/a.apk", "moveToBin", "in the bin", true)),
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
        assertEquals(emptyList<String>(), AutomationHealth.of(rule(), listOf(run())))
    }

    @Test
    fun `a rule that has never run says so`() {
        assertTrue(AutomationHealth.of(rule(), emptyList()).single().contains("has not run yet"))
    }

    @Test
    fun `a rule that no longer passes its own checks says which check`() {
        val broken = rule().copy(actions = emptyList())
        val lines = AutomationHealth.of(broken, listOf(run()))
        assertTrue(lines.any { it.contains("no longer passes its own checks") })
    }

    @Test
    fun `a folder that could not be read is reported from the last run`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(run(matched = 0, unreadable = listOf("/closed"))),
        )
        assertTrue(lines.any { it.contains("could not read 1 folder") })
    }

    @Test
    fun `a run that never finished is reported`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(run(finishedAt = null, state = RunState.NEEDS_REVIEW)),
        )
        assertTrue(lines.any { it.contains("stopped before finishing") })
    }

    @Test
    fun `repeated failures are reported once, in one line`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(
                run(state = RunState.FAILED, items = listOf(RunItem("/a", "moveToBin", "no", false))),
                run(state = RunState.FAILED, items = listOf(RunItem("/b", "moveToBin", "no", false))),
            ),
        )
        assertEquals(1, lines.count { it.contains("all had files they could not do") })
    }

    @Test
    fun `a rule that suddenly matches nothing is worth a line`() {
        val lines = AutomationHealth.of(
            rule(),
            listOf(
                run(matched = 0, items = emptyList()),
                run(
                    matched = 12,
                    items = (1..12).map { RunItem("/f$it.apk", "moveToBin", "in the bin", true) },
                ),
            ),
        )
        assertTrue(lines.any { it.contains("matched nothing last time, after matching 12") })
    }

    @Test
    fun `another rule's runs are not read as this rule's history`() {
        val other = run().copy(ruleId = "rule-2", state = RunState.FAILED)
        assertEquals(emptyList<String>(), AutomationHealth.of(rule(), listOf(other, run())))
    }
}
