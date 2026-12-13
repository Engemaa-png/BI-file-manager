package com.engemaa.fileflow.core.automation

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class AutomationScheduleTest {

    private val zone = ZoneId.of("Africa/Cairo")
    private val now: Instant = Instant.parse("2026-12-13T05:00:00Z") // 07:00 in Cairo

    @Test
    fun `an interval is never shorter than the platform floor`() {
        // The trigger counts hours, so the shortest interval it can ask for is an
        // hour, and the platform's fifteen-minute floor is never the binding limit.
        assertEquals(60L, AutomationSchedule.intervalMinutes(0))
        assertEquals(60L, AutomationSchedule.intervalMinutes(1))
        assertEquals(120L, AutomationSchedule.intervalMinutes(2))
        assertEquals(24 * 60L, AutomationSchedule.intervalMinutes(24))
    }

    @Test
    fun `a time later today runs today`() {
        val next = AutomationSchedule.nextRunAt(9, 30, now, zone)
        assertEquals(Instant.parse("2026-12-13T07:30:00Z"), next)
    }

    @Test
    fun `a time already past runs tomorrow`() {
        val next = AutomationSchedule.nextRunAt(6, 30, now, zone)
        assertEquals(Instant.parse("2026-12-14T04:30:00Z"), next)
    }

    @Test
    fun `the current minute counts as passed`() {
        val next = AutomationSchedule.nextRunAt(7, 0, now, zone)
        assertEquals(Instant.parse("2026-12-14T05:00:00Z"), next)
    }

    @Test
    fun `a time that does not exist is pulled into the day`() {
        val next = AutomationSchedule.nextRunAt(25, 99, now, zone)
        assertEquals(Instant.parse("2026-12-13T21:59:00Z"), next)
    }

    @Test
    fun `the delay is the distance to that run and never negative`() {
        val delay = AutomationSchedule.delayMillisUntil(9, 30, now, zone)
        assertEquals(2L * 60L * 60L * 1000L + 30L * 60L * 1000L, delay)
    }
}
