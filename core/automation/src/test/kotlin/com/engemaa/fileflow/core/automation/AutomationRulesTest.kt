package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationRulesTest {

    private val goodRule = AutomationRule(
        id = "rule-1",
        name = "Old downloads",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(
            ConditionBlock(
                listOf(
                    Condition.Extension(TextComparison.IS, "zip"),
                    Condition.Modified(TimeComparison.OLDER_THAN, 30, AgeUnit.DAYS),
                ),
            ),
        ),
        actions = listOf(Actions.moveToBin()),
    )

    @Test
    fun `a charging rule is a whole rule, with nothing to fill in`() {
        val problems = AutomationRules.problems(goodRule.copy(trigger = AutomationTrigger.OnCharge))

        assertTrue(problems.toString(), problems.isEmpty())
    }

    @Test
    fun `a move with no destination is one problem, not two`() {
        val problems = AutomationRules.problems(
            goodRule.copy(actions = listOf(Actions.moveTo(""))),
        )

        assertEquals(1, problems.size)
        assertEquals(
            RuleProblem.BadAction(
                ActionIds.MOVE_TO,
                ActionProblem.FieldEmpty(ActionIds.DESTINATION),
            ),
            problems.first(),
        )
    }

    @Test
    fun `a rule from a template cannot be switched on before a dry run`() {
        val fromTemplate = goodRule.copy(enabled = true, needsDryRun = true)
        assertTrue(
            AutomationRules.problems(fromTemplate).contains(RuleProblem.NeedsDryRun),
        )

        // Looked at once, it can be switched on; and a rule he wrote is never asked.
        assertTrue(AutomationRules.problems(fromTemplate.copy(needsDryRun = false)).isEmpty())
        assertTrue(AutomationRules.problems(goodRule).isEmpty())
        // Switched off, the dry run can wait.
        assertTrue(AutomationRules.problems(fromTemplate.copy(enabled = false)).isEmpty())
    }

    @Test
    fun `a duplicate is a switched-off rule of its own`() {
        val original = AutomationRule(
            id = "rule-1",
            name = "Tidy",
            enabled = true,
            folders = listOf("/storage/emulated/0/Download"),
            blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
            actions = listOf(Actions.moveToBin()),
        )

        val copy = AutomationRules.duplicated(original)

        assertTrue(copy.id != original.id)
        assertEquals("Tidy (copy)", copy.name)
        assertFalse(copy.enabled)
        assertEquals(original.folders, copy.folders)
        assertEquals(original.blocks, copy.blocks)
        assertEquals(original.actions, copy.actions)
        // The original is left exactly as it was.
        assertTrue(original.enabled)
        assertEquals("Tidy", original.name)
    }

    @Test
    fun `a complete rule has nothing wrong with it`() {
        assertEquals(emptyList<RuleProblem>(), AutomationRules.problems(goodRule))
        assertTrue(AutomationRules.isUsable(goodRule))
    }

    @Test
    fun `a rule with no name is refused`() {
        assertTrue(AutomationRules.problems(goodRule.copy(name = "  ")).isNotEmpty())
    }

    @Test
    fun `a rule with no folders is refused`() {
        assertTrue(AutomationRules.problems(goodRule.copy(folders = emptyList())).isNotEmpty())
    }

    @Test
    fun `a rule with no actions is refused`() {
        assertTrue(AutomationRules.problems(goodRule.copy(actions = emptyList())).isNotEmpty())
    }

    @Test
    fun `an empty block is reported with its number`() {
        val problems = AutomationRules.problems(
            goodRule.copy(blocks = listOf(ConditionBlock(emptyList()))),
        )
        assertTrue(problems.contains(RuleProblem.EmptyBlock(1)))
    }

    @Test
    fun `a rename pattern with a slash is refused`() {
        val problems = AutomationRules.problems(
            goodRule.copy(actions = listOf(Actions.rename("{name}/old"))),
        )
        assertTrue(
            problems.contains(
                RuleProblem.BadAction(ActionIds.RENAME, ActionProblem.PatternHasSlash),
            ),
        )
    }

    @Test
    fun `the existing pattern words are accepted`() {
        assertTrue(AutomationRules.usablePattern("{name}-{n}"))
        assertTrue(AutomationRules.usablePattern("archive-{ext}"))
        assertFalse(AutomationRules.usablePattern("   "))
    }

    @Test
    fun `a looping copy is refused before the rule can be saved`() {
        val problems = AutomationRules.problems(
            goodRule.copy(
                actions = listOf(
                    Actions.copyTo("/storage/emulated/0/Download/Sorted"),
                ),
            ),
        )
        assertTrue(problems.isNotEmpty())
    }

    @Test
    fun `every problem is listed, not just the first`() {
        val problems = AutomationRules.problems(
            AutomationRule(id = "r", name = "", folders = emptyList()),
        )
        assertTrue(problems.size >= 3)
    }
}
