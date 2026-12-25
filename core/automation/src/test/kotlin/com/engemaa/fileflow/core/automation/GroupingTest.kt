package com.engemaa.fileflow.core.automation

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keeping one of each set, which is how "keep the newest APK" and "one of each duplicate" work.
 *
 * The point being tested is not only which file survives, but that the ones left behind are
 * visible with a reason: a plan that silently drops files is a plan nobody can approve honestly.
 */
class GroupingTest {

    private val now = Instant.parse("2026-12-25T00:00:00Z")

    private fun file(name: String, ageDays: Long, hash: String? = null) = AutomationFile(
        id = "/d/$name",
        name = name,
        folderPath = "/d",
        size = 10,
        modifiedAt = now.minusSeconds(ageDays * 24 * 3600).toEpochMilli(),
        contentHash = hash,
    )

    private fun rule(grouping: GroupRule?) = AutomationRule(
        id = "r",
        name = "grouped",
        folders = listOf("/d"),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk")))),
        actions = listOf(Actions.moveToBin()),
        grouping = grouping,
    )

    @Test
    fun `a set of one is left alone entirely`() {
        val plan = AutomationPlanner.plan(
            rule(GroupRule(Grouping.ByHash)),
            listOf(file("only.apk", 1, "aaa")),
            now,
        )
        assertEquals(1, plan.files)
        assertTrue(plan.setAside.isEmpty())
    }

    @Test
    fun `one of each duplicate survives and the others are set aside with a reason`() {
        val plan = AutomationPlanner.plan(
            rule(GroupRule(Grouping.ByHash, Keep.OLDEST)),
            listOf(
                file("a.apk", 5, "same"),
                file("b.apk", 3, "same"),
                file("c.apk", 1, "other"),
            ),
            now,
        )
        assertEquals(2, plan.files)
        assertEquals(1, plan.setAside.size)
        assertEquals("b.apk", plan.setAside.single().file.name)
        assertTrue(plan.setAside.single().reason.contains("older"))
        assertEquals("one file was set aside, so it is not in the steps", 2, plan.steps.size)
    }

    @Test
    fun `the newest is the one kept when he asks for it`() {
        val plan = AutomationPlanner.plan(
            rule(GroupRule(Grouping.ByHash, Keep.NEWEST)),
            listOf(file("a.apk", 5, "same"), file("b.apk", 3, "same")),
            now,
        )
        assertEquals(1, plan.files)
        assertEquals("/d/b.apk", plan.steps.single().file.id)
        assertEquals("a.apk", plan.setAside.single().file.name)
    }

    @Test
    fun `a file with no hash is kept, because it cannot be shown to be a copy`() {
        val plan = AutomationPlanner.plan(
            rule(GroupRule(Grouping.ByHash)),
            listOf(file("a.apk", 5, "same"), file("b.apk", 3, "same"), file("c.apk", 1, null)),
            now,
        )
        assertEquals(2, plan.files)
        assertTrue(plan.steps.any { it.file.name == "c.apk" })
    }

    @Test
    fun `grouping by the name before a separator keeps the newest of each series`() {
        val plan = AutomationPlanner.plan(
            rule(GroupRule(Grouping.ByNameBefore("-"), Keep.NEWEST)),
            listOf(
                file("photo-1.apk", 9, null),
                file("photo-2.apk", 2, null),
                file("other-7.apk", 4, null),
            ),
            now,
        )
        assertEquals(2, plan.files)
        assertEquals(
            listOf("other-7.apk", "photo-2.apk"),
            plan.steps.map { it.file.name }.sorted(),
        )
    }

    @Test
    fun `a name without the separator is a set of one`() {
        val plan = AutomationPlanner.plan(
            rule(GroupRule(Grouping.ByNameBefore("-"), Keep.NEWEST)),
            listOf(file("photo.apk", 9, null), file("photo-2.apk", 2, null)),
            now,
        )
        assertEquals(2, plan.files)
    }

    @Test
    fun `no grouping means every match is acted on`() {
        val plan = AutomationPlanner.plan(
            rule(null),
            listOf(file("a.apk", 5, "same"), file("b.apk", 3, "same")),
            now,
        )
        assertEquals(2, plan.files)
        assertTrue(plan.setAside.isEmpty())
    }
}
