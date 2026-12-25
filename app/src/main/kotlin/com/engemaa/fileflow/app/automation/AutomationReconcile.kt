package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.app.data.DeleteQueueStore
import com.engemaa.fileflow.core.automation.AutomationExplainer
import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.workDataOf
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationScan
import com.engemaa.fileflow.core.automation.AutomationSchedule
import com.engemaa.fileflow.core.automation.AutomationStorage
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.bin.BinKeeper
import java.util.concurrent.TimeUnit
import com.engemaa.fileflow.app.data.BinPolicyStore
import com.engemaa.fileflow.app.data.BinStore
import com.engemaa.fileflow.app.services.IndexGroupRebuild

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
        if (AutomationPauseStore(applicationContext).paused()) return Result.success()
        val store = AutomationRuleStore(applicationContext)
        val wanted = store.read().filter { rule ->
            rule.enabled && rule.trigger == AutomationTrigger.OnFolderChange
        }
        if (wanted.isEmpty()) return Result.success()

        val runStore = AutomationRunStore(applicationContext)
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
                notify = { title, text, runId ->
                    AutomationNotifications.show(applicationContext, title, text, runId)
                },
                recorder = runStore,
                catalog = AppCatalog(applicationContext),
                reindex = IndexGroupRebuild.of(applicationContext),
                outcomeWords = { outcome ->
                    AutomationWords.runOutcome(applicationContext, outcome)
                },
                summaryWords = { facts -> AutomationWords.summary(applicationContext, facts) },
                queue = DeleteQueueStore(applicationContext),
                deleteReason = { rule, file ->
                    AutomationWords.matchReason(
                        applicationContext,
                        AutomationExplainer.reason(rule, file),
                    )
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

/**
 * One rule, run by the system on a schedule the rule asked for.
 *
 * The rule is looked up by id at the moment it runs, so a rule that was edited or
 * switched off since the work was scheduled is respected: a disabled rule does
 * nothing, and a changed rule runs as it now reads.
 */
class AutomationRuleWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ruleId = inputData.getString(KEY_RULE_ID) ?: return Result.success()
        val store = AutomationRuleStore(applicationContext)
        val rule = store.read().firstOrNull { it.id == ruleId } ?: return Result.success()
        if (!rule.enabled) return Result.success()

        // A low-storage rule is only worth running when the space is actually low: the clock
        // is how the app notices, not what the rule means.
        val trigger = rule.trigger
        if (trigger is AutomationTrigger.OnFileCount &&
            !AutomationScan.moreThan(rule, FileFolderSource(), trigger.files)
        ) {
            return Result.success()
        }
        if (trigger is AutomationTrigger.OnLowStorage &&
            !AutomationStorage.isLow(FreeSpace.bytesFor(applicationContext, rule), trigger.freeGigabytes)
        ) {
            return Result.success()
        }

        val binStore = BinStore(applicationContext)
        val keeper = BinKeeper(
            index = binStore,
            payloads = binStore,
            policy = BinPolicyStore(applicationContext).read(),
        )
        val runner = AutomationRunner(
            copyMemory = store,
            keeper = keeper,
            notify = { title, text, runId ->
                AutomationNotifications.show(applicationContext, title, text, runId)
            },
            reindex = IndexGroupRebuild.of(applicationContext),
            queue = DeleteQueueStore(applicationContext),
            deleteReason = { rule, file ->
                AutomationWords.matchReason(applicationContext, AutomationExplainer.reason(rule, file))
            },
        )
        val result = runner.run(rule)
        store.saveLastRun(
            rule.id,
            LastRun(System.currentTimeMillis(), result.changed, result.refused),
        )
        return Result.success()
    }

    companion object {
        const val KEY_RULE_ID = "ruleId"
    }
}

object AutomationReconcile {

    const val WORK_NAME = "automation-reconcile"

    /** The shortest interval the platform allows, in minutes. Said in Settings. */
    const val MINIMUM_MINUTES = AutomationSchedule.MINIMUM_MINUTES

    /** How often a charging rule is asked for. Android decides when it really runs. */
    const val CHARGE_HOURS = 1L

    private val batteryNotLow = Constraints.Builder()
        .setRequiresBatteryNotLow(true)
        .build()

    /**
     * Keeps the reconciliation pass in step with the rules: there when a rule needs
     * it, gone when none does, so a phone is not woken up for nothing.
     */
    /** The name of the work that runs one rule on its own interval or time. */
    fun workNameFor(ruleId: String): String = "automation-rule-" + ruleId

    fun sync(context: Context, rules: List<AutomationRule>) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return

