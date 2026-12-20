package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.RunItem
import com.engemaa.fileflow.core.automation.RunState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationInterruptedRunTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun run(id: String, state: RunState, finishedAt: Long?) = AutomationRun(
        id = id,
        ruleId = "rule-1",
        ruleName = "Tidy",
        ruleSchemaVersion = 1,
        startedAt = 1000L,
        finishedAt = finishedAt,
        state = state,
    )

    @Test
    fun `a run cut short is closed as needing a look and keeps what it did`() {
        val store = AutomationRunStore(context)
        store.finished(
            run("done", RunState.SUCCEEDED, 2000L).copy(
                items = listOf(RunItem("/a.txt", "moveTo", RunOutcome.Moved("/b"), true)),
            ),
        )
        store.started(run("cut-short", RunState.RUNNING, null).copy(
            items = listOf(RunItem("/b.txt", "moveTo", RunOutcome.Moved("/c"), true)),
        ))

        assertEquals(1, store.closeOpenRuns())

        val closed = store.run("cut-short")
        assertEquals(RunState.NEEDS_REVIEW, closed?.state)
        // Nothing is invented about when it ended: the record says it never did.
        assertNull(closed?.finishedAt)
        assertEquals(1, closed?.items?.size)
        assertEquals(RunState.SUCCEEDED, store.run("done")?.state)
    }

    @Test
    fun `closing runs twice closes nothing the second time`() {
        val store = AutomationRunStore(context)
        store.started(run("cut-short", RunState.RUNNING, null))
        assertEquals(1, store.closeOpenRuns())
        assertEquals(0, store.closeOpenRuns())
    }
}
