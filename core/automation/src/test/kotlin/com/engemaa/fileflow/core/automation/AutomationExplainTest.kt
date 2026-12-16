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
        assertTrue(reason is MatchReason.Matched)
        val matched = reason as MatchReason.Matched
        assertEquals(1, matched.blockNumber)
        assertEquals(1, matched.blocks)
        assertEquals(0, matched.others)
        assertEquals(2, matched.verdicts.size)
        assertTrue(matched.verdicts.all { it.holds })
        assertEquals(
            Condition.Extension(TextComparison.IS, "apk"),
            matched.verdicts.first().condition,
        )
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
        assertTrue(reason is MatchReason.NotMatched)
        val stopped = reason as MatchReason.NotMatched
        assertEquals(1, stopped.blockNumber)
        val failing = stopped.verdicts.filterNot { it.holds }
        assertEquals(1, failing.size)
        assertEquals(
            Condition.Modified(TimeComparison.OLDER_THAN, 30, AgeUnit.DAYS),
            failing.first().condition,
        )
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
        assertTrue(reason is MatchReason.Matched)
        val matched = reason as MatchReason.Matched
        assertEquals(2, matched.blockNumber)
        assertEquals(2, matched.blocks)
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
        assertTrue(reason is MatchReason.Matched)
        assertTrue((reason as MatchReason.Matched).negated)
        assertTrue(reason.verdicts.none { it.holds })
    }

    @Test
    fun `a rule with no conditions explains itself instead of saying nothing`() {
        assertEquals(MatchReason.NoConditions, AutomationExplainer.reason(rule(emptyList()), file(), now))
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
            AutomationExplainer.reason(explained, small, now) is MatchReason.Matched,
        )
        assertEquals(
            AutomationMatcher.matches(explained, big, now),
            AutomationExplainer.reason(explained, big, now) is MatchReason.Matched,
        )
    }
}
