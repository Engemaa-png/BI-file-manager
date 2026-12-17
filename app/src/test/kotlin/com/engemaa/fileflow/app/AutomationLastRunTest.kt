package com.engemaa.fileflow.app

import org.junit.Assert.assertEquals
import org.junit.Test
import com.engemaa.fileflow.app.automation.LastRun
import com.engemaa.fileflow.app.automation.lastRunLine

class AutomationLastRunTest {

    private val now = 1_000_000_000_000L

    @Test
    fun `a rule that never ran says so`() {
        assertEquals("Never run", lastRunLine("rule-1", null, now))
    }

    @Test
    fun `a run a moment ago is just now`() {
        val line = lastRunLine("rule-1", LastRun(now - 5_000, changed = 3, refused = 0), now)
        assertEquals("Ran just now: 3 changes", line)
    }

    @Test
    fun `minutes, hours and days are counted from the run`() {
        val minutes = lastRunLine("r", LastRun(now - 5 * 60_000, 1, 0), now)
        assertEquals("Ran 5 minutes ago: 1 change", minutes)
        val hours = lastRunLine("r", LastRun(now - 3 * 3_600_000, 2, 0), now)
        assertEquals("Ran 3 hours ago: 2 changes", hours)
        val days = lastRunLine("r", LastRun(now - 2 * 86_400_000, 0, 0), now)
        assertEquals("Ran 2 days ago: 0 changes", days)
    }

    @Test
    fun `refusals are mentioned when there are any`() {
        val line = lastRunLine("r", LastRun(now - 60_000, changed = 4, refused = 2), now)
        assertEquals("Ran 1 minute ago: 4 changes, 2 refused", line)
    }

    @Test
    fun `a clock that went backwards does not say a run happened in the future`() {
        val line = lastRunLine("r", LastRun(now + 60_000, 1, 0), now)
        assertEquals("Ran just now: 1 change", line)
    }
}
