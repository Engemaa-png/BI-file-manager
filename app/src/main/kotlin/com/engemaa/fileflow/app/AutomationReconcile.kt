package com.engemaa.fileflow.app

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.bin.BinKeeper
import java.util.concurrent.TimeUnit

/**
 * The safety net under the folder watch.
 *
 * The watch is the fast path: it reacts to a change as it happens. This is the
 * slow path, and it exists for the two cases the watch cannot cover: a change that
 * happened while the watch was not running (the app was force-stopped, Android
 * killed the service, the phone was off), and a change the watch missed because a
 * folder was added after the service started.
 *
 * It is WorkManager periodic work, which means the system decides when it actually
 * runs: fifteen minutes is the shortest interval it allows, the run can be late,
 * and a phone in deep doze or with a low battery can put it off for much longer.
 * That is a platform limit, not a setting, and it is said in Settings next to the
 * switches rather than only here.
 */
class AutomationReconcileWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val store = AutomationRuleStore(applicationContext)
        val wanted = store.read().filter { rule ->
            rule.enabled && rule.trigger == AutomationTrigger.OnFolderChange
        }
        if (wanted.isEmpty()) return Result.success()

        val binStore = BinStore(applicationContext)
        val keeper = BinKeeper(
            index = binStore,
            payloads = binStore,
            policy = BinPolicyStore(applicationContext).read(),
        )
        wanted.forEach { rule ->
            val runner = AutomationRunner(
                copyMemory = store,
                keeper = keeper,
                notify = { title, text ->
                    AutomationNotifications.show(applicationContext, title, text)
                },
            )
            val result = runner.run(rule)
            store.saveLastRun(
                rule.id,
                LastRun(System.currentTimeMillis(), result.changed, result.refused),
            )
        }
        return Result.success()
    }
}

object AutomationReconcile {

    const val WORK_NAME = "automation-reconcile"

    /** The shortest interval the platform allows, in minutes. Said in Settings. */
    const val MINIMUM_MINUTES = 15L

    /**
     * Keeps the reconciliation pass in step with the rules: there when a rule needs
     * it, gone when none does, so a phone is not woken up for nothing.
     */
    fun sync(context: Context, rules: List<AutomationRule>) {
        val wanted = rules.any { rule ->
            rule.enabled && rule.trigger == AutomationTrigger.OnFolderChange
        }
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!wanted) {
            runCatching { workManager.cancelUniqueWork(WORK_NAME) }
            return
        }
        val request = PeriodicWorkRequestBuilder<AutomationReconcileWorker>(
            MINIMUM_MINUTES,
            TimeUnit.MINUTES,
        )
            .setConstraints(
                Constraints.Builder()
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()
        runCatching {
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
