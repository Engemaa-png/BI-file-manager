package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationRunStoreTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun run(id: String, startedAt: Long, state: RunState = RunState.RUNNING) = AutomationRun(
        id = id,
        ruleId = "rule-1",
        ruleName = "Tidy",
        ruleSchemaVersion = 1,
        startedAt = startedAt,
        finishedAt = if (state == RunState.RUNNING) null else startedAt + 100,
        state = state,
        looked = 7,
    )

    @Test
    fun `a run and every file result come back as they went in`() {
        val store = AutomationRunStore(context)
        val started = run("run-1", 1000L)
        store.started(started)
        // A run that never finished is still a record that it began.
        assertEquals(RunState.RUNNING, store.run("run-1")?.state)

        val finished = started.copy(
            finishedAt = 2000L,
            state = RunState.PARTIALLY_SUCCEEDED,
            items = listOf(
                RunItem("/sdcard/a.txt", "rename", RunOutcome.Renamed("holiday.txt"), true),
                RunItem(
                    "/sdcard/b.txt",
                    "rename",
                    RunOutcome.Refused(RefusalReason.NameTaken),
                    false,
                ),
            ),
        )
        store.finished(finished)

        val back = store.run("run-1")
        assertNotNull(back)
        assertEquals(RunState.PARTIALLY_SUCCEEDED, back?.state)
        assertEquals(2, back?.items?.size)
        assertEquals(RunOutcome.Renamed("holiday.txt"), back?.items?.get(0)?.outcome)
        assertEquals(
            RunOutcome.Refused(RefusalReason.NameTaken),
            back?.items?.get(1)?.outcome,
        )
        assertEquals(2, back?.matched)
        assertEquals(1, back?.succeeded)
        assertEquals(1, back?.failed)
    }

    @Test
    fun `the list is newest first and a run nobody kept is not there`() {
        val store = AutomationRunStore(context)
        store.finished(run("older", 1000L, RunState.SUCCEEDED))
        store.finished(run("newer", 2000L, RunState.FAILED))
        val list = store.runs()
        assertEquals("newer", list.first().id)
        assertEquals("older", list.last().id)
        assertNull(store.run("never-happened"))
    }

    @Test
    fun `only the newest runs are kept`() {
        val store = AutomationRunStore(context)
        (1..205).forEach { index ->
            store.finished(run("run-$index", index.toLong(), RunState.SUCCEEDED))
        }
        val kept = store.runs(limit = 1000)
        assertEquals(200, kept.size)
        assertEquals("run-205", kept.first().id)
        assertNull(store.run("run-1"))
    }
}
