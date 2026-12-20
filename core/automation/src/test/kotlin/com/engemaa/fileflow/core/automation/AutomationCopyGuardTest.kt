package com.engemaa.fileflow.core.automation

import org.junit.Assert.assertFalse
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
        actions = listOf(Actions.copyTo(destination)),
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
        assertTrue(problems.first() is RuleProblem.CopyIntoWatchedFolder)
    }
}

class CopyOnceTest {

    private val rule = AutomationRule(
        id = "rule-1",
        name = "Copy once",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "zip")))),
        actions = listOf(Actions.copyTo("/storage/emulated/0/Documents")),
        copyOnce = true,
    )

    @Test
    fun `a file this rule already copied is refused`() {
        val memory = CopyMemory().record("rule-1", "abc")
        assertTrue(AutomationCopyGuard.alreadyCopied(rule, "abc", memory))
    }

    @Test
    fun `a file it has not copied is allowed`() {
        val memory = CopyMemory().record("rule-1", "abc")
        assertFalse(AutomationCopyGuard.alreadyCopied(rule, "def", memory))
    }

    @Test
    fun `another rule's memory does not count`() {
        val memory = CopyMemory().record("rule-2", "abc")
        assertFalse(AutomationCopyGuard.alreadyCopied(rule, "abc", memory))
    }

    @Test
    fun `when the rule allows repeats there is no check at all`() {
        val memory = CopyMemory().record("rule-1", "abc")
        assertFalse(AutomationCopyGuard.alreadyCopied(rule.copy(copyOnce = false), "abc", memory))
    }

    @Test
    fun `a file whose hash nobody knows is copied`() {
        assertFalse(AutomationCopyGuard.alreadyCopied(rule, null, CopyMemory()))
    }

    @Test
    fun `recording the same hash twice keeps one entry`() {
        val memory = CopyMemory().record("rule-1", "abc").record("rule-1", "abc")
        assertTrue(memory.entries["rule-1"]?.size == 1)
    }

    @Test
    fun `the memory keeps the newest entries and drops the oldest past the cap`() {
        var memory = CopyMemory()
        repeat(CopyMemory.MAX_PER_RULE + 5) { index -> memory = memory.record("rule-1", "h" + index) }
        val kept = memory.entries.getValue("rule-1")
        assertTrue(kept.size == CopyMemory.MAX_PER_RULE)
        assertTrue(kept.first() == "h5")
        assertTrue(kept.last() == "h" + (CopyMemory.MAX_PER_RULE + 4))
    }

    @Test
    fun `forgetting a rule clears only that rule`() {
        val memory = CopyMemory().record("rule-1", "a").record("rule-2", "b").forget("rule-1")
        assertTrue(memory.entries.containsKey("rule-2"))
        assertTrue(!memory.entries.containsKey("rule-1"))
    }
}
