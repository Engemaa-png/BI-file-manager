package com.engemaa.fileflow.app.services

import android.content.Context
import com.engemaa.fileflow.app.automation.AutomationOnIndexScan
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * A build that is running, or the one that just finished, as facts.
 *
 * No sentence is made here: the screen words it in the language that is on, and
 * the plural it needs is the screen's own resource.
 */
data class IndexBuildProgress(
    val groupId: String,
    val groupName: String,
    val scanned: Int,
    val running: Boolean,
    val failed: Boolean = false,
)

/**
 * The one place a build is started, so it outlives the screen that asked for it.
 *
 * He reported having to sit on the screen until an index finished. A build started
 * from a screen ran in that screen's own coroutine, so leaving the screen - or the
 * app going to the background - stopped it. This runs on the app's own scope: it
 * keeps going while he browses, and the progress it reports is what the main screen
 * shows.
 */
class IndexBuildRunner(
    private val store: SearchIndexStore,
    private val provider: StorageProvider,
    private val rootFolderId: String,
    private val rootFolderName: String,
    private val onScanFinished: () -> Unit = {},
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _progress = MutableStateFlow<IndexBuildProgress?>(null)
    private val lock = Any()
    private var job: Job? = null

    /** What the screen shows: a build running, the one that finished, or nothing. */
    val progress: StateFlow<IndexBuildProgress?> = _progress.asStateFlow()

    /** The build that finished last, for the line the screen words when it lands. */
    var lastResult: IndexBuildResult? = null
        private set

    /** Whether a build is running now. */
    val busy: Boolean get() = synchronized(lock) { job?.isActive == true }

    /**
     * Starts a build and returns at once.
     *
     * False when one is already running: two builds writing the same group would
     * fight over it, and the second would only repeat the first.
     */
    fun start(group: IndexGroup): Boolean = synchronized(lock) {
        if (job?.isActive == true) return false
        _progress.value = IndexBuildProgress(group.id, group.name, 0, running = true)
        job = scope.launch {
            val scanned = java.util.concurrent.atomic.AtomicInteger(0)
            try {
                val built = buildIndexGroup(
                    store = store,
                    provider = provider,
                    rootFolderId = rootFolderId,
                    rootFolderName = rootFolderName,
                    group = group,
                    onScanFinished = onScanFinished,
                    onProgress = { count ->
                        scanned.set(count)
                        _progress.value = IndexBuildProgress(group.id, group.name, count, running = true)
                    },
                )
                lastResult = built
                _progress.value = IndexBuildProgress(
                    groupId = group.id,
                    groupName = group.name,
                    scanned = built.entries.size,
                    running = false,
                )
            } catch (cancelled: CancellationException) {
                _progress.value = null
                throw cancelled
            } catch (error: Exception) {
                lastResult = null
                _progress.value = IndexBuildProgress(
                    groupId = group.id,
                    groupName = group.name,
                    scanned = scanned.get(),
                    running = false,
                    failed = true,
                )
            }
            // The finished line stays long enough to read, then the bar goes.
            delay(FINISHED_LINE_MILLIS)
            _progress.compareAndSet(_progress.value, null)
        }
        true
    }

    /** Stops the build that is running, for a screen that offers a way out of it. */
    fun cancel() {
        synchronized(lock) {
            job?.cancel()
            job = null
        }
        _progress.value = null
    }

    companion object {
        /** How long the "built" line stays after the build lands. */
        const val FINISHED_LINE_MILLIS = 8_000L
    }
}

/**
 * The app's one build runner.
 *
 * One per process, so a build started from the index page and the one the app
 * starts when a group is due are the same job rather than two walking the phone at
 * once.
 */
object IndexBuilds {

    @Volatile
    private var runner: IndexBuildRunner? = null

    fun of(
        context: Context,
        store: SearchIndexStore,
        provider: StorageProvider,
        rootFolderId: String,
        rootFolderName: String,
    ): IndexBuildRunner {
        runner?.let { return it }
        return synchronized(this) {
            runner ?: IndexBuildRunner(
                store = store,
                provider = provider,
                rootFolderId = rootFolderId,
                rootFolderName = rootFolderName,
                // A build the app starts itself is a scan the app began, so "after a scan"
                // rules run when it lands, the same as one he started.
                onScanFinished = { AutomationOnIndexScan.afterScan(context.applicationContext) },
            ).also { runner = it }
        }
    }
}
