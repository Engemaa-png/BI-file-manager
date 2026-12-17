package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.TextComparison
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationOnIndexScan
import com.engemaa.fileflow.app.automation.AutomationRuleStore

/**
 * The rules that asked to run when a scan finishes.
 *
 * The scan itself is the app's own walk, so this is the one trigger with no system
 * schedule behind it: what has to be true is that the rules run when the moment comes,
 * and that a rule which did not ask does not.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationIndexScanTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun rule(
        id: String,
        watch: File,
        report: File,
        trigger: AutomationTrigger = AutomationTrigger.AfterIndexScan,
    ) = AutomationRule(
        id = id,
        name = "After the scan " + id,
        folders = listOf(watch.absolutePath),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt")))),
        actions = listOf(Actions.report(report.absolutePath, "report-" + id + ".txt")),
        trigger = trigger,
    )

    @Test
    fun `a scan that finishes runs the rules that asked for it, and only those`() = runBlocking {
        val watch = folder.newFolder("watch")
        File(watch, "note.txt").writeText("hello")
        val reports = folder.newFolder("reports")
        val store = AutomationRuleStore(context)
        store.write(
            listOf(
                rule("wanted", watch, reports),
                rule("hourly", watch, reports, trigger = AutomationTrigger.EveryHours(6)),
            ),
        )

        AutomationOnIndexScan.run(context)

        assertTrue(File(reports, "report-wanted.txt").isFile)
        assertTrue(!File(reports, "report-hourly.txt").exists())
        // The run is written down like any other, so the rule's last-run line is true.
        assertEquals(1, store.lastRun("wanted")?.changed)
        assertEquals(null, store.lastRun("hourly"))
    }

    @Test
    fun `a switched-off rule is not run by a scan`() = runBlocking {
        val watch = folder.newFolder("watch2")
        File(watch, "note.txt").writeText("hello")
        val reports = folder.newFolder("reports2")
        AutomationRuleStore(context).write(
            listOf(rule("off", watch, reports).copy(enabled = false)),
        )

        AutomationOnIndexScan.run(context)

        assertTrue(!File(reports, "report-off.txt").exists())
    }
}
