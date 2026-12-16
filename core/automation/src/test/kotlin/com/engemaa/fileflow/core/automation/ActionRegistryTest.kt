package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionRegistryTest {

    @Test
    fun `every action the app ships with has a spec`() {
        val ids = listOf(
            ActionIds.MOVE_TO_BIN,
            ActionIds.DELETE,
            ActionIds.RENAME,
            ActionIds.COPY_TO,
            ActionIds.NOTIFY,
            ActionIds.REPORT,
        )
        ids.forEach { id -> assertNotNull("no spec for " + id, ActionRegistry.specOf(id)) }
    }

    @Test
    fun `only the permanent delete asks for a warning`() {
        val warning = ActionRegistry.all.filter { it.warns }.map { it.id }
        assertEquals(listOf(ActionIds.DELETE), warning)
    }

    @Test
    fun `a copy with no folder is refused`() {
        assertTrue(ActionRegistry.problems(Actions.copyTo("")).isNotEmpty())
    }

    @Test
    fun `a copy folder has to be a full path`() {
        assertTrue(ActionRegistry.problems(Actions.copyTo("Documents")).isNotEmpty())
        assertEquals(emptyList<ActionProblem>(), ActionRegistry.problems(Actions.copyTo("/sdcard/x")))
    }

    @Test
    fun `a rename with an empty pattern is refused and a usable one is not`() {
        assertTrue(ActionRegistry.problems(Actions.rename("  ")).isNotEmpty())
        assertEquals(emptyList<ActionProblem>(), ActionRegistry.problems(Actions.rename("{name}-{n}")))
    }

    @Test
    fun `a rename pattern with a slash is a problem of its own`() {
        assertEquals(
            listOf(ActionProblem.PatternHasSlash),
            ActionRegistry.problems(Actions.rename("{name}/old")),
        )
    }

    @Test
    fun `a report needs a folder and a name`() {
        assertTrue(ActionRegistry.problems(Actions.report("")).isNotEmpty())
        assertEquals(
            emptyList<ActionProblem>(),
            ActionRegistry.problems(Actions.report("/storage/emulated/0/Documents")),
        )
    }

    @Test
    fun `a notification needs nothing at all`() {
        assertEquals(emptyList<ActionProblem>(), ActionRegistry.problems(Actions.notify()))
        assertEquals(
            emptyList<ActionProblem>(),
            ActionRegistry.problems(Actions.notify("Backup", "3 files")),
        )
    }

    @Test
    fun `the two actions with no fields are complete as they are`() {
        assertEquals(emptyList<ActionProblem>(), ActionRegistry.problems(Actions.moveToBin()))
        assertEquals(emptyList<ActionProblem>(), ActionRegistry.problems(Actions.delete()))
    }

    @Test
    fun `an action this version does not know is reported, not dropped`() {
        val unknown = AutomationAction("from-a-later-version")
        assertEquals(
            listOf(ActionProblem.UnknownAction("from-a-later-version")),
            ActionRegistry.problems(unknown),
        )
        assertNull(ActionRegistry.specOf("from-a-later-version"))
    }

    @Test
    fun `a rule holding an unknown action cannot be saved`() {
        val rule = AutomationRule(
            id = "r",
            name = "Later",
            folders = listOf("/sdcard/Download"),
            blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "zip")))),
            actions = listOf(AutomationAction("from-a-later-version")),
        )
        assertTrue(AutomationRules.problems(rule).isNotEmpty())
    }
}
