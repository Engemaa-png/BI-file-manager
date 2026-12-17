package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunState
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.automation.runAsText

/** The run as text: the same record, in a form that survives leaving the app. */
class AutomationRunTextTest {

    private fun run(unreadable: List<String> = emptyList()) = AutomationRun(
        id = "run-1",
        ruleId = "rule-1",
        ruleName = "Old APKs",
        ruleSchemaVersion = 1,
        startedAt = 1_800_000_000_000L,
        finishedAt = 1_800_000_002_000L,
        state = RunState.PARTIALLY_SUCCEEDED,
        looked = 20,
        unreadable = unreadable,
        items = listOf(
            RunItem("/storage/emulated/0/Download/a.apk", "moveToBin", "in the bin", true),
            RunItem(
                "/storage/emulated/0/Download/b.apk",
                "moveToBin",
                "a file with that name is already there",
                false,
            ),
        ),
    )

    @Test
    fun `the text carries the rule, the state and every file`() {
        val text = runAsText(run())
        assertTrue(text.contains("Old APKs"))
        assertTrue(text.contains("partly succeeded"))
        assertTrue(text.contains("20 files looked at"))
        assertTrue(text.contains("done    in the bin"))
        assertTrue(text.contains("refused a file with that name is already there"))
        assertTrue(text.contains("/storage/emulated/0/Download/b.apk"))
    }

    @Test
    fun `a folder that could not be read is in the text too`() {
        assertTrue(runAsText(run(listOf("/closed"))).contains("Could not read: /closed"))
    }
}
