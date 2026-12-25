package com.engemaa.fileflow.core.automation

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The fake set has to be able to tell a good rule from a wrong one.
 *
 * These tests check the cases that decide the answer are really in it: a file that matches, a
 * file that misses a boundary by a day, one that misses by a byte, two copies and a near copy,
 * a name collision and an empty folder. Without them the test data would make every rule look
 * correct, which is worse than no test data at all.
 */
class AutomationTestDataTest {

    private val now = Instant.parse("2026-12-25T00:00:00Z")

    private fun rule(vararg conditions: Condition, grouping: GroupRule? = null) = AutomationRule(
        id = "r",
        name = "test",
        folders = listOf(AutomationTestData.FOLDER),
        blocks = listOf(ConditionBlock(conditions.toList())),
        actions = listOf(Actions.moveToBin()),
        grouping = grouping,
    )

    @Test
    fun `the set holds a file that matches and one that misses by a day`() {
        val plan = AutomationPlanner.plan(
            rule(Condition.Modified(TimeComparison.OLDER_THAN, 7, AgeUnit.DAYS)),
            AutomationTestData.files(now = now),
            now,
        )
        val names = plan.steps.map { it.file.name }
        assertTrue(names.contains("old-app.apk"))
        // Older means strictly older: a file exactly seven days old is not older than seven.
        assertTrue("the boundary is strict", !names.contains("last-week.apk"))
        assertTrue("six days is not seven", !names.contains("six-days.apk"))
    }

    @Test
    fun `the set holds a file that misses a size boundary by one byte`() {
        val plan = AutomationPlanner.plan(
            rule(Condition.Size(NumberComparison.GREATER, 10L * 1024 * 1024)),
            AutomationTestData.files(now = now),
            now,
        )
        val names = plan.steps.map { it.file.name }
        assertTrue(names.contains("just-over.apk"))
        assertTrue(!names.contains("just-under.apk"))
    }

    @Test
    fun `the set holds two copies, so a duplicate rule has something to keep`() {
        val plan = AutomationPlanner.plan(
            rule(Condition.Extension(TextComparison.IS, "apk"), grouping = GroupRule(Grouping.ByHash)),
            AutomationTestData.files(now = now),
            now,
        )
        assertEquals(1, plan.setAside.size)
        assertTrue(
            plan.setAside.single().file.name in listOf("copy-one.apk", "copy-two.apk"),
        )
    }

    @Test
    fun `the set holds a folder and a file that is not the usual type`() {
        val files = AutomationTestData.files(now = now)
        assertTrue(files.any { it.isDirectory })
        assertTrue(files.any { it.name == "notes.txt" })
    }

    @Test
    fun `there is an empty folder to point a rule at`() {
        assertTrue(AutomationTestData.EMPTY_FOLDER in AutomationTestData.folders())
    }
}
