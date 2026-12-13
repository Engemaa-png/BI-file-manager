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
        actions = listOf(AutomationAction.MoveToBin),
    )

    @Test
    fun `a complete rule has nothing wrong with it`() {
        assertEquals(emptyList<String>(), AutomationRules.problems(goodRule))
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
        assertTrue(problems.any { it.contains("Block 1") })
    }

    @Test
    fun `a rename pattern with a slash is refused`() {
        val problems = AutomationRules.problems(
            goodRule.copy(actions = listOf(AutomationAction.Rename("{name}/old"))),
        )
        assertTrue(problems.any { it.contains("pattern") })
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
                    AutomationAction.CopyTo("/storage/emulated/0/Download/Sorted"),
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
