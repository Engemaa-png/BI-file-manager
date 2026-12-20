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

    /** Builds asked for while another was running, in the order they were asked for. */
    private val queued = ArrayDeque<IndexGroup>()

    /** The groups waiting their turn, so a screen can say which ones are waiting. */
    private val _waiting = MutableStateFlow<List<String>>(emptyList())
    val waiting: StateFlow<List<String>> = _waiting.asStateFlow()

    /** Says what is waiting, whenever the queue changes. */
    private fun publishQueue() {
        _waiting.value = synchronized(lock) { queued.map { it.id } }
    }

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
     * A build that is asked for while another is running does not get thrown away any more:
     * it waits its turn. He reported that starting one index blocked the rest - the second
     * request was simply refused - so the queue is what a person expects when they ask for
     * three groups to be built.
     */
    fun start(group: IndexGroup): Boolean {
        synchronized(lock) {
            if (job?.isActive == true || queued.any { it.id == group.id }) {
                if (queued.none { it.id == group.id }) queued.addLast(group)
                publishQueue()
                return true
            }
            queued.addLast(group)
            publishQueue()
        }
        pump()
        return true
    }

    /** Starts the next build in the queue, if nothing is running and something is waiting. */
    private fun pump() {
        val next: IndexGroup
        synchronized(lock) {
            if (job?.isActive == true) return
            next = queued.removeFirstOrNull() ?: run { publishQueue(); return }
            _progress.value = IndexBuildProgress(next.id, next.name, 0, running = true)
            publishQueue()
            job = scope.launch {
                val scanned = java.util.concurrent.atomic.AtomicInteger(0)
                try {
                    val built = buildIndexGroup(
                        store = store,
                        provider = provider,
                        rootFolderId = rootFolderId,
                        rootFolderName = rootFolderName,
                        group = next,
                        onScanFinished = onScanFinished,
                        onProgress = { count ->
                            scanned.set(count)
                            _progress.value = IndexBuildProgress(next.id, next.name, count, running = true)
                        },
                    )
                    lastResult = built
                    // Recorded here, at the one place every route goes through, so a build
                    // started from the sheet, the page or the app's own schedule all land in
                    // the history. Recording it on the screen that asked is how the sheet's
                    // builds went missing.
                    IndexBuilds.record(next)
                    _progress.value = IndexBuildProgress(
                        groupId = next.id,
                        groupName = next.name,
                        scanned = built.entries.size,
                        running = false,
                    )
                } catch (cancelled: CancellationException) {
                    _progress.value = null
                    throw cancelled
                } catch (error: Exception) {
                    lastResult = null
                    _progress.value = IndexBuildProgress(
                        groupId = next.id,
                        groupName = next.name,
                        scanned = scanned.get(),
                        running = false,
                        failed = true,
                    )
                }
                // The finished line stays long enough to read, then the bar goes. A queued
                // build starts after that, so the line he reads is the one that just landed.
                delay(FINISHED_LINE_MILLIS)
                _progress.compareAndSet(_progress.value, null)
                synchronized(lock) { job = null }
                pump()
            }
        }
    }

    /** Stops the build that is running, for a screen that offers a way out of it. */
    fun cancel() {
        synchronized(lock) {
            queued.clear()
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

    /**
     * Where a finished build is written down for the history.
     *
     * The app sets this once, because the history belongs to the browser rather than to the
     * screen that asked for the build, and a build outlives its screen.
     */
    @Volatile
    var recorder: ((IndexGroup) -> Unit)? = null

    /** Writes one finished build down, when something is listening. */
    fun record(group: IndexGroup) {
        recorder?.invoke(group)
    }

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
