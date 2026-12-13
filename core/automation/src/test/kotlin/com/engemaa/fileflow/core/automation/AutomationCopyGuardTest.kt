package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationCopyGuardTest {

    private val downloads = "/storage/emulated/0/Download"
    private val documents = "/storage/emulated/0/Documents"

    private fun rule(destination: String, folders: List<String> = listOf(downloads)) = AutomationRule(
        id = "rule-1",
        name = "Tidy downloads",
        folders = folders,
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "zip")))),
        actions = listOf(AutomationAction.CopyTo(destination)),
    )

    @Test
    fun `copying into the watched folder itself is refused`() {
        assertNotNull(AutomationCopyGuard.problem(rule(downloads), downloads))
    }

    @Test
    fun `copying into a subfolder of a watched folder is refused`() {
        val nested = downloads + "/Sorted"
        assertNotNull(AutomationCopyGuard.problem(rule(nested), nested))
    }

    @Test
    fun `a trailing slash does not slip past the guard`() {
        assertNotNull(AutomationCopyGuard.problem(rule(downloads + "/"), downloads + "//"))
    }

    @Test
    fun `a folder outside every watched folder is allowed`() {
        assertNull(AutomationCopyGuard.problem(rule(documents), documents))
    }

    @Test
    fun `a folder that only shares a prefix is allowed`() {
        assertNull(AutomationCopyGuard.problem(rule(downloads + "s"), downloads + "s"))
    }

    @Test
    fun `an empty or relative destination is refused with a reason`() {
        assertNotNull(AutomationCopyGuard.problem(rule("  "), "  "))
        assertNotNull(AutomationCopyGuard.problem(rule("Documents"), "Documents"))
    }

    @Test
    fun `the whole rule reports the looping copy`() {
        val problems = AutomationCopyGuard.problems(rule(downloads + "/Sorted"))
        assertTrue(problems.size == 1)
        assertTrue(problems.first().contains("next run"))
    }
}
