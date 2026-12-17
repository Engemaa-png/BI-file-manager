package com.engemaa.fileflow.app.automation

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.engemaa.fileflow.core.automation.AutomationReports
import com.engemaa.fileflow.core.automation.summaryText
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import com.engemaa.fileflow.app.read

/**
 * The summary written by itself, on a clock he sets.
 *
 * It is the same text "Share the summary" hands to an app, written into a folder he picked:
 * nothing is sent anywhere, no server is involved, and the file says what the rules did and
 * what went wrong most often. Android decides when the work really runs, so a daily summary
 * can arrive a day late - said on the switch, not only here.
 */
data class ReportSchedule(
    val enabled: Boolean = false,
    val folder: String = "",
    /** One for daily, seven for weekly. */
    val everyDays: Int = 7,
    val lastWrittenAt: Long = 0L,
) {
    /** Whether there is enough here to write a file at all. */
    val ready: Boolean get() = folder.isNotBlank()
}

class ReportScheduleStore(context: Context) {

    private val preferences = context.applicationContext
        .getSharedPreferences("automation-report", Context.MODE_PRIVATE)

    fun read(): ReportSchedule = ReportSchedule(
        enabled = preferences.getBoolean(KEY_ENABLED, false),
        folder = preferences.getString(KEY_FOLDER, "").orEmpty(),
        everyDays = preferences.getInt(KEY_EVERY_DAYS, 7),
        lastWrittenAt = preferences.getLong(KEY_LAST_WRITTEN, 0L),
    )

    fun write(schedule: ReportSchedule) {
        preferences.edit()
            .putBoolean(KEY_ENABLED, schedule.enabled)
            .putString(KEY_FOLDER, schedule.folder)
            .putInt(KEY_EVERY_DAYS, schedule.everyDays)
            .putLong(KEY_LAST_WRITTEN, schedule.lastWrittenAt)
            .apply()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_FOLDER = "folder"
        const val KEY_EVERY_DAYS = "everyDays"
        const val KEY_LAST_WRITTEN = "lastWrittenAt"
    }
}

/** Writing the summary out, in one place, so the worker and a test do the same thing. */
internal object AutomationReportWrite {

    /** The file written, or null when there was nothing to write or nowhere to put it. */
    fun write(
        context: Context,
        schedule: ReportSchedule,
        now: Long = System.currentTimeMillis(),
    ): String? {
        if (!schedule.enabled || !schedule.ready) return null
        val folder = File(schedule.folder)
        if (!folder.isDirectory && !folder.mkdirs()) return null
        val totals = AutomationReports.of(AutomationRunStore(context).runs())
        val text = AutomationReports.summaryText(totals, now)
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            .format(Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()))
        // The date is in the name, so a summary written twice in a day replaces itself
        // rather than filling the folder with copies of the same numbers.
        val target = File(folder, "catfe-summary-" + stamp + ".txt")
        return runCatching {
            target.writeText(text)
            target.absolutePath
        }.getOrNull()
    }
}

/** The work that writes one summary when the clock says so. */
class AutomationReportWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val store = ReportScheduleStore(applicationContext)
        val schedule = store.read()
        val written = AutomationReportWrite.write(applicationContext, schedule)
        if (written != null) {
            store.write(schedule.copy(lastWrittenAt = System.currentTimeMillis()))
            AutomationNotifications.show(
                applicationContext,
                "Summary written",
                File(written).name + " in " + File(written).parent,
            )
        }
        return Result.success()
    }
}

/** Keeping the scheduled summary in step with the switch. */
object AutomationReportSync {

    const val WORK_NAME = "automation-report"

    fun sync(context: Context, schedule: ReportSchedule) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!schedule.enabled || !schedule.ready) {
            runCatching { workManager.cancelUniqueWork(WORK_NAME) }
            return
        }
        runCatching {
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<AutomationReportWorker>(
                    schedule.everyDays.coerceIn(1, 30).toLong(),
                    TimeUnit.DAYS,
                )
                    .setConstraints(
                        Constraints.Builder().setRequiresBatteryNotLow(true).build(),
                    )
                    .build(),
            )
        }
    }
}
