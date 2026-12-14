package com.engemaa.fileflow.core.automation

import java.time.Instant
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomationExplainTest {

    private val now: Instant = Instant.parse("2026-12-14T00:00:00Z")

    private fun file(
        name: String = "old.apk",
        size: Long = 100,
        daysOld: Long = 12,
    ) = AutomationFile(
        id = "/storage/emulated/0/Download/" + name,
        name = name,
        folderPath = "/storage/emulated/0/Download",
        size = size,
        modifiedAt = now.minus(daysOld, ChronoUnit.DAYS).toEpochMilli(),
    )

    private fun rule(blocks: List<ConditionBlock>) = AutomationRule(
        id = "rule-1",
        name = "Old APKs",
        folders = listOf("/storage/emulated/0/Download"),
        blocks = blocks,
        actions = listOf(Actions.moveToBin()),
    )

    @Test
    fun `a matched file is explained by the conditions it met`() {
        val explained = rule(
            listOf(
                ConditionBlock(
                    listOf(
                        Condition.Extension(TextComparison.IS, "apk"),
                        Condition.Modified(TimeComparison.OLDER_THAN, 7, AgeUnit.DAYS),
                    ),
                ),
            ),
        )
        val reason = AutomationExplainer.reason(explained, file(), now)
        assertTrue(reason.contains("the type is \"apk\""))
        assertTrue(reason.contains("more than 7 days ago"))
    }

    @Test
    fun `a file that does not match says which condition stopped it`() {
        val explained = rule(
            listOf(
                ConditionBlock(
                    listOf(
                        Condition.Extension(TextComparison.IS, "apk"),
                        Condition.Modified(TimeComparison.OLDER_THAN, 30, AgeUnit.DAYS),
                    ),
                ),
            ),
        )
        val reason = AutomationExplainer.reason(explained, file(daysOld = 2), now)
        assertTrue(reason.contains("stopped by"))
        assertTrue(reason.contains("more than 30 days ago"))
    }

    @Test
    fun `the block that matched is the one named, out of several`() {
        val explained = rule(
            listOf(
                ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "pdf"))),
                ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "apk"))),
            ),
        )
        val reason = AutomationExplainer.reason(explained, file(), now)
        assertTrue(reason.contains("block 2 of 2"))
    }

    @Test
    fun `a negated block says none of its conditions held`() {
        val explained = rule(
            listOf(
                ConditionBlock(
                    listOf(Condition.Extension(TextComparison.IS, "pdf")),
                    negate = true,
                ),
            ),
        )
        val reason = AutomationExplainer.reason(explained, file(), now)
        assertTrue(reason.contains("none of these held"))
    }

    @Test
    fun `a rule with no conditions explains itself instead of saying nothing`() {
        val reason = AutomationExplainer.reason(rule(emptyList()), file(), now)
        assertEquals("the rule has no conditions", reason)
    }

    @Test
    fun `the explanation agrees with the matcher for the same file`() {
        val explained = rule(
            listOf(
                ConditionBlock(
                    listOf(
                        Condition.Extension(TextComparison.IS, "apk"),
                        Condition.Size(NumberComparison.GREATER, 1000),
                    ),
                ),
            ),
        )
        val small = file(size = 10)
        val big = file(size = 5000)
        assertEquals(
            AutomationMatcher.matches(explained, small, now),
            !AutomationExplainer.reason(explained, small, now).contains("stopped by"),
        )
        assertEquals(
            AutomationMatcher.matches(explained, big, now),
            !AutomationExplainer.reason(explained, big, now).contains("stopped by"),
        )
    }
}