        // A rule that runs on its own gets its own work; one that does not, or is
        // switched off, has any work of its own cancelled, so nothing fires for a
        // rule that no longer asks for it.
        rules.forEach { rule ->
            val wanted = rule.enabled && rule.trigger !is AutomationTrigger.OnDemand
            if (!wanted) {
                runCatching { workManager.cancelUniqueWork(workNameFor(rule.id)) }
            }
        }
        rules.filter { it.enabled }.forEach { rule ->
            when (val trigger = rule.trigger) {
                is AutomationTrigger.EveryHours -> runCatching {
                    workManager.enqueueUniquePeriodicWork(
                        workNameFor(rule.id),
                        ExistingPeriodicWorkPolicy.KEEP,
                        PeriodicWorkRequestBuilder<AutomationRuleWorker>(
                            AutomationSchedule.intervalMinutes(trigger.hours),
                            TimeUnit.MINUTES,
                        )
                            .setInputData(workDataOf(AutomationRuleWorker.KEY_RULE_ID to rule.id))
                            .setConstraints(batteryNotLow)
                            .build(),
                    )
                }
                is AutomationTrigger.OnFileCount -> runCatching {
                    workManager.enqueueUniquePeriodicWork(
                        workNameFor(rule.id),
                        ExistingPeriodicWorkPolicy.KEEP,
                        PeriodicWorkRequestBuilder<AutomationRuleWorker>(
                            MINIMUM_MINUTES,
                            TimeUnit.MINUTES,
                        )
                            .setInputData(workDataOf(AutomationRuleWorker.KEY_RULE_ID to rule.id))
                            .setConstraints(batteryNotLow)
                            .build(),
                    )
                }
                is AutomationTrigger.OnLowStorage -> runCatching {
                    // Android does not report low storage to apps any more, so this asks the
                    // system on a clock and the worker decides whether the rule's threshold
                    // is met. Fifteen minutes is the shortest interval Android allows.
                    workManager.enqueueUniquePeriodicWork(
                        workNameFor(rule.id),
                        ExistingPeriodicWorkPolicy.KEEP,
                        PeriodicWorkRequestBuilder<AutomationRuleWorker>(
                            MINIMUM_MINUTES,
                            TimeUnit.MINUTES,
                        )
                            .setInputData(workDataOf(AutomationRuleWorker.KEY_RULE_ID to rule.id))
                            .setConstraints(batteryNotLow)
                            .build(),
                    )
                }
                is AutomationTrigger.OnCharge -> runCatching {
                    // Charging-time work is the system's to place: this asks for it once an
                    // hour, only while the phone is on the charger, and Android decides when
                    // it really runs. Said on the field itself, not only here.
                    workManager.enqueueUniquePeriodicWork(
                        workNameFor(rule.id),
                        ExistingPeriodicWorkPolicy.KEEP,
                        PeriodicWorkRequestBuilder<AutomationRuleWorker>(CHARGE_HOURS, TimeUnit.HOURS)
                            .setInputData(workDataOf(AutomationRuleWorker.KEY_RULE_ID to rule.id))
                            .setConstraints(
                                Constraints.Builder()
                                    .setRequiresCharging(true)
                                    .setRequiresBatteryNotLow(false)
                                    .build(),
                            )
                            .build(),
                    )
                }
                is AutomationTrigger.AtTime -> runCatching {
                    val delay = AutomationSchedule.delayMillisUntil(
                        trigger.hour,
                        trigger.minute,
                        java.time.Instant.now(),
                        java.time.ZoneId.systemDefault(),
                    )
                    workManager.enqueueUniqueWork(
                        workNameFor(rule.id),
                        ExistingWorkPolicy.KEEP,
                        OneTimeWorkRequestBuilder<AutomationRuleWorker>()
                            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                            .setInputData(workDataOf(AutomationRuleWorker.KEY_RULE_ID to rule.id))
                            .setConstraints(batteryNotLow)
                            .build(),
                    )
                }
                else -> Unit
            }
        }

        val wanted = rules.any { rule ->
            rule.enabled && rule.trigger == AutomationTrigger.OnFolderChange
        }
        if (!wanted) {
            runCatching { workManager.cancelUniqueWork(WORK_NAME) }
            return
        }
        val request = PeriodicWorkRequestBuilder<AutomationReconcileWorker>(
            MINIMUM_MINUTES,
            TimeUnit.MINUTES,
        )
            .setConstraints(batteryNotLow)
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

/** How much room is left on the storage a rule works in. */
internal object FreeSpace {

    /**
     * Free bytes on the storage the rule's first folder sits on, or on the app's own storage
     * when that folder is not there. Zero when the number cannot be read, which counts as
     * low: a rule that would delete things is safer not running than running on a guess.
     */
    fun bytesFor(context: Context, rule: AutomationRule): Long {
        val folder = rule.folders.firstOrNull()
        val path = if (folder != null && java.io.File(folder).exists()) {
            folder
        } else {
            context.filesDir.absolutePath
        }
        return runCatching { android.os.StatFs(path).availableBytes }.getOrDefault(0L)
    }
}
