package com.engemaa.fileflow.core.automation

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * A destination with the date in it, filled in from the file's own date.
 *
 * "Pictures/{year}/{month}" is how a rule sorts by date, and the date it uses is
 * the file's, not today's: a photo taken in March belongs in March even when the
 * rule runs in December.
 *
 * It lives here rather than in the run so the preview and the run fill the same
 * destination the same way: a preview that counted conflicts against a different
 * folder than the run would move into would be worse than no preview.
 */
object AutomationPaths {

    const val YEAR = "{year}"
    const val MONTH = "{month}"

    fun hasDate(destination: String): Boolean =
        destination.contains(YEAR) || destination.contains(MONTH)

    fun dated(
        destination: String,
        modifiedAt: Long?,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (!hasDate(destination)) return destination
        val at = Instant.ofEpochMilli(modifiedAt?.takeIf { it > 0L } ?: now).atZone(zone)
        return destination
            .replace(YEAR, DateTimeFormatter.ofPattern("yyyy").format(at))
            .replace(MONTH, DateTimeFormatter.ofPattern("MM").format(at))
    }
}
