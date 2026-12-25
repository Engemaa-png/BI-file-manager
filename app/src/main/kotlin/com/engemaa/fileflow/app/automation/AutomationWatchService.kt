package com.engemaa.fileflow.app.automation

import com.engemaa.fileflow.app.data.DeleteQueueStore
import com.engemaa.fileflow.core.automation.AutomationExplainer
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.FileObserver
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.bin.BinKeeper
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.engemaa.fileflow.app.data.BinPolicyStore
import com.engemaa.fileflow.app.data.BinStore
import com.engemaa.fileflow.app.services.IndexGroupRebuild
import com.engemaa.fileflow.app.R

/**
 * The watch that lets a rule with "when something in the folder changes" run on
 * its own.
 *
 * It is a foreground service, because that is the only thing Android keeps alive
 * for this: the system will not let an app sit on a file watch in the background
 * without a notification saying so. The notification is the quietest one the
 * platform allows: low importance, no sound, no vibration, one plain line naming
 * what is being watched.
 *
 * The watching itself is the platform's own change events, through FileObserver
 * over inotify, so an idle watch costs nothing but an open descriptor per folder:
 * no polling, no waking up every few minutes to look at the same names. Changes
 * arrive in bursts (a copy is a create and then a close), so a change is acted on
 * once after a short quiet period rather than once per event.
 *
 * What this cannot do, and says in Settings as well as here:
 * - A force-stop of the app stops the service until the app is opened again.
 * - The system can kill it under memory pressure, and it comes back when the app
 *   is next opened.
 * - A folder the app only reaches through the single-folder picker cannot be
 *   watched: inotify needs a path, and that mode gives the app a document tree.
 * - The storage can report a change the app is not allowed to read, which is
 *   reported as a refused change and not acted on.
 */
class AutomationWatchService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val observers = mutableListOf<FileObserver>()
    private val runLock = Mutex()
    private var pending: Job? = null
    private lateinit var rules: AutomationRuleStore
    private lateinit var keeper: BinKeeper

    override fun onCreate() {
        super.onCreate()
        rules = AutomationRuleStore(this)
        // The bin is part of the app, not of the screen: an automatic run puts a
        // file in the bin exactly as a hand-run one does.
        val binStore = BinStore(this)
        keeper = BinKeeper(index = binStore, payloads = binStore, policy = BinPolicyStore(this).read())
        startForeground(NOTIFICATION_ID, notification(watchedNames = emptyList()))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        rebuild()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observers.forEach { runCatching { it.stopWatching() } }
        observers.clear()
        scope.cancel()
        super.onDestroy()
    }

    /** Watches every folder a rule with the change trigger names, and nothing else. */
    private fun rebuild() {
        observers.forEach { runCatching { it.stopWatching() } }
        observers.clear()

        val watching = rules.read().filter { rule ->
            rule.enabled && rule.trigger == AutomationTrigger.OnFolderChange
        }
        val folders = watching.flatMap { rule -> foldersOf(rule) }.distinct()
        folders.forEach { folder -> watch(folder) }

        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification(watching.map { it.name }))
        if (folders.isEmpty()) stopSelf()
    }

    /** The rule's folders, and the folders inside them when the rule says so. */
    private fun foldersOf(rule: AutomationRule): List<String> {
        val result = mutableListOf<String>()
        rule.folders.forEach { folder ->
            val directory = File(folder)
            if (!directory.isDirectory || !directory.canRead()) return@forEach
            result += directory.absolutePath
            if (rule.includeSubfolders) {
                directory.walkTopDown()
                    .maxDepth(SCAN_DEPTH)
                    .filter { it.isDirectory && it.canRead() }
                    .forEach { result += it.absolutePath }
            }
        }
        return result
    }

    private fun watch(folder: String) {
        val observer = object : FileObserver(folder, ALL_EVENTS) {
            override fun onEvent(event: Int, path: String?) {
                scheduleRun()
            }
        }
        runCatching { observer.startWatching() }.onSuccess { observers += observer }
    }

    /**
     * One run per burst.
     *
     * A copy into a watched folder arrives as several events, so the run waits for
     * a moment of quiet first. A second change while a run is going does not start
     * a second run: it marks that another is wanted, and one follows.
     */
    private fun scheduleRun() {
        pending?.cancel()
        pending = scope.launch {
            delay(QUIET_MILLIS)
            runLock.withLock {
                // A paused app watches nothing: the switch has to stop this path too,
                // or a change would run a rule he has just turned off.
                if (AutomationPauseStore(this@AutomationWatchService).paused()) return@withLock
                val watching = rules.read().filter { rule ->
                    rule.enabled && rule.trigger == AutomationTrigger.OnFolderChange
                }
                if (watching.isEmpty()) {
                    stopSelf()
                    return@withLock
                }
                watching.forEach { rule ->
                    val runner = AutomationRunner(
                        copyMemory = rules,
                        keeper = keeper,
                        notify = { title, text, runId ->
                        AutomationNotifications.show(this@AutomationWatchService, title, text, runId)
                    },
                        recorder = AutomationRunStore(this@AutomationWatchService),
                        catalog = AppCatalog(this@AutomationWatchService),
                        reindex = IndexGroupRebuild.of(this@AutomationWatchService),
                        outcomeWords = { outcome -> AutomationWords.runOutcome(this@AutomationWatchService, outcome) },
                        summaryWords = { facts -> AutomationWords.summary(this@AutomationWatchService, facts) },
                        queue = DeleteQueueStore(this@AutomationWatchService),
                        deleteReason = { rule, file ->
                            AutomationWords.matchReason(
                                this@AutomationWatchService,
                                AutomationExplainer.reason(rule, file),
                            )
                        },
                    )
                    // The watch takes the same gate as a rule he presses, so the two
                    // can never work on the same folder at the same moment.
                    val result = AutomationQueue.run(rule.name) { runner.run(rule) }
                    rules.saveLastRun(
                        rule.id,
                        LastRun(System.currentTimeMillis(), result.changed, result.refused),
                    )
                }
            }
        }
    }

    private fun notification(watchedNames: List<String>): android.app.Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            manager?.getNotificationChannel(CHANNEL_ID) == null
        ) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Watching folders",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Shown while an automation is watching a folder for changes"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
        val text = when {
            watchedNames.isEmpty() -> "Starting the folder watch"
            watchedNames.size == 1 -> "Watching folders for " + watchedNames.single()
            else -> "Watching folders for " + watchedNames.size + " automations"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Catfe is watching folders")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "automation-watch"
        private const val NOTIFICATION_ID = 4202
        private const val QUIET_MILLIS = 1500L
        private const val SCAN_DEPTH = 8

        /** Starts the watch, if the app is allowed to run one at all. */
        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, AutomationWatchService::class.java),
                )
            }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, AutomationWatchService::class.java)) }
        }
    }
}
