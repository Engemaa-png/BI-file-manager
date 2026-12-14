package com.engemaa.fileflow.core.automation

import java.time.ZoneId
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The summary as text, whether he shares it or a schedule writes it.
 *
 * It says the rule's name, what it did and what went wrong most often, and it says plainly
 * when nothing has run rather than showing an empty list.
 */
class AutomationReportTextTest {

    private val zone = ZoneId.of("Africa/Cairo")
    private val writtenAt = java.time.Instant.parse("2026-12-14T12:00:00Z").toEpochMilli()

    private fun totals(
        name: String = "Old APKs",
        done: Int = 338,
        refused: Int = 2,
        refusal: String? = "the copy holds different bytes",
    ) = AutomationReports.Totals(
        ruleId = "rule-1",
        ruleName = name,
        runs = 12,
        matched = 340,
        done = done,
        refused = refused,
        lastRunAt = writtenAt,
        commonRefusal = refusal,
        averageMillis = 1_500,
        cleanRuns = 10,
    )

    @Test
    fun `a summary says what each rule did`() {
        val text = AutomationReports.summaryText(listOf(totals()), writtenAt, zone)

        assertTrue(text, text.contains("Catfe automation summary"))
        assertTrue(text, text.contains("Old APKs"))
        assertTrue(text, text.contains("12 runs, 338 done, 2 refused"))
        assertTrue(text, text.contains("Most often refused: the copy holds different bytes"))
        assertTrue(text, text.contains("Average run 1 second"))
        // Written in the phone's own clock, not UTC.
        assertTrue(text, text.contains("Written 14 Dec 2026, 14:00"))
    }

    @Test
    fun `a summary with nothing in it says so`() {
        val text = AutomationReports.summaryText(emptyList(), writtenAt, zone)

        assertTrue(text, text.contains("Nothing has run yet."))
        assertTrue(text, !text.contains("refused"))
    }

    @Test
    fun `a rule that never refused says nothing about refusals`() {
        val text = AutomationReports.summaryText(
            listOf(totals(refused = 0, refusal = null)),
            writtenAt,
            zone,
        )

        assertTrue(text, !text.contains("Most often refused"))
    }
}
