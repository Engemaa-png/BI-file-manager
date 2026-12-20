package com.engemaa.fileflow.app

import org.junit.Assert.assertEquals
import org.junit.Test
import com.engemaa.fileflow.app.automation.LastRun
import com.engemaa.fileflow.app.automation.LastRunLine
import com.engemaa.fileflow.app.automation.lastRunFacts

/**
 * The last-run line as facts.
 *
 * The sentence is the sheet's, in the language that is on: what is decided here is how long
 * ago it ran and what it did, which is the part that has to be right in every language.
 */
class AutomationLastRunTest {

    private val now = 1_000_000_000_000L

    @Test
    fun `a rule that never ran says so`() {
        assertEquals(LastRunLine.Age.NEVER, lastRunFacts(null, now).age)
    }

    @Test
    fun `a run a moment ago is just now`() {
        val line = lastRunFacts(LastRun(now - 5_000, changed = 3, refused = 0), now)
        assertEquals(LastRunLine.Age.JUST_NOW, line.age)
        assertEquals(3L, line.changed)
        assertEquals(0, line.refused)
    }

    @Test
    fun `minutes, hours and days are counted from the run`() {
        val minutes = lastRunFacts(LastRun(now - 5 * 60_000, 1, 0), now)
        assertEquals(LastRunLine.Age.MINUTES, minutes.age)
        assertEquals(5L, minutes.count)
        val hours = lastRunFacts(LastRun(now - 3 * 3_600_000, 2, 0), now)
        assertEquals(LastRunLine.Age.HOURS, hours.age)
        assertEquals(3L, hours.count)
        val days = lastRunFacts(LastRun(now - 2 * 86_400_000, 0, 0), now)
        assertEquals(LastRunLine.Age.DAYS, days.age)
        assertEquals(2L, days.count)
    }

    @Test
    fun `refusals are carried so the line can mention them`() {
        val line = lastRunFacts(LastRun(now - 60_000, changed = 4, refused = 2), now)
        assertEquals(4L, line.changed)
        assertEquals(2, line.refused)
    }

    @Test
    fun `a clock that went backwards does not say a run happened in the future`() {
        val line = lastRunFacts(LastRun(now + 60_000, 1, 0), now)
        assertEquals(LastRunLine.Age.JUST_NOW, line.age)
    }
}
