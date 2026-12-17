package com.engemaa.fileflow.app.services

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.engemaa.fileflow.core.index.IndexRebuildRules
import java.util.concurrent.TimeUnit
import com.engemaa.fileflow.app.automation.AutomationOnIndexScan
import com.engemaa.fileflow.app.data.SearchIndexStore

/**
 * The clock that keeps an automatic index group up to date while the app is closed.
 *
 * It is WorkManager periodic work, which means the system decides when it actually runs:
 * the interval below is how often the app asks, not when the work happens. A phone in deep
 * doze or on a low battery can put it off for hours, and that is a platform limit rather
 * than a setting. What the clock does is the same thing opening the app does - rebuild the
 * groups whose own interval has passed - so a group is never rebuilt twice for one period
 * just because both happened.
 */
class IndexRebuildWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val store = SearchIndexStore(applicationContext)
        val due = IndexRebuildRules.dueOnClock(store.groups(), System.currentTimeMillis())
        if (due.isEmpty()) return Result.success()

        // The hook is wired here, unlike in an automation action: a rebuild the clock
        // starts is a scan the app began on its own, so "after a scan" means this one too.
        val rebuilder = IndexGroupRebuild.of(
            context = applicationContext,
            onScanFinished = { AutomationOnIndexScan.afterScan(applicationContext) },
        )
        due.forEach { group ->
            // One group failing to build is not a reason to skip the rest, and there is
            // nobody to tell at this hour: the group keeps its old entries and the next
            // run tries again.
            runCatching { rebuilder.rebuild(group.id) }
        }
        return Result.success()
    }
}

/** Keeping the clock registered, and how often it asks. */
object IndexRebuildSchedule {

    /** One piece of work for every group: the groups themselves decide what is due. */
    const val WORK_NAME = "index-groups-on-a-clock"

    /**
     * How often the app asks.
     *
     * Six hours, because the shortest interval a group can name is a day: asking more often
     * than that would wake the phone for a look that decides nothing.
     */
    const val EVERY_HOURS = 6L

    fun sync(context: Context) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        runCatching {
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                // KEEP: the work survives the app being closed, and registering again on
                // every launch must not reset the clock it is already keeping.
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<IndexRebuildWorker>(EVERY_HOURS, TimeUnit.HOURS)
                    .setConstraints(
                        Constraints.Builder().setRequiresBatteryNotLow(true).build(),
                    )
                    .build(),
            )
        }
    }
}
