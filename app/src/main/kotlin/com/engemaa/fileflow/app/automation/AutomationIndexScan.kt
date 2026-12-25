package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.app.data.DeleteQueueStore
import com.engemaa.fileflow.core.automation.AutomationExplainer
import android.content.Context
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.bin.BinKeeper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.engemaa.fileflow.app.data.BinPolicyStore
import com.engemaa.fileflow.app.data.BinStore
import com.engemaa.fileflow.app.services.IndexGroupRebuild

/**
 * The rules that asked to run when an index scan finishes.
 *
 * A scan is the app's own walk, so there is nothing for the system to wake: this is the
 * moment the walk ends, and the rules are run here. A scan that finishes while the app is
 * closed runs nothing, which is said on the trigger itself rather than discovered later.
 *
 * It is fire and forget on purpose. A scan that has finished should not be held up by a
 * rule, and the queue is the same gate every other run goes through, so two runs never
 * work at the same moment.
 */
internal object AutomationOnIndexScan {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Called once, where a scan is finished and its rows are written. */
    fun afterScan(context: Context) {
        val app = context.applicationContext
        scope.launch { run(app) }
    }

    /** Runs every enabled rule that asked for this, one at a time. */
    internal suspend fun run(context: Context) {
        val store = AutomationRuleStore(context)
        val rules = store.read().filter { rule ->
            rule.enabled && rule.trigger == AutomationTrigger.AfterIndexScan
        }
        if (rules.isEmpty()) return

        val binStore = BinStore(context)
        val keeper = BinKeeper(
            index = binStore,
            payloads = binStore,
            policy = BinPolicyStore(context).read(),
        )
        rules.forEach { rule ->
            val runner = AutomationRunner(
                copyMemory = store,
                keeper = keeper,
                notify = { title, text, runId ->
                    AutomationNotifications.show(context, title, text, runId)
                },
                reindex = IndexGroupRebuild.of(context),
                outcomeWords = { outcome -> AutomationWords.runOutcome(context, outcome) },
                summaryWords = { facts -> AutomationWords.summary(context, facts) },
                queue = DeleteQueueStore(context),
                deleteReason = { rule, file ->
                    AutomationWords.matchReason(context, AutomationExplainer.reason(rule, file))
                },
            )
            val result = AutomationQueue.run(rule.name) { runner.run(rule) }
            store.saveLastRun(
                rule.id,
                LastRun(System.currentTimeMillis(), result.changed, result.refused),
            )
        }
    }
}
