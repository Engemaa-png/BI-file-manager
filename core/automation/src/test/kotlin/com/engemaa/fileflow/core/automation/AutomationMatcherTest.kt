package com.engemaa.fileflow.core.automation

import java.time.Instant
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationMatcherTest {

    private val now: Instant = Instant.parse("2026-12-13T00:00:00Z")
    private val downloads = "/storage/emulated/0/Download"

    private fun rule(
        folders: List<String> = listOf(downloads),
        includeSubfolders: Boolean = true,
        blocks: List<ConditionBlock>,
        actions: List<AutomationAction> = listOf(AutomationAction.MoveToBin),
    ) = AutomationRule(
        id = "rule-1",
        name = "Old downloads",
        folders = folders,
        includeSubfolders = includeSubfolders,
        blocks = blocks,
        actions = actions,
    )

    private fun file(
        name: String = "note.txt",
        folder: String = downloads,
        size: Long = 100L,
        modifiedAt: Long? = now.minus(1, ChronoUnit.DAYS).toEpochMilli(),
    ) = AutomationFile(
        id = "id-" + name,
        name = name,
        folderPath = folder,
        size = size,
        modifiedAt = modifiedAt,
    )

    private fun block(vararg conditions: Condition, negate: Boolean = false) =
        ConditionBlock(conditions = conditions.toList(), negate = negate)

    @Test
    fun `a file in a watched folder matches`() {
        val rule = rule(blocks = listOf(block(Condition.Extension(TextComparison.IS, "txt"))))
        assertTrue(AutomationMatcher.matches(rule, file(), now))
    }

    @Test
    fun `a file in another folder does not match`() {
        val rule = rule(blocks = listOf(block(Condition.Extension(TextComparison.IS, "txt"))))
        assertFalse(AutomationMatcher.matches(rule, file(folder = "/storage/emulated/0/DCIM"), now))
    }

    @Test
    fun `a file in a subfolder matches only when the rule says so`() {
        val blocks = listOf(block(Condition.Extension(TextComparison.IS, "txt")))
        val deep = file(folder = downloads + "/Invoices")
        assertTrue(AutomationMatcher.matches(rule(blocks = blocks), deep, now))
        assertFalse(
            AutomationMatcher.matches(rule(includeSubfolders = false, blocks = blocks), deep, now),
        )
    }

    @Test
    fun `a folder that only shares a prefix is not inside`() {
        val rule = rule(blocks = listOf(block(Condition.Extension(TextComparison.IS, "txt"))))
        assertFalse(AutomationMatcher.matches(rule, file(folder = downloads + "s"), now))
    }

    @Test
    fun `conditions inside a block are joined by and`() {
        val rule = rule(
            blocks = listOf(
                block(
                    Condition.Extension(TextComparison.IS, "txt"),
                    Condition.Size(NumberComparison.GREATER, 500L),
                ),
            ),
        )
        assertFalse(AutomationMatcher.matches(rule, file(size = 100L), now))
        assertTrue(AutomationMatcher.matches(rule, file(size = 900L), now))
    }

    @Test
    fun `blocks are joined by or`() {
        val rule = rule(
            blocks = listOf(
                block(Condition.Extension(TextComparison.IS, "jpg")),
                block(Condition.Size(NumberComparison.GREATER, 500L)),
            ),
        )
        assertTrue(AutomationMatcher.matches(rule, file(size = 900L), now))
    }

    @Test
    fun `a negated block holds when its conditions do not all hold`() {
        val rule = rule(
            blocks = listOf(
                block(Condition.Extension(TextComparison.IS, "jpg"), negate = true),
            ),
        )
        assertTrue(AutomationMatcher.matches(rule, file(name = "note.txt"), now))
        assertFalse(AutomationMatcher.matches(rule, file(name = "photo.jpg"), now))
    }

    @Test
    fun `a rule with no blocks matches nothing`() {
        val rule = rule(blocks = emptyList())
        assertFalse(AutomationMatcher.matches(rule, file(), now))
    }

    @Test
    fun `a rule with no actions matches nothing`() {
        val rule = rule(
            blocks = listOf(block(Condition.Extension(TextComparison.IS, "txt"))),
            actions = emptyList(),
        )
        assertFalse(AutomationMatcher.matches(rule, file(), now))
    }

    @Test
    fun `an empty block holds nothing`() {
        val rule = rule(blocks = listOf(ConditionBlock(conditions = emptyList())))
        assertFalse(AutomationMatcher.matches(rule, file(), now))
    }

    @Test
    fun `matching keeps the order it was given`() {
        val rule = rule(
            blocks = listOf(block(Condition.Extension(TextComparison.IS, "txt"))),
        )
        val files = listOf(file(name = "b.txt"), file(name = "a.jpg"), file(name = "c.txt"))
        assertEquals(
            listOf("b.txt", "c.txt"),
            AutomationMatcher.matching(rule, files, now).map { it.name },
        )
    }

    @Test
    fun `older than three days means three days back from now`() {
        val rule = rule(
            blocks = listOf(
                block(Condition.Modified(TimeComparison.OLDER_THAN, 3, AgeUnit.DAYS)),
            ),
        )
        val justInside = file(modifiedAt = now.minus(2, ChronoUnit.DAYS).toEpochMilli())
        val justOutside = file(modifiedAt = now.minus(4, ChronoUnit.DAYS).toEpochMilli())
        assertFalse(AutomationMatcher.matches(rule, justInside, now))
        assertTrue(AutomationMatcher.matches(rule, justOutside, now))
    }

    @Test
    fun `older than one month counts calendar months`() {
        val rule = rule(
            blocks = listOf(
                block(Condition.Modified(TimeComparison.OLDER_THAN, 1, AgeUnit.MONTHS)),
            ),
        )
        // 2026-12-13 minus one month is 2026-11-13.
        val inNovember = file(modifiedAt = Instant.parse("2026-11-01T00:00:00Z").toEpochMilli())
        val inDecember = file(modifiedAt = Instant.parse("2026-12-05T00:00:00Z").toEpochMilli())
        assertTrue(AutomationMatcher.matches(rule, inNovember, now))
        assertFalse(AutomationMatcher.matches(rule, inDecember, now))
    }

    @Test
    fun `a file with no date never satisfies a date condition`() {
        val rule = rule(
            blocks = listOf(
                block(Condition.Modified(TimeComparison.OLDER_THAN, 3, AgeUnit.DAYS)),
            ),
        )
        assertFalse(AutomationMatcher.matches(rule, file(modifiedAt = null), now))
    }

    @Test
    fun `name comparisons ignore case and the folder condition reads the folder`() {
        val rule = rule(
            blocks = listOf(
                block(
                    Condition.Name(TextComparison.CONTAINS, "INVOICE"),
                    Condition.FolderPath(TextComparison.ENDS_WITH, "Download"),
                ),
            ),
        )
        assertTrue(AutomationMatcher.matches(rule, file(name = "invoice-12.txt"), now))
    }
}
