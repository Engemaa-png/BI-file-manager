package com.engemaa.fileflow.core.automation

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationTriggerTest {

    private val now: Instant = Instant.parse("2026-12-13T00:00:00Z")
    private val downloads = "/storage/emulated/0/Download"

    private fun rule(
        trigger: AutomationTrigger = AutomationTrigger.OnDemand,
        conditions: List<Condition> = listOf(Condition.Extension(TextComparison.IS, "zip")),
    ) = AutomationRule(
        id = "rule-1",
        name = "Tidy",
        folders = listOf(downloads),
        blocks = listOf(ConditionBlock(conditions)),
        actions = listOf(AutomationAction.MoveToBin),
        trigger = trigger,
    )

    private fun file(
        name: String = "a.zip",
        inBin: Boolean = false,
        inBinSince: Long? = null,
    ) = AutomationFile(
        id = "id-" + name,
        name = name,
        folderPath = downloads,
        size = 10L,
        modifiedAt = now.toEpochMilli(),
        inBin = inBin,
        inBinSince = inBinSince,
    )

    @Test
    fun `all four triggers are usable`() {
        assertEquals(emptyList<String>(), AutomationRules.problems(rule()))
        assertEquals(
            emptyList<String>(),
            AutomationRules.problems(rule(AutomationTrigger.AtTime(7, 30))),
        )
        assertEquals(
            emptyList<String>(),
            AutomationRules.problems(rule(AutomationTrigger.EveryHours(6))),
        )
        assertEquals(
            emptyList<String>(),
            AutomationRules.problems(rule(AutomationTrigger.OnFolderChange)),
        )
    }

    @Test
    fun `a time that does not exist and a zero interval are refused`() {
        assertTrue(AutomationRules.problems(rule(AutomationTrigger.AtTime(25, 0))).isNotEmpty())
        assertTrue(AutomationRules.problems(rule(AutomationTrigger.AtTime(7, 61))).isNotEmpty())
        assertTrue(AutomationRules.problems(rule(AutomationTrigger.EveryHours(0))).isNotEmpty())
    }

    @Test
    fun `the bin condition reads the bin and can drive an action`() {
        val condition = Condition.Deletion(DeletionKind.IN_BIN)
        assertTrue(condition.canDriveAction)
        assertTrue(AutomationMatcher.matches(rule(conditions = listOf(condition)), file(inBin = true), now))
        assertFalse(
            AutomationMatcher.matches(rule(conditions = listOf(condition)), file(inBin = false), now),
        )
    }

    @Test
    fun `the bin condition can narrow by how long it has been there`() {
        val condition = Condition.Deletion(DeletionKind.IN_BIN, olderThan = 30, unit = AgeUnit.DAYS)
        val recent = file(inBin = true, inBinSince = now.minusSeconds(5 * 24 * 3600L).toEpochMilli())
        val old = file(inBin = true, inBinSince = now.minusSeconds(40 * 24 * 3600L).toEpochMilli())
        val rule = rule(conditions = listOf(condition))
        assertFalse(AutomationMatcher.matches(rule, recent, now))
        assertTrue(AutomationMatcher.matches(rule, old, now))
    }

    @Test
    fun `the permanent-delete condition never matches and says it cannot act`() {
        val condition = Condition.Deletion(DeletionKind.PERMANENT)
        assertFalse(condition.canDriveAction)
        assertFalse(
            AutomationMatcher.matches(
                rule(conditions = listOf(condition)),
                file(inBin = false),
                now,
            ),
        )
        assertFalse(
            AutomationMatcher.matches(
                rule(conditions = listOf(condition)),
                file(inBin = true),
                now,
            ),
        )
    }

    @Test
    fun `every other condition can drive an action`() {
        assertTrue(Condition.Name(TextComparison.IS, "a.zip").canDriveAction)
        assertTrue(Condition.Extension(TextComparison.IS, "zip").canDriveAction)
        assertTrue(Condition.FolderPath(TextComparison.IS, downloads).canDriveAction)
        assertTrue(Condition.Size(NumberComparison.GREATER, 1L).canDriveAction)
        assertTrue(Condition.Modified(TimeComparison.OLDER_THAN, 1, AgeUnit.DAYS).canDriveAction)
    }
}
