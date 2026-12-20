package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationReportWrite
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.app.automation.ReportSchedule
import com.engemaa.fileflow.app.automation.ReportScheduleStore
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

/**
 * The summary written on a clock.
 *
 * The file it writes is the same text he can share by hand, it says which rule did what,
 * and nothing is written at all when the switch is off or no folder has been picked.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationReportScheduleTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun seedOneRun() {
        val store = AutomationRunStore(context)
        val run = AutomationRun(
            id = "run-1",
            ruleId = "rule-1",
            ruleName = "Old APKs",
            ruleSchemaVersion = 1,
            startedAt = 1_700_000_000_000L,
            finishedAt = 1_700_000_001_000L,
            state = RunState.SUCCEEDED,
            items = listOf(
                RunItem(
                    path = "/storage/emulated/0/Download/a.apk",
                    action = "moveToBin",
                    outcome = RunOutcome.InBin,
                    ok = true,
                ),
            ),
        )
        store.started(run)
        store.finished(run)
    }

    @Test
    fun `the switch and the folder come back as they were set`() {
        val store = ReportScheduleStore(context)
        store.write(ReportSchedule(enabled = true, folder = "/storage/emulated/0/Download", everyDays = 1))

        val back = store.read()
        assertTrue(back.enabled)
        assertEquals("/storage/emulated/0/Download", back.folder)
        assertEquals(1, back.everyDays)
    }

    @Test
    fun `a summary is written into the folder with the rules in it`() {
        seedOneRun()
        val target = folder.newFolder("reports")

        val written = AutomationReportWrite.write(
            context,
            ReportSchedule(enabled = true, folder = target.absolutePath, everyDays = 1),
            now = 1_700_000_100_000L,
        )

        assertTrue(written != null)
        val text = File(written!!).readText()
        assertTrue(text, text.contains("Catfe automation summary"))
        assertTrue(text, text.contains("Old APKs"))
        assertTrue(text, text.contains("1 run, 1 done, 0 refused"))
        // Named for the day, so a second write the same day replaces itself.
        assertTrue(File(written).name.startsWith("catfe-summary-"))
        assertTrue(File(written).name.endsWith(".txt"))
    }

    @Test
    fun `nothing is written when the switch is off or no folder is chosen`() {
        seedOneRun()
        val target = folder.newFolder("reports")

        assertNull(
            AutomationReportWrite.write(
                context,
                ReportSchedule(enabled = false, folder = target.absolutePath),
            ),
        )
        assertNull(
            AutomationReportWrite.write(context, ReportSchedule(enabled = true, folder = "")),
        )
        assertFalse(target.listFiles().orEmpty().any { it.name.startsWith("catfe-summary-") })
    }

    @Test
    fun `a folder that is not there is made`() {
        seedOneRun()
        val nested = File(folder.root, "one/two")

        val written = AutomationReportWrite.write(
            context,
            ReportSchedule(enabled = true, folder = nested.absolutePath),
        )

        assertTrue(written != null)
        assertTrue(nested.isDirectory)
    }
}
