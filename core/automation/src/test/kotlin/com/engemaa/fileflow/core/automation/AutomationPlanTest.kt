package com.engemaa.fileflow.core.automation

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a rule would do, decided before it does any of it.
 *
 * The plan is what he approves, so these are the questions the preview has to answer truly:
 * which files, how many, where they would land, and where two of them would land on the same
 * name. The test data he asked for goes through this same function, so a fake set and a real
 * folder cannot produce different answers.
 */
class AutomationPlanTest {

    private val now = Instant.parse("2026-12-25T00:00:00Z")

    private fun file(
        name: String,
        size: Long = 10,
        ageDays: Long = 30,
        folder: String = "/storage/emulated/0/Download",
    ) = AutomationFile(
        id = folder + "/" + name,
        name = name,
        folderPath = folder,
        size = size,
        modifiedAt = now.minusSeconds(ageDays * 24 * 3600).toEpochMilli(),
    )

    private fun rule(
        condition: Condition = Condition.Extension(TextComparison.IS, "apk"),
        action: AutomationAction = AutomationAction(ActionIds.MOVE_TO_BIN),
        age: Long = 7,
    ) = AutomationRule(
        id = "r1",
        name = "Old APKs",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = listOf(
            ConditionBlock(
                listOf(
                    condition,
                    Condition.Modified(TimeComparison.OLDER_THAN, age.toInt(), AgeUnit.DAYS),
                ),
            ),
        ),
        actions = listOf(action),
    )

    @Test
    fun `it plans the files the conditions pick and leaves the rest alone`() {
        val files = listOf(
            file("old.apk", ageDays = 30),
            file("new.apk", ageDays = 2),
            file("notes.pdf", ageDays = 30),
        )
        val plan = AutomationPlanner.plan(rule(), files, now)
        assertEquals(1, plan.files)
        assertEquals("old.apk", plan.steps.first().file.name)
        // The two it left alone are counted, so a preview can say so instead of showing one
        // row and leaving him to wonder where the rest went.
        assertEquals(2, plan.leftAlone)
    }

    @Test
    fun `a file that just misses the age boundary is not taken`() {
        val files = listOf(file("almost.apk", ageDays = 6))
        assertTrue(AutomationPlanner.plan(rule(age = 7), files, now).isEmpty)
    }

    @Test
    fun `two files that would land on the same name are reported`() {
        val files = listOf(
            file("a.apk", folder = "/storage/emulated/0/Download/one"),
            file("a.apk", folder = "/storage/emulated/0/Download/two"),
        )
        val move = AutomationAction(
            ActionIds.MOVE_TO,
            mapOf(ActionIds.DESTINATION to "/storage/emulated/0/Archive"),
        )
        val plan = AutomationPlanner.plan(rule(action = move), files, now)
        assertEquals(2, plan.steps.size)
        assertEquals(listOf("/storage/emulated/0/Archive/a.apk"), plan.collisions)
    }

    @Test
    fun `an empty folder plans nothing`() {
        assertTrue(AutomationPlanner.plan(rule(), emptyList(), now).isEmpty)
    }

    @Test
    fun `a limit cuts the list and says so rather than hiding it`() {
        val files = (1..20).map { file("old$it.apk", ageDays = 30) }
        val plan = AutomationPlanner.plan(rule(), files, now, limit = 5)
        assertEquals(5, plan.steps.size)
        assertTrue("a cut plan says it was cut", plan.truncated)
    }

    @Test
    fun `the size the plan would touch is the size of the files it picked`() {
        val files = listOf(
            file("old.apk", size = 400, ageDays = 30),
            file("older.apk", size = 600, ageDays = 40),
        )
        assertEquals(1_000L, AutomationPlanner.plan(rule(), files, now).bytes)
    }
}
