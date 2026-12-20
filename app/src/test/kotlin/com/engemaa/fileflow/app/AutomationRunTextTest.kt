package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunOutcome
import com.engemaa.fileflow.core.automation.RunState
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.runAsText

/** The run as text: the same record, in a form that survives leaving the app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationRunTextTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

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
            RunItem("/storage/emulated/0/Download/a.apk", "moveToBin", RunOutcome.InBin, true),
            RunItem(
                "/storage/emulated/0/Download/b.apk",
                "moveToBin",
                RunOutcome.Refused(RefusalReason.NameTaken),
                false,
            ),
        ),
    )

    @Test
    fun `the text carries the rule, the state and every file`() {
        val text = runAsText(context, run())
        assertTrue(text.contains("Old APKs"))
        assertTrue(text.contains("partly succeeded"))
        assertTrue(text.contains("20 files looked at"))
        assertTrue(text.contains("done    in the bin"))
        assertTrue(text.contains("refused a file with that name is already there"))
        assertTrue(text.contains("/storage/emulated/0/Download/b.apk"))
    }

    @Test
    fun `a folder that could not be read is in the text too`() {
        assertTrue(runAsText(context, run(listOf("/closed"))).contains("Could not read: /closed"))
    }
}
