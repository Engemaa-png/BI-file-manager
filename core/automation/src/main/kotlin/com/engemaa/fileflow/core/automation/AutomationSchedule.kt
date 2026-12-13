package com.engemaa.fileflow.core.automation

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * When a rule that runs on its own would next run, and the floor the platform
 * puts under it.
 *
 * Android will not run periodic background work more often than every fifteen
 * minutes, and it decides when it really happens. That is a limit of the system,
 * not a preference, so the number lives here once and is said on screen next to
 * the field that sets it, rather than being discovered later.
 */
object AutomationSchedule {

    /** The shortest interval the platform allows, in minutes. */
    const val MINIMUM_MINUTES = 15L

    /** The interval a rule asks for, never shorter than the platform allows. */
    fun intervalMinutes(hours: Int): Long =
        (hours.coerceAtLeast(1) * 60L).coerceAtLeast(MINIMUM_MINUTES)

    /**
     * The next time of day a one-off rule would run: today if that time has not
     * passed, tomorrow if it has.
     *
     * "Has not passed" is strict: a rule set for the current minute runs tomorrow,
     * because running it the instant it is saved is not what "at 07:30" means.
     */
    fun nextRunAt(hour: Int, minute: Int, now: Instant, zone: ZoneId): Instant {
        val target = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        val today = now.atZone(zone).toLocalDate()
        val todayTarget = today.atTime(target).atZone(zone).toInstant()
        return if (todayTarget.isAfter(now)) {
            todayTarget
        } else {
            today.plusDays(1).atTime(target).atZone(zone).toInstant()
        }
    }

    /** The delay before a one-off rule's first run, never negative. */
    fun delayMillisUntil(hour: Int, minute: Int, now: Instant, zone: ZoneId): Long =
        (nextRunAt(hour, minute, now, zone).toEpochMilli() - now.toEpochMilli()).coerceAtLeast(0L)
}
