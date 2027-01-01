package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.SearchNote
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.engemaa.fileflow.core.archive.ZipArchiveReader
import com.engemaa.fileflow.core.archive.ArchiveConflictChoice
import com.engemaa.fileflow.core.archive.ArchiveConflictRules
import com.engemaa.fileflow.core.archive.ArchiveDefaults
import com.engemaa.fileflow.core.archive.ArchiveLimits
import com.engemaa.fileflow.core.archive.ArchivePassword
import com.engemaa.fileflow.core.archive.ArchivePaths
import com.engemaa.fileflow.core.archive.ArchiveProblem
import com.engemaa.fileflow.core.archive.ArchiveException
import com.engemaa.fileflow.core.archive.ArchiveRules
import com.engemaa.fileflow.core.archive.ArchiveCheck
import com.engemaa.fileflow.core.archive.ArchiveCheckResult
import com.engemaa.fileflow.core.archive.ArchiveEntryReader
import com.engemaa.fileflow.core.archive.ArchiveInspector
import com.engemaa.fileflow.core.archive.ExtractionPlan
import com.engemaa.fileflow.core.archive.ZipEntryInfo
import com.engemaa.fileflow.core.archive.automatic
import com.engemaa.fileflow.core.archive.ExtractionRules
import com.engemaa.fileflow.core.archive.ExistingNameChoice
import com.engemaa.fileflow.core.archive.LimitBehaviour
import com.engemaa.fileflow.core.archive.OversizedFile
import com.engemaa.fileflow.core.archive.PlannedZipSink
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.core.archive.CompressionLevel
import com.engemaa.fileflow.core.archive.SevenZArchiveReader
import com.engemaa.fileflow.core.archive.SplitVolumes
import java.io.InputStream
import com.engemaa.fileflow.core.archive.SplitReading
import com.engemaa.fileflow.core.archive.MemoryZipSink
import com.engemaa.fileflow.core.archive.TarCreator
import com.engemaa.fileflow.core.archive.VolumeCutter
import com.engemaa.fileflow.core.archive.TarArchiveReader
import com.engemaa.fileflow.core.archive.TarExtractor
import com.engemaa.fileflow.core.archive.SevenZCreator
import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.bin.BinTrigger
import com.engemaa.fileflow.core.archive.SevenZExtractor
import com.engemaa.fileflow.core.archive.ZipCreator
import com.engemaa.fileflow.core.archive.ZipExtractor
import com.engemaa.fileflow.core.archive.ZipPasswordArchive
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.ConflictPolicy
import com.engemaa.fileflow.core.model.FileNames
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.FilePropertyBuilder
import com.engemaa.fileflow.core.model.SortDirection
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.TrackChange
import com.engemaa.fileflow.core.model.TransferProgress
import com.engemaa.fileflow.core.storage.ShareUriSource
import com.engemaa.fileflow.core.storage.StorageErrors
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.operations.CrossTransfer
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.operations.FileSearchEngine
import com.engemaa.fileflow.core.operations.SearchLimits
import com.engemaa.fileflow.core.operations.FileTools
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry
import com.engemaa.fileflow.core.model.CollectionRules
import com.engemaa.fileflow.core.model.BatchRename
import com.engemaa.fileflow.core.model.PreviewRules
import com.engemaa.fileflow.core.model.DiffKind
import com.engemaa.fileflow.core.model.DiffStrictness
import com.engemaa.fileflow.core.model.RenamePattern
import com.engemaa.fileflow.core.model.TextBytes
import com.engemaa.fileflow.core.model.TextDiff
import com.engemaa.fileflow.core.model.TextReplace
import com.engemaa.fileflow.core.model.SizeFormat
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.index.IndexSearchRules
import com.engemaa.fileflow.core.index.IndexRevalidation
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.SortSpec
import com.engemaa.fileflow.core.model.LoggedEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.RedoRules
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.model.OperationLogRules
import com.engemaa.fileflow.core.model.PreviewKind
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.IconRules
import com.engemaa.fileflow.core.model.ClashSide
import com.engemaa.fileflow.core.model.ConflictRules
import com.engemaa.fileflow.core.model.JournalEntry
import com.engemaa.fileflow.core.model.RepeatKind
import com.engemaa.fileflow.core.model.RepeatRequest
import com.engemaa.fileflow.core.model.JournalState
import com.engemaa.fileflow.core.model.OperationJournal
import com.engemaa.fileflow.core.model.OperationReport
import com.engemaa.fileflow.core.model.TagAssignment
import com.engemaa.fileflow.core.model.TagRules
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.operations.SearchOutcome
import com.engemaa.fileflow.core.operations.transferReport
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.engemaa.fileflow.feature.browser.dialogs.ArchiveConflictRequest
import com.engemaa.fileflow.feature.browser.dialogs.ArchiveBrowse
import com.engemaa.fileflow.feature.browser.dialogs.PreviewEntry
import com.engemaa.fileflow.feature.browser.dialogs.PreviewState
import com.engemaa.fileflow.feature.browser.dialogs.entryKey
import com.engemaa.fileflow.feature.browser.list.HiddenFilesRepository
import com.engemaa.fileflow.feature.browser.list.ManualOrderRepository
import com.engemaa.fileflow.feature.browser.list.visibleFiles
import com.engemaa.fileflow.feature.browser.search.PathEntry
import com.engemaa.fileflow.feature.browser.search.PathQuery
import com.engemaa.fileflow.feature.browser.search.SavedSearch
import com.engemaa.fileflow.feature.browser.search.SearchQuery
import com.engemaa.fileflow.feature.browser.search.SearchRank
import com.engemaa.fileflow.feature.browser.search.SearchScope
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.feature.browser.pages.HistorySettingsRepository
import com.engemaa.fileflow.feature.browser.ports.ArchiveBridge
import com.engemaa.fileflow.feature.browser.ports.ArchiveExtractSetup
import com.engemaa.fileflow.feature.browser.ports.ErrorWords
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptions
import com.engemaa.fileflow.feature.browser.ports.ArchiveOptionsRepository
import com.engemaa.fileflow.feature.browser.ports.RarBridge
import com.engemaa.fileflow.feature.browser.ports.AutoFavouriteRepository
import com.engemaa.fileflow.feature.browser.ports.AutoFavourites
import com.engemaa.fileflow.feature.browser.ports.BinBridge
import com.engemaa.fileflow.feature.browser.ports.OpensBridge
import com.engemaa.fileflow.feature.browser.ports.RecentDeleteBridge
import com.engemaa.fileflow.feature.browser.ports.SavedSearchBridge
import com.engemaa.fileflow.feature.browser.ports.SecretBridge
import com.engemaa.fileflow.core.secret.SecretGesture
import com.engemaa.fileflow.core.secret.SecretFile
import com.engemaa.fileflow.core.secret.SecretGestureRules
import java.io.ByteArrayInputStream
import java.io.File
import com.engemaa.fileflow.feature.browser.ports.BinBridge.BinKeep
import com.engemaa.fileflow.feature.browser.ports.CollectionRepository
import com.engemaa.fileflow.feature.browser.ports.DetailField
import com.engemaa.fileflow.feature.browser.ports.DetailSettings
import com.engemaa.fileflow.feature.browser.ports.DetailSettingsRepository
import com.engemaa.fileflow.feature.browser.ports.Favourite
import com.engemaa.fileflow.feature.browser.ports.FavouritesRepository
import com.engemaa.fileflow.feature.browser.ports.IconRepository
import com.engemaa.fileflow.feature.browser.ports.IndexBridge
import com.engemaa.fileflow.feature.browser.ports.LastFolderRepository
import com.engemaa.fileflow.feature.browser.ports.ListingCache
import com.engemaa.fileflow.feature.browser.ports.OperationHistoryRepository
import com.engemaa.fileflow.feature.browser.ports.OperationPlan
import com.engemaa.fileflow.feature.browser.ports.SortRepository
import com.engemaa.fileflow.feature.browser.ports.TagRepository
import com.engemaa.fileflow.feature.browser.ports.ViewModeRepository
import com.engemaa.fileflow.feature.browser.ports.WatchState
import com.engemaa.fileflow.feature.browser.ports.WatchedFile
import com.engemaa.fileflow.feature.browser.ports.WatchedFiles
import com.engemaa.fileflow.feature.browser.ports.WatchedFilesRepository
import com.engemaa.fileflow.feature.browser.ports.asSearchHit
import com.engemaa.fileflow.feature.browser.ports.planDelete
import com.engemaa.fileflow.feature.browser.ports.FolderContents

/**
 * Holds the state of one browser session: where the user is, what is there,
 * what is selected and what is on the clipboard.
 *
 * Every file change goes through [FileOperationEngine], so the UI never
 * touches a stream itself and never runs file work on the main thread.
 */
/** How big a followed file may be before its fingerprint is not taken on the way in. */
private const val WATCH_HASH_LIMIT = 8L * 1024 * 1024

class BrowserViewModel(
    private val provider: StorageProvider,
    private val engine: FileOperationEngine,
    private val archiveBridge: ArchiveBridge,
    private val binBridge: BinBridge? = null,
    private val shareUriSource: ShareUriSource? = null,
    private val favouritesRepository: FavouritesRepository? = null,
    private val manualOrderRepository: ManualOrderRepository? = null,
    private val iconRepository: IconRepository? = null,
    private val tagRepository: TagRepository? = null,
    private val collectionRepository: CollectionRepository? = null,
    private val historyRepository: OperationHistoryRepository? = null,
    private val historySettings: HistorySettingsRepository? = null,
    private val sortRepository: SortRepository? = null,
    private val lastFolderRepository: LastFolderRepository? = null,
    private val viewModeRepository: ViewModeRepository? = null,
    private val hiddenFilesRepository: HiddenFilesRepository? = null,
    private val journal: OperationJournal? = null,
    /** The last reading of each folder, kept so a server folder opens instantly. */
    private val listingCache: ListingCache? = null,
    private val indexBridge: IndexBridge? = null,
    private val secretBridge: SecretBridge? = null,
    /** The copy a delete leaves behind for five minutes when the bin is off. */
    private val recentDeletes: RecentDeleteBridge? = null,
    /** How often each file has been opened, which is what the search ranks with. */
    private val opens: OpensBridge? = null,
    /** The questions he asked to keep, so a search he runs often is one tap. */
    private val savedSearchBridge: SavedSearchBridge? = null,
    /** The files he asked the app to keep an eye on, checked each time a place opens. */
    private val watchedFiles: WatchedFilesRepository? = null,
    /** The folders the device already has, offered as favourites until he removes one. */
    private val deviceFolders: List<StorageFile> = emptyList(),
    private val autoFavourites: AutoFavouriteRepository? = null,
    private val archiveOptions: ArchiveOptionsRepository? = null,
    /** Opening RAR, when this build carries the extra that reads it. */
    private val rarBridge: RarBridge? = null,
    private val detailSettings: DetailSettingsRepository? = null,
    private val rootFolderId: String,
    private val rootFolderName: String,
    /** Whether the root's own name is the app's word for the phone's storage. */
    private val rootNameIsTheAppsOwn: Boolean = false,
    /** Where a place wants the browser to start, when it has a folder of its own in mind. */
    private val startFolderId: String? = null,
    /** The sentences for what went wrong, in the language he is reading. */
    private val errorWords: ErrorWords = ErrorWords.English,
    private val zipExtractor: ZipExtractor = ZipExtractor(),
    private val sevenZReader: SevenZArchiveReader = SevenZArchiveReader(),
    private val sevenZExtractor: SevenZExtractor = SevenZExtractor(),
    private val zipCreator: ZipCreator = ZipCreator(),
    private val sevenZCreator: SevenZCreator = SevenZCreator(),
    private val tarCreator: TarCreator = TarCreator(),
    private val zipReader: ZipArchiveReader = ZipArchiveReader(),
) : ViewModel() {

    private val _state = MutableStateFlow(
        BrowserUiState(
            deviceStorageRootId = rootFolderId.takeIf { rootNameIsTheAppsOwn },
        ),
    )
    val state: StateFlow<BrowserUiState> = _state.asStateFlow()

    private val searchEngine = FileSearchEngine(provider)

    /** The archive place a single entry was opened from, so closing it goes back there. */
    private var archivePlace: PreviewState? = null

    /** The two folder choices, read when they are used so a change applies at once. */
    private fun options(): ArchiveOptions = archiveOptions?.read() ?: ArchiveOptions()

    /**
     * The character set an old ZIP's names are read in.
     *
     * Read at the moment of use, like the rest of the settings, so changing it and opening
     * the archive again is enough: nothing has to be restarted for the names to come out
     * right. UTF-8 when the phone does not have the chosen charset, because a name read in
     * the wrong charset is a nuisance and a crash is not.
     */
    private fun zipCharset() = options().zipCharset.charset()

    /**
     * The same scan with more room, for a search that reaches the whole storage:
     * a device tree is deeper and wider than one folder, and stopping at the
     * first few thousand entries would answer "no matches" to a file that is
     * there.
     */
    private val deepSearchEngine = FileSearchEngine(
        provider = provider,
        limits = SearchLimits(maxDepth = 24, maxEntries = 20000, maxResults = 400),
    )

    /**
     * The engine behind "Full scan": the whole device, with room to walk it.
     *
     * The other two scans are bounded tightly because they are asked constantly while he
     * types. This one is asked on purpose, once, and its answer is meant to be "everywhere",
     * so the bounds are there only to stop a tree that loops or a provider that never ends:
     * sixty-four levels, two hundred thousand entries, two thousand results. When it does
     * stop at one of them the outcome says so, and the line under the count says it too -
     * a full scan that quietly stopped short is the fault he reported with the fingerprint
     * search.
     */
    private val fullScanEngine = FileSearchEngine(
        provider = provider,
        limits = SearchLimits(maxDepth = 64, maxEntries = 200_000, maxResults = 2000),
    )
    private val fileTools = FileTools(provider)
    private var searchJob: Job? = null

    /** The folder whose rows the list is waiting for, which is the last one opened. */
    private var askedFolderId: String? = null
    /** The walk behind the folders a typed path offers. */
    private var pathJob: Job? = null
    /** Where a collection place was opened from, so back returns there. */
    private var placeReturn: Pair<List<Crumb>, String?>? = null
    private var operationJob: Job? = null

    /** The fingerprint search's own job, so nothing else in the app cancels it. */
    private var hashJob: Job? = null
    /** Counting the folders inside each folder in the list. */
    private var countJob: Job? = null
    /** The archive waiting for his answer about a name that would appear twice. */
    private var pendingArchive: PendingArchive? = null

    private val _events = MutableSharedFlow<BrowserEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<BrowserEvent> = _events.asSharedFlow()

    init {
        _state.update {
            it.copy(
                crumbs = listOf(Crumb(rootFolderId, rootFolderName)),
                favourites = favouritesRepository?.all() ?: emptyList(),
                autoFavourites = AutoFavourites.visible(
                    deviceFolders = deviceFolders,
                    pinned = favouritesRepository?.all() ?: emptyList(),
                    removed = autoFavourites?.removed() ?: emptySet(),
                ),
                iconOverrides = iconRepository?.overrides() ?: IconOverrides(),
                tags = tagRepository?.assignment() ?: TagAssignment(),
                collections = collectionRepository?.all() ?: emptyList(),
                history = historyRepository?.all() ?: emptyList(),
                historyKeep = historySettings?.keep() ?: OperationLogRules.MAX_ENTRIES,
                historyRecording = historySettings?.recording() ?: true,
                savedSearches = savedSearchBridge?.all() ?: emptyList(),
                sort = sortRepository?.sort() ?: SortSpec(),
                viewMode = viewModeRepository?.viewMode() ?: ViewMode.LIST,
                showHidden = hiddenFilesRepository?.showHidden() ?: false,
                indexGroups = indexBridge?.groups() ?: emptyList(),
                detailSettings = detailSettings?.read() ?: DetailSettings(),
                watched = watchedFiles?.all(provider.providerId)
                    ?.map { watched -> watched.fileId }
                    ?.toSet()
                    ?: emptySet(),
                tracking = watchedFiles?.all(provider.providerId).orEmpty(),
            )
        }
        openLastFolder()
        checkWatchedFiles()
    }

    /**
     * Looks at the files he follows, once, when a place opens.
     *
     * A check at open, not a watch in the background: the app only knows what a file looks
     * like when it is allowed to ask, so it asks once and says what changed. A file in a
     * place he is not signed in to is left for the next time he is.
     */
    private fun checkWatchedFiles() {
        val store = watchedFiles ?: return
        val watched = store.all(provider.providerId)
        if (watched.isEmpty()) return
        viewModelScope.launch {
            val notices = mutableListOf<WatchNotice>()
            // What is inside each followed folder, looked at once and before anything is
            // compared: a child that left one folder and turned up in another is the only
            // evidence there is for a move, and it has to come from the other folder's own
            // look, not from a guess.
            val inside = mutableMapOf<String, List<StorageFile>>()
            watched.filter { it.isFolder }.forEach { one ->
                runCatching { provider.list(one.fileId) }.getOrNull()?.let { children ->
                    inside[one.fileId] = children
                }
            }
            // Which followed folder each child was seen in, by id, which is the identity a
            // move keeps and a copy does not.
            val seenIn = mutableMapOf<String, String>()
            inside.forEach { (folderId, children) ->
                val where = watched.firstOrNull { it.fileId == folderId }?.name.orEmpty()
                children.forEach { child -> seenIn[child.id] = where }
            }
            watched.forEach { one ->
                val children = inside[one.fileId]
                // Every other place, so a move is never proved by the place it left.
                val elsewhere = seenIn.filterKeys { it != one.fileId }
                val couldNotList = one.isFolder && children == null
                val now = try {
                    provider.get(one.fileId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // A place that will not answer is not a file that went away. It is
                    // written down as what it is - a look that could not happen - so the
                    // log never turns an offline server into a delete.
                    store.add(
                        WatchedFiles.withLog(
                            one,
                            WatchedFiles.events(
                                one,
                                now = null,
                                atMillis = System.currentTimeMillis(),
                                couldNotLook = true,
                            ),
                        ),
                    )
                    return@forEach
                }
                val state = WatchedFiles.stateOf(
                    one,
                    now,
                    children.orEmpty(),
                )
                // The size and the date say something happened; the hash says what. A file
                // that was only touched has a new date and the same contents, and calling
                // that an edit would fill his log with noise - which is why he asked for the
                // hash by name. It is taken only when the two cheap facts disagree.
                val fresh = if (state == WatchState.CHANGED && now != null && !one.isFolder) {
                    runCatching { fileTools.sha256(now.id) }.getOrNull()
                } else {
                    null
                }
                val changed = when {
                    state == WatchState.UNCHANGED -> false
                    state == WatchState.CHANGED && fresh != null && one.sha == fresh -> false
                    else -> true
                }
                if (changed) {
                    notices += WatchNotice(name = now?.name ?: one.name, state = state)
                    // The line stays: the notice is what he sees when the app opens, the log
                    // is what he can come back to. An edit the hash disproved is not a line.
                    val events = WatchedFiles
                        .events(
                            watched = one,
                            now = now,
                            atMillis = System.currentTimeMillis(),
                            children = children.orEmpty(),
                            elsewhere = elsewhere,
                            couldNotList = couldNotList,
                        )
                        .filterNot {
                            it.change == TrackChange.EDITED && fresh != null && one.sha == fresh
                        }
                    val brought = if (now != null) {
                        WatchedFiles.refreshed(one, now, fresh, children.orEmpty())
                    } else {
                        one
                    }
                    store.add(WatchedFiles.withLog(brought, events))
                    // And in the history, which is where he looks for what happened: one
                    // row per check that found something, naming the thing and saying the
                    // change was not the app's own doing.
                    record(
                        kind = LoggedOperationKind.TRACKED,
                        entries = listOf(
                            LoggedEntry(
                                name = now?.name ?: one.name,
                                fromPath = one.parentId,
                            ),
                        ),
                    )
                }
            }
            if (notices.isNotEmpty()) {
                _state.update { it.copy(watchNotices = notices) }
            }
        }
    }

    /**
     * Starts or stops following one item, from its row in the list.
     *
     * The same store and the same record as the switch in the details sheet, so there is one
     * idea of what following something means, whichever way he got to it.
     */
    /** Opens the page holding everything followed. */
    fun openTracking() {
        _state.update {
            it.copy(
                tracking = watchedFiles?.all(provider.providerId).orEmpty(),
                trackingOpen = true,
            )
        }
    }

    fun closeTracking() {
        _state.update { it.copy(trackingOpen = false) }
    }

    fun toggleTracking(file: StorageFile) {
        val store = watchedFiles ?: return
        val already = file.id in _state.value.watched
        if (already) {
            store.remove(provider.providerId, file.id)
        } else {
            viewModelScope.launch {
                val sha = if (!file.isDirectory && (file.size ?: 0L) <= WATCH_HASH_LIMIT) {
                    runCatching { fileTools.sha256(file.id) }.getOrNull()
                } else {
                    null
                }
                // A folder is followed by what is inside it, so the first look is taken now
                // rather than at the next open: a log that starts with everything added at
                // once is not a log.
                val children = if (file.isDirectory) {
                    runCatching { provider.list(file.id) }.getOrNull().orEmpty()
                } else {
                    emptyList()
                }
                store.add(WatchedFiles.record(provider.providerId, file, sha, children))
            }
        }
        _state.update {
            it.copy(watched = if (already) it.watched - file.id else it.watched + file.id)
        }
        setMessage(
            Message.Words(
                if (already) R.string.msg_tracking_stopped else R.string.msg_tracking_started,
            ),
        )
    }

    /** Starts or stops following the file the details sheet is showing. */
    fun toggleWatch() {
        val properties = _state.value.properties ?: return
        val store = watchedFiles ?: return
        val id = properties.fileId
        if (id.isBlank()) return
        val already = id in _state.value.watched
        if (already) {
            store.remove(provider.providerId, id)
        } else {
            val file = _state.value.items.firstOrNull { it.id == id }
            if (file != null) {
                // The fingerprint is taken once, now, so a later check can say whether the
                // contents changed rather than only that the date did. A big file is left
                // without one: hashing it on the way in would be a wait he did not ask for,
                // and the size and the date still catch a change.
                viewModelScope.launch {
                    val sha = if (!file.isDirectory && (file.size ?: 0L) <= WATCH_HASH_LIMIT) {
                        runCatching { fileTools.sha256(file.id) }.getOrNull()
                    } else {
                        null
                    }
                    store.add(WatchedFiles.record(provider.providerId, file, sha))
                }
            } else {
                store.add(
                    WatchedFile(
                        providerId = provider.providerId,
                        fileId = id,
                        name = properties.name,
                        size = null,
                        modifiedAt = properties.modifiedAt,
                        parentId = null,
                    ),
                )
            }
        }
        _state.update {
            it.copy(watched = if (already) it.watched - id else it.watched + id)
        }
    }

    fun dismissUndone() {
        _state.update { it.copy(undoneNotice = false) }
    }

    fun dismissWatchNotices() {
        _state.update { it.copy(watchNotices = emptyList()) }
    }

    /**
     * Starts where the app was left, if that folder can still be read.
     *
     * A saved position is a convenience, never a trap: if the folder has gone,
     * the app opens the root and says nothing about it.
     */
    private fun openLastFolder() {
        val saved = lastFolderRepository?.last(provider.providerId, rootFolderId).orEmpty()
        val lastId = saved.lastOrNull()?.first
        if (lastId == null) {
            openStartFolder()
            return
        }
        viewModelScope.launch {
            val reachable = try {
                provider.get(lastId) != null
            } catch (error: Exception) {
                false
            }
            if (reachable) {
                _state.update {
                    it.copy(crumbs = saved.map { (id, name) -> Crumb(id, name) })
                }
                load(lastId)
            } else {
                lastFolderRepository?.save(provider.providerId, rootFolderId, emptyList())
                openStartFolder()
            }
        }
    }

    /**
     * Where this place asked to start, when he saved a folder for it.
     *
     * A saved server can name the folder it opens on. It is only a starting point: if the
     * folder has gone, the top folder opens and the screen says why, rather than leaving him
     * on a screen that cannot read anything.
     */
    private fun openStartFolder() {
        val start = startFolderId?.takeIf { it.isNotBlank() && it != rootFolderId }
        if (start == null) {
            openRootAndSayIfTheHomeWasGuessed()
            return
        }
        viewModelScope.launch {
            // What he saved is a path as the server writes it; the browser works in its own
            // ids, which start at the account's home. Asking for the id first is what stops
            // an absolute path from being read as one more folder under the home.
            val id = try {
                provider.startIdFor(start)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            if (id == null) {
                _state.update { it.copy(startNotice = StartNotice.OUTSIDE_HOME) }
                load(rootFolderId)
                return@launch
            }
            val folder = try {
                provider.get(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            if (folder != null) {
                _state.update { it.copy(crumbs = crumbsFor(id, folder.name)) }
                load(id)
            } else {
                _state.update { it.copy(startNotice = StartNotice.FOLDER_MISSING) }
                load(rootFolderId)
            }
        }
    }

    /**
     * The top folder, and the reason when the top is not really the account's home.
     *
     * A place that cannot say where its ids start is opened at its own root, which from the
     * outside looks like the app ignoring the home. Saying it is the difference between a
     * limit and a bug.
     */
    private fun openRootAndSayIfTheHomeWasGuessed() {
        load(rootFolderId)
        if (provider.startWasGuessed) {
            _state.update { it.copy(startNotice = StartNotice.HOME_GUESSED) }
        }
    }

    /**
     * The trail above a folder named by its path.
     *
     * A path is what a server understands, so each step of it becomes a crumb with its own
     * name: "up" then means the folder above, rather than a jump to the top.
     */
    private fun crumbsFor(path: String, name: String): List<Crumb> {
        val base = if (rootFolderId.endsWith("/")) rootFolderId else rootFolderId + "/"
        val relative = when {
            path == rootFolderId -> ""
            path.startsWith(base) -> path.removePrefix(base)
            // A folder that is not under this root cannot be described as a trail from it, so
            // it is named as itself with the root above it.
            else -> return listOf(Crumb(rootFolderId, rootFolderName), Crumb(path, name))
        }
        val crumbs = mutableListOf(Crumb(rootFolderId, rootFolderName))
        var built = rootFolderId
        relative.split('/').filter { it.isNotEmpty() }.forEach { part ->
            built = if (built.endsWith("/")) built + part else built + "/" + part
            crumbs += Crumb(built, part)
        }
        return crumbs
    }

    /** Remembers where the user is, so the next launch starts there. */
    private fun rememberPosition() {
        val repository = lastFolderRepository ?: return
        val crumbs = _state.value.crumbs
        repository.save(
            provider.providerId,
            rootFolderId,
            crumbs.map { it.id to it.name },
        )
    }

    fun refresh() {
        val state = _state.value
        val collection = state.collectionPlace
        if (collection != null && state.atCollectionRoot) {
            trackedLaunch { loadCollectionPlace(collection) }
            return
        }
        state.folderId?.let { load(it) }
    }

    /**
     * Keeps the open tab in step with where he has gone.
     *
     * Every way of moving - opening a folder, a crumb, going up - ends here, so the tab
     * strip cannot show one folder while the list shows another.
     */
    private fun tabsFollow(
        state: BrowserUiState,
        folderId: String,
        crumbs: List<Crumb>,
    ): BrowserUiState {
        val title = crumbs.lastOrNull()?.name.orEmpty()
        // The first folder he opens becomes the first tab, so there is always one and the
        // strip only ever has to decide whether a second exists.
        if (state.tabs.isEmpty()) {
            val first = BrowserTab(
                id = java.util.UUID.randomUUID().toString(),
                folderId = folderId,
                title = title,
                crumbs = crumbs,
            )
            return state.copy(tabs = listOf(first), activeTabId = first.id)
        }
        val activeId = state.activeTabId ?: return state
        return state.copy(
            tabs = state.tabs.map { tab ->
                if (tab.id == activeId) {
                    tab.copy(folderId = folderId, title = title, crumbs = crumbs)
                } else {
                    tab
                }
            },
        )
    }

    /** How many folders can be open at once. Past this the oldest one has to go. */
    private val tabLimit = 5

    /** Opens the folder he is looking at as a second tab. */
    /**
     * Shows or hides the dot files, and reads the folder again so the change is on screen
     * at once rather than at the next visit.
     */
    fun setShowHidden(showHidden: Boolean) {
        hiddenFilesRepository?.save(showHidden)
        _state.update { it.copy(showHidden = showHidden) }
        _state.value.folderId?.let { folder -> load(folder) }
    }

    fun openTab() {
        val state = _state.value
        val folderId = state.folderId ?: return
        if (state.tabs.size >= tabLimit) {
            setMessage(Message.Words(R.string.msg_tab_limit, listOf(tabLimit)))
            return
        }
        val tab = BrowserTab(
            id = java.util.UUID.randomUUID().toString(),
            folderId = folderId,
            title = state.crumbs.lastOrNull()?.name.orEmpty(),
            crumbs = state.crumbs,
        )
        _state.update { it.copy(tabs = it.tabs + tab, activeTabId = tab.id) }
    }

    /** Switches to a tab, showing the folder it was left on. */
    fun switchTab(id: String) {
        val tab = _state.value.tabs.firstOrNull { it.id == id } ?: return
        if (_state.value.searchQuery.isNotEmpty()) closeSearch()
        _state.update {
            it.copy(
                activeTabId = tab.id,
                folderId = tab.folderId,
                crumbs = tab.crumbs,
                collectionPlaceId = null,
            )
        }
        load(tab.folderId)
    }

    /** Closes a tab. The last one stays: a browser with no tab has nothing to show. */
    fun closeTab(id: String) {
        val state = _state.value
        if (state.tabs.size <= 1) return
        val index = state.tabs.indexOfFirst { it.id == id }
        if (index < 0) return
        val left = state.tabs.filterNot { it.id == id }
        val wasActive = state.activeTabId == id
        _state.update { it.copy(tabs = left, activeTabId = if (wasActive) null else it.activeTabId) }
        if (wasActive) {
            val next = left[index.coerceAtMost(left.lastIndex)]
            switchTab(next.id)
        }
    }

    fun openFolder(folder: StorageFile) {
        // Inside a collection, opening a folder it holds is still inside the collection: the
        // way back to where the collection was opened from has to survive that, or the exit
        // at the bottom of the screen has nowhere to go and he is stuck in the folder.
        if (_state.value.collectionPlaceId == null) placeReturn = null
        val existing = _state.value.crumbs.indexOfFirst { it.id == folder.id }
        val crumbs = if (existing >= 0) {
            _state.value.crumbs.take(existing + 1)
        } else {
            _state.value.crumbs + Crumb(folder.id, folder.name)
        }
        _state.update {
            tabsFollow(
                state = it.copy(
                    crumbs = crumbs,
                ),
                folderId = folder.id,
                crumbs = crumbs,
            )
        }
        load(folder.id)
    }

    /**
     * Opens a favourite folder, from wherever he is.
     *
     * Inside a collection the answer depends on the collection: a folder it holds
     * is opened there, under the collection in the breadcrumb, and one it does not
     * hold takes him back to the storage first. Opening a folder inside a
     * collection it is not part of would be a lie about where he is.
     */
    fun openFavourite(id: String, name: String) {
        val bookmark = _state.value.favourites.firstOrNull { it.id == id }
        val parentId = bookmark?.takeIf { it.isFile }?.parentId
        if (parentId != null) {
            // A bookmarked file is reached by going to the folder that holds it and marking
            // it there, so what he sees is the file itself rather than a folder to hunt in.
            openFolderById(parentId, bookmark.parentName ?: "")
            _state.update {
                it.copy(selection = setOf(id), selectionMode = true, message = Message.Words(R.string.msg_bookmarked, listOf(name)))
            }
            return
        }
        val state = _state.value
        val place = state.collectionPlace
        if (place == null) {
            openFolderById(id, name)
            return
        }
        if (place.entries.any { entry -> entry.fileId == id && entry.isDirectory }) {
            _state.update {
                it.copy(
                    crumbs = it.crumbs + Crumb(id, name),
                    selection = emptySet(), picked = emptyMap(),
                    selectionMode = false,
                )
            }
            load(id)
            return
        }
        val (crumbs, _) = placeReturn ?: (state.crumbs to null)
        placeReturn = null
        _state.update {
            it.copy(
                collectionPlaceId = null,
                crumbs = crumbs.ifEmpty { listOf(Crumb(rootFolderId, rootFolderName)) },
                missingEntries = emptySet(),
            )
        }
        openFolderById(id, name)
    }

    /** Takes him to the folder the last extraction filled. */
    fun openLandedFolder() {
        val notice = _state.value.landedNotice ?: return
        _state.update { it.copy(landedNotice = null) }
        openFolderById(notice.folderId, notice.folderName)
    }

    /** He let the notice go: it is said once and not again. */
    fun dismissLandedNotice() {
        _state.update { it.copy(landedNotice = null) }
    }

    /** Opens a folder by id, used by the shortcut row above the list. */
    fun openFolderById(folderId: String, folderName: String) {
        // Moving somewhere else ends a search that was running here.
        if (_state.value.searchQuery.isNotEmpty()) closeSearch()
        val existing = _state.value.crumbs.indexOfFirst { it.id == folderId }
        val crumbs = if (existing >= 0) {
            _state.value.crumbs.take(existing + 1)
        } else {
            _state.value.crumbs + Crumb(folderId, folderName)
        }
        _state.update {
            tabsFollow(
                state = it.copy(crumbs = crumbs),
                folderId = folderId,
                crumbs = crumbs,
            )
        }
        load(folderId)
    }

    fun openCrumb(crumb: Crumb) {
        if (_state.value.searchQuery.isNotEmpty()) closeSearch()
        val place = _state.value.collectionPlace
        if (place != null && crumb.id == place.id) {
            // The collection is the whole of its own place: from the collection's own list
            // there is nothing above it to list, and from a folder opened inside it the way
            // back is the collection's list again. Either way the provider is never asked
            // about an id that is a collection and not a folder.
            if (_state.value.atCollectionRoot) return
            _state.update {
                it.copy(
                    crumbs = listOf(Crumb(place.id, place.name)),
                    selection = emptySet(), picked = emptyMap(),
                    selectionMode = false,
                    isLoading = true,
                    errorMessage = null,
                )
            }
            trackedLaunch { loadCollectionPlace(place) }
            return
        }
        val index = _state.value.crumbs.indexOfFirst { it.id == crumb.id }
        if (index < 0) return
        _state.update {
            tabsFollow(
                state = it.copy(
                    crumbs = it.crumbs.take(index + 1),
                ),
                folderId = crumb.id,
                crumbs = it.crumbs.take(index + 1),
            )
        }
        load(crumb.id)
    }

    /** Back arrow: up one level, or null when already at the granted folder. */
    fun navigateUp(): Boolean {
        if (_state.value.atCollectionRoot) {
            leaveCollectionPlace()
            return true
        }
        val crumbs = _state.value.crumbs
        if (crumbs.size <= 1) return false
        val target = crumbs[crumbs.size - 2]
        openCrumb(target)
        return true
    }

    fun onFileClicked(file: StorageFile) {
        if (_state.value.selectionMode) {
            toggleSelection(file)
            return
        }
        if (file.isDirectory) {
            openFolder(file)
        } else {
            opens?.record(file.providerId, file.id)
            _events.tryEmit(BrowserEvent.OpenFile(file))
        }
    }

    /** Turns on selection mode with nothing selected yet. */
    fun enterSelectionMode() {
        _state.update { it.copy(selectionMode = true) }
    }

    fun toggleSelection(file: StorageFile) {
        _state.update { current ->
            if (file.id in current.picked) {
                current.copy(
                    selection = current.selection - file.id,
                    picked = current.picked - file.id,
                    selectionMode = current.picked.size > 1,
                )
            } else {
                current.copy(
                    selection = current.selection + file.id,
                    picked = current.picked + (file.id to PickedFile(file, pathOf(current))),
                    selectionMode = true,
                )
            }
        }
    }

    /** Adds everything in the folder on screen, keeping what he picked in other folders. */
    fun selectAll() {
        _state.update { current ->
            val path = pathOf(current)
            val picked = current.picked.toMutableMap()
            current.items.forEach { item -> picked[item.id] = PickedFile(item, path) }
            current.copy(
                selection = current.selection + current.items.map { it.id },
                picked = picked,
                selectionMode = true,
            )
        }
    }

    /** Takes one item out of the selection, from the list of what is selected. */
    fun removeFromSelection(id: String) {
        _state.update { current ->
            val left = current.picked - id
            current.copy(
                selection = current.selection - id,
                picked = left,
                selectionMode = left.isNotEmpty(),
                selectionListOpen = current.selectionListOpen && left.isNotEmpty(),
            )
        }
    }

    /**
     * Makes a collection and puts what he picked into it in one step.
     *
     * He had to cancel the selection, make a collection, and select everything again,
     * because the picker had nothing to offer when there were no collections yet.
     */
    fun createCollectionAndAdd(name: String) {
        val repository = collectionRepository ?: return
        val trimmed = name.trim()
        if (!CollectionRules.isValid(trimmed)) return
        val created = repository.create(trimmed)
        val picked = _state.value.picked.values.map { it.file }
        val single = _state.value.addToCollectionTarget
        val files = if (picked.isNotEmpty()) picked else listOfNotNull(single)
        files.forEach { file ->
            repository.addEntry(
                created.id,
                CollectionEntry(
                    providerId = file.providerId,
                    fileId = file.id,
                    name = file.name,
                    isDirectory = file.isDirectory,
                ),
            )
        }
        _state.update {
            it.copy(
                collections = repository.all(),
                addSelectionToCollection = false,
                addToCollectionTarget = null,
                selection = emptySet(),
                picked = emptyMap(),
                selectionMode = false,
                message = BrowserWords.addedToCollection(
                    added = files.size,
                    name = Message.Said(created.name),
                    skipped = 0,
                ),
            )
        }
    }

    /**
     * Hides the folder he is standing in as a secret folder.
     *
     * Its files are copied into the app's own storage and then the folder itself is deleted
     * from the device, so nothing at that path shows what was there. The passphrase is the
     * only way in, and revealing writes everything back where it came from.
     */
    fun hideCurrentFolderAsSecret(
        name: String,
        passphrase: String,
        gesture: SecretGesture,
        tapFileName: String? = null,
    ) {
        val state = _state.value
        hideFolderAsSecret(
            folderId = state.folderId ?: return,
            folderName = state.currentName,
            name = name,
            passphrase = passphrase,
            gesture = gesture,
            tapFileName = tapFileName,
        )
    }

    /**
     * Hides one folder, wherever it sits.
     *
     * The folder used to be the one on screen, because that was the only one the question
     * could name. He asked to hide a folder from inside the folder above it, so the folder is
     * a parameter now and the caller decides which one it is.
     */
    fun hideFolderAsSecret(
        folderId: String,
        folderName: String,
        name: String,
        passphrase: String,
        gesture: SecretGesture,
        tapFileName: String? = null,
    ) {
        val bridge = secretBridge ?: return
        trackedLaunch {
            runAction(R.string.op_hide_folder) {
                val files = mutableListOf<Pair<SecretFile, StorageFile>>()
                collectForSecret(folderId, "", files)
                if (files.isEmpty()) {
                    setMessage(Message.Words(R.string.msg_nothing_to_hide))
                    return@runAction
                }
                // The bytes are read before the hide, because the hide hands them to the
                // store as it goes and the reading is this side's work.
                val bytes = mutableMapOf<String, ByteArray>()
                files.forEach { (entry, file) ->
                    bytes[entry.path] = try {
                        provider.openRead(file.id).use { input -> input.readBytes() }
                    } catch (error: Exception) {
                        ByteArray(0)
                    }
                }
                val made = bridge.hide(
                    name = name.ifBlank { folderName },
                    originalPath = folderId,
                    originalName = folderName,
                    passphrase = passphrase,
                    gesture = gesture,
                    tapFileName = tapFileName,
                    files = files.map { it.first },
                    open = { wanted -> ByteArrayInputStream(bytes[wanted.path] ?: ByteArray(0)) },
                )
                if (made == null) {
                    setMessage(Message.Words(R.string.msg_hide_passphrase_short))
                    return@runAction
                }
                // The folder on the device goes once its files are safely inside the app, so
                // the path he chose shows nothing at all.
                try {
                    provider.get(folderId)?.let { folder -> engine.delete(listOf(folder)) }
                } catch (error: Exception) {
                    setMessage(
                        Message.Words(
                            R.string.msg_hidden_not_removed,
                            listOf(errorWords.forError(error)),
                        ),
                    )
                }
                refreshSecrets()
                _state.value.folderId?.let { loadNow(it) }
                setMessage(Message.Words(R.string.msg_hidden_named, listOf(made.name)))
            }
        }
    }

    /** Everything inside a folder, by its path inside it. */
    private suspend fun collectForSecret(
        folderId: String,
        prefix: String,
        into: MutableList<Pair<SecretFile, StorageFile>>,
    ) {
        val children = try {
            provider.list(folderId)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            emptyList()
        }
        children.forEach { child ->
            val path = if (prefix.isEmpty()) child.name else prefix + "/" + child.name
            if (child.isDirectory) {
                collectForSecret(child.id, path, into)
            } else {
                into += SecretFile(path = path, size = child.size ?: 0L) to child
            }
        }
    }

    /** Opens the question that hides the folder on screen. */
    /**
     * Asks the question that hides the folder on screen.
     *
     * The gesture that opens it is made in the folder this one is in, so the file a double
     * tap names is one of that folder's files, read now: the question cannot offer a file it
     * has not seen.
     */
    fun startHideSecret() {
        val state = _state.value
        val here = state.folderId ?: return
        val parentId = state.crumbs.getOrNull(state.crumbs.size - 2)?.id
        trackedLaunch {
            val folders = try {
                provider.list(here).filter { it.isDirectory }.sortedBy { it.name.lowercase() }
            } catch (error: Exception) {
                emptyList()
            }
            if (folders.isEmpty()) {
                // Nothing to choose between, so the question is about this folder, as before.
                if (parentId == null) {
                    setMessage(Message.Words(R.string.msg_hide_no_parent))
                    return@trackedLaunch
                }
                openHideQuestion(target = null)
                return@trackedLaunch
            }
            _state.update {
                it.copy(secretPick = folders, secretTarget = null, secretParentFiles = emptyList())
            }
        }
    }

    /**
     * He chose which folder to hide: one of the folders on screen, or null for this one.
     *
     * The double tap that opens a hidden folder is made in the folder above it, and that is
     * the folder on screen either way, so the files a tap can name are this folder's own.
     */
    fun pickSecretFolder(file: StorageFile?) {
        _state.update { it.copy(secretPick = null, secretTarget = file) }
        openHideQuestion(target = file)
    }

    fun cancelSecretPick() {
        _state.update { it.copy(secretPick = null, secretTarget = null) }
    }

    /** Opens the question that names the folder, with the files a double tap can land on. */
    private fun openHideQuestion(target: StorageFile?) {
        val state = _state.value
        val here = state.folderId ?: return
        _state.update {
            it.copy(secretAsk = true, secretTarget = target, secretParentFiles = emptyList())
        }
        trackedLaunch {
            // A folder hidden from here is opened by a gesture made here, so the files that
            // can be named are the ones in this folder. Hiding this folder itself is the one
            // case where the gesture belongs one level up.
            val where = if (target == null) {
                state.crumbs.getOrNull(state.crumbs.size - 2)?.id ?: here
            } else {
                here
            }
            val files = try {
                provider.list(where).filter { !it.isDirectory }.map { it.name }.sorted()
            } catch (error: Exception) {
                emptyList()
            }
            _state.update { it.copy(secretParentFiles = files) }
        }
    }

    fun cancelHideSecret() {
        _state.update {
            it.copy(secretAsk = false, secretTarget = null, secretParentFiles = emptyList())
        }
    }

    /** He answered the question: hide the folder with the phrase and gesture he chose. */
    fun confirmHideSecret(
        name: String,
        passphrase: String,
        gesture: SecretGesture,
        tapFileName: String? = null,
    ) {
        val state = _state.value
        val here = state.folderId ?: return
        val target = state.secretTarget
        // Where the gesture will be made: the folder above the one being hidden. For a folder
        // picked out of this one that is this folder; for this folder it is the one above.
        val parentId = if (target != null) {
            here
        } else {
            state.crumbs.getOrNull(state.crumbs.size - 2)?.id
        }
        _state.update {
            it.copy(secretAsk = false, secretTarget = null, secretParentFiles = emptyList())
        }
        if (parentId != null) {
            val taken = secretBridge?.atParent(parentId, gesture, tapFileName)
            if (taken != null) {
                setMessage(Message.Words(R.string.msg_hide_gesture_taken))
                return
            }
        }
        hideFolderAsSecret(
            folderId = target?.id ?: here,
            folderName = target?.name ?: state.currentName,
            name = name,
            passphrase = passphrase,
            gesture = gesture,
            tapFileName = tapFileName,
        )
    }

    /**
     * A file was double-tapped: if a hidden folder in this folder opens that way on that
     * file, ask for the passphrase instead of opening the file.
     */
    fun onFileDoubleTapped(file: StorageFile) {
        val bridge = secretBridge ?: return
        // The gesture is made in the folder the hidden one came from, which is the folder
        // on screen: the hidden folder itself is not on the device to be gestured in. The
        // file he taps is one in this folder, recorded when he hid the child.
        val hidden = bridge.atParent(
            parentPath = _state.value.folderId ?: return,
            gesture = SecretGesture.DOUBLE_TAP,
            tappedFile = file.name,
        ) ?: return
        _state.update { it.copy(secretUnlockFor = hidden.id) }
    }

    /** The list was scrolled to one end: the folder that opens there asks for its phrase. */
    fun onListReached(gesture: SecretGesture) {
        val bridge = secretBridge ?: return
        val hidden = bridge.atParent(
            parentPath = _state.value.folderId ?: return,
            gesture = gesture,
        ) ?: return
        _state.update { it.copy(secretUnlockFor = hidden.id) }
    }

    /** The sheet with every tag in it, including the ones this folder has nothing under. */
    fun openAllTags() {
        _state.update { it.copy(tagsSheetOpen = true) }
    }

    fun closeAllTags() {
        _state.update { it.copy(tagsSheetOpen = false) }
    }

    fun cancelSecretUnlock() {
        _state.update { it.copy(secretUnlockFor = null) }
    }

    /**
     * He typed the passphrase.
     *
     * A wrong one says so and leaves the question open, so he can try again rather than
     * being thrown out of the folder. The right one puts the folder back on the device and
     * opens it, which is what opening a hidden folder means here.
     */
    fun submitSecretPassphrase(text: String): Boolean {
        val bridge = secretBridge ?: return false
        val id = _state.value.secretUnlockFor ?: return false
        if (!bridge.opens(id, text)) {
            setMessage(Message.Words(R.string.msg_passphrase_wrong))
            return false
        }
        _state.update { it.copy(secretUnlockFor = null) }
        // The right phrase opens the folder where it lives. Nothing goes back on the device:
        // his files stay inside the app, and the way out is the button on that screen.
        openSecretBrowse(id)
        return true
    }

    /**
     * Opens a hidden folder where it lives, so its files are read from the app's own storage.
     *
     * This is what the passphrase leads to now: a folder he can walk through without it ever
     * returning to shared storage, where any other app could see it again.
     */
    fun openSecretBrowse(id: String) {
        val bridge = secretBridge ?: return
        val folder = bridge.folders().firstOrNull { it.id == id } ?: return
        _state.update {
            it.copy(
                secretOpen = SecretOpen(
                    id = id,
                    name = folder.name,
                    path = "",
                    entries = secretEntries(id, ""),
                ),
            )
        }
    }

    /** What the hidden folder holds at [base], as rows: folders first, then files. */
    private fun secretEntries(id: String, base: String): List<SecretEntry> {
        val bridge = secretBridge ?: return emptyList()
        val prefix = if (base.isEmpty()) "" else base.trimEnd('/') + "/"
        val rows = LinkedHashMap<String, SecretEntry>()
        bridge.contents(id)
            .filter { it.path.startsWith(prefix) }
            .forEach { file ->
                val rest = file.path.removePrefix(prefix)
                val head = rest.substringBefore('/')
                if (head.isEmpty()) return@forEach
                val path = prefix + head
                val inside = rest.contains('/')
                val seen = rows[path]
                rows[path] = if (inside) {
                    SecretEntry(path = path, name = head, isFolder = true, size = (seen?.size ?: 0L) + file.size)
                } else {
                    SecretEntry(path = path, name = head, isFolder = false, size = file.size)
                }
            }
        return rows.values.sortedWith(compareBy({ !it.isFolder }, { it.name.lowercase() }))
    }

    /** Walks into a folder of the hidden folder he has open. */
    fun secretOpenFolder(path: String) {
        val open = _state.value.secretOpen ?: return
        _state.update {
            it.copy(
                secretOpen = open.copy(
                    path = path,
                    entries = secretEntries(open.id, path),
                    lastPutBack = null,
                ),
            )
        }
    }

    /** Walks back up, and out of the top of the folder to where he was. */
    fun secretUp() {
        val open = _state.value.secretOpen ?: return
        val up = open.path.substringBeforeLast('/', "")
        _state.update {
            it.copy(
                secretOpen = open.copy(
                    path = up,
                    entries = secretEntries(open.id, up),
                    lastPutBack = null,
                ),
            )
        }
    }

    /** Leaves the hidden folder. It stays hidden, and nothing was put back. */
    fun closeSecret() {
        _state.update { it.copy(secretOpen = null) }
    }

    /**
     * Puts the files he picked back where the folder came from.
     *
     * A folder picked here means everything inside it. What he did not pick stays hidden, and
     * the screen says how many files actually went back, because a write can fail.
     */
    fun putSecretBack(paths: List<String>) {
        val bridge = secretBridge ?: return
        val open = _state.value.secretOpen ?: return
        if (paths.isEmpty()) return
        trackedLaunch {
            runAction(R.string.op_put_back) {
                val wanted = paths.map { it.trimEnd('/') }
                val files = bridge.contents(open.id)
                    .filter { file -> wanted.any { it == file.path || file.path.startsWith(it + "/") } }
                    .map { it.path }
                val back = bridge.restore(open.id, files)
                refreshSecrets()
                val still = bridge.folders().any { it.id == open.id }
                _state.update { state ->
                    state.copy(
                        secretOpen = if (still) {
                            open.copy(
                                entries = secretEntries(open.id, open.path),
                                lastPutBack = back,
                            )
                        } else {
                            null
                        },
                    )
                }
                if (!still) setMessage(Message.Words(R.string.msg_folder_restored))
            }
        }
    }

    /** Whether [passphrase] opens the hidden folder [id], and what it holds if it does. */
    fun openSecret(id: String, passphrase: String): Boolean {
        val bridge = secretBridge ?: return false
        val opens = bridge.opens(id, passphrase)
        setMessage(
            if (opens) {
                Message.Words(
                    R.string.msg_opened_named,
                    listOf(bridge.folders().firstOrNull { it.id == id }?.name.orEmpty()),
                )
            } else {
                Message.Words(R.string.msg_passphrase_wrong)
            },
        )
        return opens
    }

    /** Writes a hidden folder back to the path it came from. */
    fun revealSecret(id: String) {
        val bridge = secretBridge ?: return
        trackedLaunch {
            runAction(R.string.op_put_it_back) {
                val back = bridge.reveal(id)
                refreshSecrets()
                _state.value.folderId?.let { loadNow(it) }
                setMessage(
                    if (back == 0) {
                        Message.Words(R.string.msg_reveal_nothing)
                    } else {
                        Message.Count(R.plurals.msg_reveal_back, back)
                    },
                )
            }
        }
    }

    /** Forgets a hidden folder, and everything in it. */
    fun forgetSecret(id: String) {
        val bridge = secretBridge ?: return
        bridge.forget(id)
        refreshSecrets()
        setMessage(Message.Words(R.string.msg_hidden_folder_gone))
    }

    /** Re-reads the hidden folders, for the screen that lists them. */
    fun refreshSecrets() {
        _state.update { it.copy(secretFolders = secretBridge?.folders() ?: emptyList()) }
    }

    /** Opens the picker that puts files into a collection, starting where he is standing. */
    fun startAddFilesToCollection(collectionId: String) {
        val state = _state.value
        val folderId = state.folderId ?: state.crumbs.lastOrNull()?.id ?: return
        val name = state.crumbs.lastOrNull()?.name.orEmpty()
        _state.update {
            it.copy(
                addFilesPicker = AddFilesPicker(
                    collectionId = collectionId,
                    folderId = folderId,
                    crumbs = listOf(Crumb(folderId, name)),
                ),
                collectionsOpen = false,
            )
        }
        readPickerFolder(folderId)
    }

    private fun readPickerFolder(folderId: String) {
        trackedLaunch {
            val items = try {
                provider.list(folderId).sortedWith(
                    compareByDescending<StorageFile> { it.isDirectory }.thenBy { it.name.lowercase() },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                emptyList()
            }
            _state.update { state ->
                val picker = state.addFilesPicker ?: return@update state
                if (picker.folderId != folderId) return@update state
                state.copy(addFilesPicker = picker.copy(items = items))
            }
        }
    }

    /** Goes into a folder inside the picker, keeping what he has ticked. */
    fun pickerOpenFolder(folder: StorageFile) {
        if (!folder.isDirectory) return
        _state.update { state ->
            val picker = state.addFilesPicker ?: return@update state
            state.copy(
                addFilesPicker = picker.copy(
                    folderId = folder.id,
                    crumbs = picker.crumbs + Crumb(folder.id, folder.name),
                    items = emptyList(),
                ),
            )
        }
        readPickerFolder(folder.id)
    }

    /** Goes up one folder inside the picker. */
    fun pickerUp() {
        val picker = _state.value.addFilesPicker ?: return
        if (picker.crumbs.size <= 1) return
        val crumbs = picker.crumbs.dropLast(1)
        val target = crumbs.last()
        _state.update { state ->
            state.copy(
                addFilesPicker = picker.copy(folderId = target.id, crumbs = crumbs, items = emptyList()),
            )
        }
        readPickerFolder(target.id)
    }

    fun pickerToggle(file: StorageFile) {
        // A folder is picked like a file: a collection holds pointers to folders too, so
        // there is no reason the picker should only be able to offer files.
        _state.update { state ->
            val picker = state.addFilesPicker ?: return@update state
            val picked = if (file.id in picker.picked) picker.picked - file.id else picker.picked + file.id
            state.copy(addFilesPicker = picker.copy(picked = picked))
        }
    }

    /** Puts what he ticked into the collection and closes the picker. */
    fun pickerAdd() {
        val repository = collectionRepository ?: return
        val picker = _state.value.addFilesPicker ?: return
        val files = picker.pickedFiles
        files.forEach { file ->
            repository.addEntry(
                picker.collectionId,
                CollectionEntry(
                    providerId = file.providerId,
                    fileId = file.id,
                    name = file.name,
                    isDirectory = file.isDirectory,
                ),
            )
        }
        val name = _state.value.collections.firstOrNull { it.id == picker.collectionId }?.name.orEmpty()
        _state.update {
            it.copy(
                collections = repository.all(),
                addFilesPicker = null,
                message = BrowserWords.addedToCollection(
                    added = files.size,
                    name = Message.Said(name),
                    skipped = 0,
                ),
            )
        }
    }

    fun pickerCancel() {
        _state.update { it.copy(addFilesPicker = null) }
    }

    fun clearSelection() {
        _state.update {
            it.copy(selection = emptySet(), picked = emptyMap(), selectionMode = false, selectionListOpen = false)
        }
    }

    /** Opens the list of what is selected, with the folder each item is in. */
    fun openSelectionList() {
        _state.update { it.copy(selectionListOpen = true) }
    }

    fun closeSelectionList() {
        _state.update { it.copy(selectionListOpen = false) }
    }

    /** The folder line a picked file is filed under. */
    private fun pathOf(state: BrowserUiState): String =
        state.crumbs.joinToString(" / ") { it.name }

    /**
     * Re-reads the picked files before acting on them.
     *
     * A file can be deleted or moved by another app between picking it and pressing
     * delete, and a selection now spans folders, so the row that was picked may not be on
     * screen to be checked. Each one is asked for again: what is gone leaves the selection
     * and is counted, and what moved is acted on where it is now.
     */
    private suspend fun settlePicked(files: List<StorageFile>): SettledSelection {
        val live = mutableListOf<StorageFile>()
        val gone = mutableSetOf<String>()
        files.forEach { file ->
            val fresh = try {
                provider.get(file.id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            if (fresh == null) gone += file.id else live += fresh
        }
        if (gone.isNotEmpty()) {
            _state.update { current ->
                current.copy(
                    selection = current.selection - gone,
                    picked = current.picked - gone,
                    selectionMode = (current.picked - gone).isNotEmpty(),
                )
            }
        }
        return SettledSelection(live = live, gone = gone.size)
    }

    fun setViewMode(mode: ViewMode) {
        _state.update { it.copy(viewMode = mode) }
        viewModeRepository?.save(mode)
    }

    /** Where folders sit in the list, chosen in Settings. */
    fun setFolderOrder(order: com.engemaa.fileflow.core.model.FolderOrder) {
        updateSort(_state.value.sort.copy(folders = order))
    }

    fun setSortField(field: SortField) {
        if (field == SortField.MANUAL) {
            switchToManualOrder()
            return
        }
        val current = _state.value
        val direction = if (current.sort.field == field) {
            current.sort.direction
        } else {
            SortDirection.ASCENDING
        }
        updateSort(current.sort.copy(field = field, direction = direction))
    }

    /** Applies a sort and remembers it, so the next launch opens the same way. */
    private fun updateSort(sort: SortSpec) {
        _state.update { it.copy(sort = sort) }
        sortRepository?.save(sort)
    }

    /**
     * Turns on the manual arrangement without touching it. The saved order is
     * read back as it was left; only a folder that has never been arranged
     * starts from the current name order.
     */
    private fun switchToManualOrder() {
        val current = _state.value
        val folderId = current.folderId ?: return
        val providerId = provider.providerId
        val stored = manualOrderRepository?.order(providerId, folderId) ?: emptyList()
        val startingOrder = if (stored.isEmpty()) {
            current.visibleItems.map { it.id }
        } else {
            stored
        }
        if (stored.isEmpty() && manualOrderRepository != null) {
            manualOrderRepository.saveOrder(providerId, folderId, startingOrder)
        }
        updateSort(current.sort.copy(field = SortField.MANUAL))
        _state.update { it.copy(manualOrder = startingOrder) }
    }

    /**
     * Moves one item to another position in the manual arrangement and saves
     * it. Only meaningful while the manual order is the active one.
     */
    fun moveItem(fromIndex: Int, toIndex: Int) {
        val current = _state.value
        if (current.sort.field != SortField.MANUAL) return
        val folderId = current.folderId ?: return
        val visible = current.visibleItems
        if (fromIndex !in visible.indices || toIndex !in visible.indices) return
        val dragged = visible[fromIndex]
        // A grouped list shows folders first and files below them, so a move only means
        // something inside the dragged item's own kind, and the drop lands on the nearest
        // place in that kind. When the two are mixed - his own choice in Settings - there is
        // no such boundary, and applying it anyway pulled the row past the place he dropped
        // it: the row jumps and the arrangement feels wrong, in a list where a move inside
        // one kind worked.
        val grouped = current.sort.folders != com.engemaa.fileflow.core.model.FolderOrder.MIXED
        val group = if (grouped) {
            visible.indices.filter { visible[it].isDirectory == dragged.isDirectory }
        } else {
            visible.indices.toList()
        }
        if (group.isEmpty()) return
        val landing = toIndex.coerceIn(group.first(), group.last())
        if (landing == fromIndex) return
        val target = visible[landing]
        // The whole folder is arranged, not only the part on screen: a file hidden by a tag
        // filter or a hidden-file setting would otherwise lose its place on every drag.
        val order = current.manualOrder.withIndex().associate { (index, id) -> id to index }
        val full = current.items
            .sortedWith(compareBy({ order[it.id] ?: Int.MAX_VALUE }, { it.name.lowercase() }))
            .map { it.id }
            .toMutableList()
        full.remove(dragged.id)
        val at = full.indexOf(target.id)
        if (at < 0) return
        full.add(if (landing > fromIndex) at + 1 else at, dragged.id)
        manualOrderRepository?.saveOrder(provider.providerId, folderId, full)
        _state.update { it.copy(manualOrder = full) }
    }

    /** Shows or puts away the drag handles of the manual arrangement. */
    fun toggleManualHandles() {
        _state.update { it.copy(manualHandles = !it.manualHandles) }
    }

    fun toggleSortDirection() {
        updateSort(_state.value.sort.toggled())
    }

    /**
     * Says why nothing can be created here, without asking for a name first.
     *
     * Reported from the phone: inside a collection with no folder of its own he was asked
     * for a name and only then told it could not be made. The screen asks this before it
     * opens the name question at all.
     */
    fun refuseCreateHere() {
        setMessage(Message.Words(R.string.msg_collection_no_folder))
    }

    /** Creates an empty file in the folder being browsed, or in the collection's folder. */
    fun createFile(name: String) = createInPlace(name, folder = false)

    fun createFolder(name: String) = createInPlace(name, folder = true)

    /**
     * Creates an item where the list he is looking at can hold it.
     *
     * In a folder that is the folder itself. In a collection there is no folder of its
     * own - a collection holds pointers - so the collection's own destination folder is
     * used, and what is created there is added to the collection so it shows where it was
     * made. A collection with no folder says so instead of doing nothing: a control that
     * silently does nothing reads as a broken app, which is exactly how this was reported.
     */
    private fun createInPlace(name: String, folder: Boolean) {
        val state = _state.value
        val collection = state.collectionPlace
        val target = state.folderId ?: collection?.destinationFolderId
        if (target == null) {
            refuseCreateHere()
            return
        }
        trackedLaunch {
            runAction(if (folder) R.string.op_create_folder else R.string.op_create_file) {
                val created = if (folder) {
                    engine.createFolder(target, name)
                } else {
                    engine.createFile(target, name)
                }
                record(
                    kind = LoggedOperationKind.CREATE,
                    entries = listOf(LoggedEntry(fileId = created.id, name = created.name)),
                    madeFolder = folder,
                    toFolderPath = _state.value.crumbs.joinToString("/") { it.name },
                )
                if (collection != null) {
                    collectionRepository?.addEntry(
                        collection.id,
                        CollectionEntry(
                            providerId = provider.providerId,
                            fileId = created.id,
                            name = created.name,
                            isDirectory = created.isDirectory,
                        ),
                    )
                    val refreshed = collectionRepository
                        ?.all()
                        ?.firstOrNull { it.id == collection.id }
                        ?: collection
                    _state.update { it.copy(collections = collectionRepository?.all() ?: it.collections) }
                    loadCollectionPlace(refreshed)
                } else {
                    loadNow(target)
                }
                setMessage(
                    if (folder) {
                        Message.Words(R.string.msg_folder_created)
                    } else {
                        Message.Words(R.string.msg_created_named, listOf(created.name))
                    },
                )
            }
        }
    }

    fun rename(file: StorageFile, newName: String) {
        val folderId = _state.value.folderId ?: return
        trackedLaunch {
            runAction(R.string.op_rename) {
                val renamed = engine.rename(file, newName)
                // The pointer follows the file under its new name: a collection
                // that called it "report.pdf" now calls it whatever it is called.
                collectionRepository?.followFile(
                    providerId = file.providerId,
                    fileId = file.id,
                    newFileId = renamed.id,
                    newName = renamed.name,
                )
                _state.update {
                    it.copy(collections = collectionRepository?.all() ?: it.collections)
                }
                record(
                    LoggedOperationKind.RENAME,
                    listOf(
                        LoggedEntry(
                            fileId = renamed.id,
                            name = renamed.name,
                            originalParentId = file.parentId,
                            originalName = file.name,
                        ),
                    ),
                    fromFolderPath = _state.value.crumbs.joinToString("/") { it.name },
                    toFolderPath = _state.value.crumbs.joinToString("/") { it.name },
                )
                loadNow(folderId)
                // A rename leaves the file on the device under a new name, so the
                // bin keeps a note rather than a copy: the old name is what a
                // restore puts back.
                if (binBridge?.keeps(BinTrigger.EDIT) == true) {
                    val here = _state.value.crumbs.joinToString("/") { it.name }
                    binBridge?.note(
                        file = renamed,
                        folderId = folderId,
                        pathBefore = here + "/" + file.name,
                        pathNow = here + "/" + renamed.name,
                        trigger = BinTrigger.EDIT,
                    )
                }
                setMessage(Message.Words(R.string.msg_renamed_to, listOf(FileNames.normalize(newName))))
            }
        }
    }

    /**
     * Deletes what was selected, through the bin when the user has it on.
     *
     * Every item is offered to the bin first, and only what the bin is holding is
     * removed: an item that cannot be held is left where it is, and the message
     * says so. A folder is held as one archive of its contents.
     */
    fun delete(files: List<StorageFile>) {
        if (files.isEmpty()) return
        val collectionId = _state.value.collectionPlaceId?.takeIf { _state.value.atCollectionRoot }
        if (collectionId != null) {
            removePointers(collectionId, files)
            return
        }
        val folderId = _state.value.folderId ?: return
        trackedLaunch {
            runAction(R.string.op_delete) {
                val path = _state.value.crumbs.joinToString("/") { it.name }
                val settled = settlePicked(files)
                val outcomes = mutableMapOf<String, BinKeep>()
                if (binBridge?.keeps(BinTrigger.DELETE) == true) {
                    settled.live.forEach { file ->
                        // Where it came from, not where he is standing: a file picked off a
                        // full scan sits further down, and the bin has to put it back there.
                        val from = file.parentId ?: folderId
                        outcomes[file.id] = binBridge.keep(file, from, path + "/" + file.name, BinTrigger.DELETE)
                    }
                }
                // With the bin off, a copy is kept for five minutes before the file goes:
                // the delete is the same delete, and the way back is the history's.
                val held = mutableMapOf<String, String>()
                if (binBridge?.keeps(BinTrigger.DELETE) != true) {
                    recentDeletes?.let { keeper ->
                        settled.live.forEach { file ->
                            _state.update {
                                it.copy(
                                    message = Message.Words(
                                        R.string.msg_keeping_copy,
                                        listOf(file.name),
                                    ),
                                )
                            }
                            keeper.hold(file, file.parentId ?: folderId, path).let { holdId ->
                                if (holdId != null) held[file.id] = holdId
                            }
                        }
                    }
                }
                val plan = planDelete(settled.live, outcomes)
                val toDelete = plan.toDelete
                val report = if (toDelete.isEmpty()) {
                    null
                } else {
                    journaledReport(
                        operation = "Delete",
                        source = toDelete.joinToString(", ") { it.name },
                        destination = null,
                        total = toDelete.size,
                    ) { checkpoint ->
                        engine.delete(toDelete) { progress ->
                            _state.update { it.copy(progress = progress) }
                            checkpoint(progress.itemIndex - 1, 0)
                        }
                    }
                }
                if (toDelete.isNotEmpty()) {
                    // What is left of the held copies goes, so a file that was not deleted
                    // after all does not sit in the app taking room.
                    held.filterKeys { id -> toDelete.none { it.id == id } }
                        .values.forEach { recentDeletes?.drop(it) }
                    record(
                        kind = LoggedOperationKind.DELETE,
                        entries = toDelete.map {
                            LoggedEntry(fileId = held[it.id] ?: it.id, name = it.name)
                        },
                        fromFolderPath = _state.value.crumbs.joinToString("/") { it.name },
                        heldUntil = if (toDelete.any { held.containsKey(it.id) }) {
                            System.currentTimeMillis() + FIVE_MINUTES
                        } else {
                            null
                        },
                    )
                }
                loadNow(folderId)
                _state.update { it.copy(selection = emptySet(), picked = emptyMap(), selectionMode = false) }
                setMessage(
                    BrowserWords.deleteSummary(
                        plan = plan,
                        removed = report?.let { BrowserWords.reportSummary(it) },
                        goneAlready = settled.gone,
                    ),
                )
            }
        }
    }

    /**
     * Takes items out of a collection, and leaves the files where they are.
     *
     * A collection holds pointers, so removing one is not a delete: the file stays
     * on the device and only the reference goes. Anything else would make a
     * collection a place where files disappear, which is the opposite of what it
     * is for.
     */
    private fun removePointers(collectionId: String, files: List<StorageFile>) {
        val repository = collectionRepository ?: return
        files.forEach { file -> repository.removeEntry(collectionId, file.providerId, file.id) }
        val collection = repository.all().firstOrNull { it.id == collectionId }
        _state.update {
            it.copy(
                collections = repository.all(),
                selection = emptySet(), picked = emptyMap(),
                selectionMode = false,
            )
        }
        if (collection == null) {
            leaveCollectionPlace()
        } else {
            trackedLaunch { loadCollectionPlace(collection) }
        }
        setMessage(
            if (files.size == 1) {
                "Removed from the collection. The file is still where it was."
            } else {
                files.size.toString() + " removed from the collection. The files are still where they were."
            },
        )
    }

    /** Opens the bin: a place of its own, so the list behind it does not move. */
    fun openBin() {
        refreshBin()
        _state.update { it.copy(binOpen = true) }
    }

    fun closeBin() {
        _state.update { it.copy(binOpen = false) }
    }

    private fun refreshBin() {
        val bridge = binBridge ?: return
        val items = bridge.items()
        _state.update { it.copy(binItems = items, binSummary = bridge.facts()) }
        // A note is only as good as the file it points at, so each one is checked
        // against the device before the row is drawn.
        trackedLaunch {
            val gone = items
                .filter { it.isReference }
                .filterNot { bridge.stillThere(it) }
                .map { it.id }
                .toSet()
            _state.update { it.copy(binGone = gone) }
        }
    }

    /** Puts one item back into the folder being browsed. */
    fun restoreFromBin(item: BinItem) {
        val bridge = binBridge ?: return
        val folderId = _state.value.folderId ?: return
        trackedLaunch {
            runAction(R.string.op_restore) {
                val done = bridge.restore(item.id, folderId)
                refreshBin()
                if (done) loadNow(folderId)
                setMessage(
                    if (done) {
                        Message.Words(R.string.msg_restored_named, listOf(item.name))
                    } else {
                        Message.Words(R.string.msg_restore_failed_named, listOf(item.name))
                    },
                )
            }
        }
    }

    /** Forgets one item for good. */
    fun dropFromBin(item: BinItem) {
        val bridge = binBridge ?: return
        bridge.drop(item.id)
        refreshBin()
        setMessage(Message.Words(R.string.msg_removed_from_bin, listOf(item.name)))
    }

    fun emptyBin() {
        val bridge = binBridge ?: return
        val gone = bridge.empty()
        refreshBin()
        setMessage(Message.Count(R.plurals.msg_bin_emptied, gone))
    }

    /**
     * Carries files between this place and another provider: the phone and a
     * server, in either direction.
     *
     * It streams each file, settles clashes the way a copy next to it would,
     * and ends with the same per-item report and history line, so a file
     * carried across is described no differently from one copied in place.
     */
    fun carryAcross(
        files: List<StorageFile>,
        other: StorageProvider,
        intoFolderId: String,
        label: String,
        where: String,
        fromThisPlace: Boolean,
    ) {
        if (files.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_picked))
            return
        }
        trackedLaunch {
            runAction(R.string.op_carry, label) {
                val report = journaledReport(
                    operation = label,
                    source = files.joinToString(", ") { it.name },
                    destination = where,
                    total = files.size,
                ) { checkpoint ->
                    val outcomes = files.mapIndexed { index, file ->
                        val report: (Long, Long?) -> Unit = { copied, total ->
                            _state.update {
                                it.copy(
                                    progress = TransferProgress(
                                        itemName = file.name,
                                        itemIndex = index,
                                        itemCount = files.size,
                                        bytesCopied = copied,
                                        totalBytes = total,
                                    ),
                                )
                            }
                        }
                        val outcome = if (fromThisPlace) {
                            CrossTransfer.carry(file, provider, other, intoFolderId, onProgress = report)
                        } else {
                            CrossTransfer.carry(file, other, provider, intoFolderId, onProgress = report)
                        }
                        checkpoint(index + 1, if (outcome.copied) 0 else 1)
                        outcome
                    }
                    transferReport(com.engemaa.fileflow.core.model.OperationKind.COPY, outcomes)
                }
                record(
                    kind = LoggedOperationKind.COPY,
                    destinationName = where,
                    toFolderPath = _state.value.crumbs.joinToString("/") { it.name },
                    entries = report.items
                        .filter { it.destinationName != null }
                        .map { item ->
                            LoggedEntry(
                                name = item.destinationName ?: item.name,
                                originalName = item.name,
                            )
                        },
                )
                // Whatever went wrong, what is on screen is now a claim about a
                // moment that has passed: a file that was there when the listing
                // was read may be gone, and a row for it would sit there as if it
                // were still real. Reloading is what makes the list true again.
                val folderId = _state.value.folderId
                if (fromThisPlace || report.failed > 0 || report.skipped > 0) {
                    if (folderId != null) loadNow(folderId)
                }
                val failure = report.firstFailure?.let { BrowserWords.itemProblem(it) }
                setMessage(
                    if (report.failed > 0 && failure != null) {
                        Message.Run(
                            listOf(BrowserWords.reportSummary(report), failure),
                            separator = " ",
                        )
                    } else {
                        BrowserWords.reportSummary(report)
                    },
                )
            }
        }
    }

    /** He said no, or closed it: nothing happens. */
    fun dismissPaste() {
        _state.update { it.copy(pasteConfirm = null, clash = null) }
    }

    /**
     * Works out whether the file coming in is the same file as the one already here.
     *
     * The size is read for both, and so is the SHA-256: a name clash is a question about
     * contents, and a fingerprint is the only answer that settles it. It is a long read on a
     * big file, which is why it runs as an operation with a line of its own rather than as
     * something that happens while he watches the dialog.
     */
    fun compareClash(file: StorageFile) {
        val existing = _state.value.items.firstOrNull { it.name == file.name && it.id != file.id }
        if (existing == null) {
            setMessage(Message.Words(R.string.msg_nothing_to_compare))
            return
        }
        trackedLaunch {
            runAction(R.string.op_compare) {
                val incomingHash = if (file.isDirectory) null else runCatching {
                    fileTools.sha256(file.id)
                }.getOrNull()
                val existingHash = if (existing.isDirectory) null else runCatching {
                    fileTools.sha256(existing.id)
                }.getOrNull()
                val comparison = ConflictRules.compare(
                    incoming = ClashSide(
                        name = file.name,
                        size = file.size,
                        modifiedAt = file.modifiedAt,
                        sha256 = incomingHash,
                    ),
                    existing = ClashSide(
                        name = existing.name,
                        size = existing.size,
                        modifiedAt = existing.modifiedAt,
                        sha256 = existingHash,
                    ),
                )
                _state.update { it.copy(clash = comparison) }
            }
        }
    }

    /** Leaves the copy out, because the file already there is the same file. */
    fun skipClash() {
        val clash = _state.value.clash ?: return
        _state.update { state ->
            val request = state.pasteConfirm ?: return@update state.copy(clash = null)
            state.copy(
                clash = null,
                pasteConfirm = request.copy(skipped = request.skipped + clash.incoming.name),
            )
        }
    }

    /** Deletes the file already there, so the copy takes its name. */
    fun replaceClash() {
        val clash = _state.value.clash ?: return
        _state.update { state ->
            val request = state.pasteConfirm ?: return@update state.copy(clash = null)
            state.copy(
                clash = null,
                pasteConfirm = request.copy(
                    replacements = request.replacements + clash.incoming.name,
                    skipped = request.skipped - clash.incoming.name,
                ),
            )
        }
    }

    /** Keeps both: the copy is given a number instead, which is what the plan said. */
    fun keepBoth() {
        _state.update { it.copy(clash = null) }
    }

    // A selection can span folders, so both of these settle it first: a file another app
    // removed while it sat in the selection is left out and counted rather than copied from
    // nowhere, and one that moved is carried from where it is now.
    fun copyFiles(files: List<StorageFile>) {
        trackedLaunch {
            val settled = settlePicked(files)
            sayWhatWasGone(settled)
            setClipboard(settled.live, ClipboardMode.COPY)
        }
    }

    fun cutFiles(files: List<StorageFile>) {
        trackedLaunch {
            val settled = settlePicked(files)
            sayWhatWasGone(settled)
            setClipboard(settled.live, ClipboardMode.MOVE)
        }
    }

    /** For a copy or a cut, which have no summary of their own to carry this. */
    private fun sayWhatWasGone(settled: SettledSelection) {
        if (settled.gone == 0) return
        setMessage(Message.Count(R.plurals.msg_gone_left_out, settled.gone))
    }

    fun paste() {
        val clipboard = _state.value.clipboard ?: return
        val collectionId = _state.value.collectionPlaceId?.takeIf { _state.value.atCollectionRoot }
        if (collectionId != null) {
            pasteIntoCollection(collectionId, clipboard)
            return
        }
        // Asked before anything is touched, and asked file by file: a number tells him
        // nothing about which file is about to change its name.
        val moving = clipboard.mode == ClipboardMode.MOVE
        _state.update {
            it.copy(
                pasteConfirm = PasteConfirm(
                    files = clipboard.files,
                    moving = moving,
                    steps = OperationPlan.paste(
                        files = clipboard.files,
                        taken = it.items.map { item -> item.name }.toSet(),
                        moving = moving,
                    ),
                ),
            )
        }
    }

    /** He said yes to the paste he was shown. */
    fun confirmPaste() {
        val request = _state.value.pasteConfirm
        _state.update { it.copy(pasteConfirm = null, clash = null) }
        val clipboard = _state.value.clipboard ?: return
        val folderId = _state.value.folderId ?: return
        // What he decided about the names that were taken: a file he asked to leave out is
        // not carried, and a file he asked to replace has the one already here deleted first
        // so the copy takes the name rather than a number.
        val skipped = request?.skipped ?: emptySet()
        val replacements = request?.replacements ?: emptySet()
        val carrying = clipboard.files.filterNot { it.name in skipped }
        if (carrying.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_carried_same))
            return
        }
        val here = _state.value.items
        trackedLaunch {
            runAction(R.string.op_paste) {
                if (replacements.isNotEmpty()) {
                    val out = here.filter { it.name in replacements }
                    if (out.isNotEmpty()) {
                        // The copy takes the name only when the file holding it goes, and a
                        // file the bin keeps is put aside where he can still reach it and then
                        // removed from the folder. A file the bin could not copy stays, and the
                        // copy takes a number instead of its name.
                        val path = _state.value.crumbs.joinToString("/") { it.name }
                        val outcomes = mutableMapOf<String, BinKeep>()
                        if (binBridge?.keeps(BinTrigger.DELETE) == true) {
                            out.forEach { file ->
                                outcomes[file.id] = binBridge.keep(
                                    file = file,
                                    folderId = folderId,
                                    path = path + "/" + file.name,
                                    trigger = BinTrigger.DELETE,
                                )
                            }
                        }
                        val toDelete = planDelete(out, outcomes).toDelete
                        if (toDelete.isNotEmpty()) engine.delete(toDelete) { }
                    }
                }
                val conflict = ConflictPolicy.RENAME
                val report = journaledReport(
                    operation = if (clipboard.mode == ClipboardMode.COPY) "Copy" else "Move",
                    source = clipboard.files.joinToString(", ") { it.name },
                    destination = _state.value.currentName,
                    total = clipboard.files.size,
                    repeat = RepeatRequest(
                        kind = if (clipboard.mode == ClipboardMode.COPY) {
                            RepeatKind.COPY
                        } else {
                            RepeatKind.MOVE
                        },
                        destinationFolderId = folderId,
                        destinationName = _state.value.currentName,
                        files = clipboard.files,
                    ),
                ) { checkpoint ->
                    when (clipboard.mode) {
                        ClipboardMode.COPY -> engine.copy(carrying, folderId, conflict) { progress ->
                            _state.update { it.copy(progress = progress) }
                            checkpoint(progress.itemIndex - 1, 0)
                        }
                        ClipboardMode.MOVE -> engine.move(carrying, folderId, conflict) { progress ->
                            _state.update { it.copy(progress = progress) }
                            checkpoint(progress.itemIndex - 1, 0)
                        }
                    }
                }
                if (clipboard.mode == ClipboardMode.MOVE && report.failed == 0) {
                    _state.update { it.copy(clipboard = null) }
                }
                record(
                    kind = if (clipboard.mode == ClipboardMode.COPY) {
                        LoggedOperationKind.COPY
                    } else {
                        LoggedOperationKind.MOVE
                    },
                    destinationName = _state.value.currentName,
                    entries = report.items
                        .filter { it.destinationName != null }
                        .map { item ->
                            LoggedEntry(
                                name = item.destinationName ?: item.name,
                                originalParentId = clipboard.files
                                    .firstOrNull { it.name == item.name }?.parentId,
                                originalName = item.name,
                            )
                        },
                    destinationParentId = folderId,
                    toFolderPath = _state.value.crumbs.joinToString("/") { it.name },
                )
                if (clipboard.mode == ClipboardMode.MOVE) {
                    // A pointer is a claim about where a file is: when the file
                    // moves, every collection holding it follows it there instead
                    // of calling it gone.
                    val landedNow = provider.list(folderId).associateBy { it.name }
                    report.items.forEach { moved ->
                        val newName = moved.destinationName ?: return@forEach
                        val now = landedNow[newName] ?: return@forEach
                        val before = clipboard.files.firstOrNull { it.name == moved.name }
                            ?: return@forEach
                        collectionRepository?.followFile(
                            providerId = before.providerId,
                            fileId = before.id,
                            newFileId = now.id,
                            newName = now.name,
                        )
                    }
                    _state.update {
                        it.copy(collections = collectionRepository?.all() ?: it.collections)
                    }
                }
                loadNow(folderId)
                if (clipboard.mode == ClipboardMode.MOVE && binBridge?.keeps(BinTrigger.CUT) == true) {
                    // The moved files are found again in the folder they landed in:
                    // a note has to point at the file where it is now, and the
                    // engine reports names rather than the new ids. The note keeps
                    // the folder the file came from, so a restore puts it back
                    // there and not in the folder it was moved into.
                    val destination = _state.value.currentName
                    val landed = _state.value.items.associateBy { it.name }
                    report.items.forEach { moved ->
                        val newName = moved.destinationName ?: return@forEach
                        val now = landed[newName] ?: return@forEach
                        val from = clipboard.files.firstOrNull { it.name == moved.name }
                        binBridge?.note(
                            file = now,
                            folderId = from?.parentId ?: folderId,
                            pathBefore = moved.name,
                            pathNow = destination + "/" + newName,
                            trigger = BinTrigger.CUT,
                        )
                    }
                }
                setMessage(BrowserWords.reportSummary(report))
            }
        }
    }

    fun share(files: List<StorageFile>) {
        val source = shareUriSource
        if (source == null) {
            setMessage(Message.Words(R.string.msg_cannot_share_location))
            return
        }
        val uris = files.mapNotNull { source.shareUriFor(it.id) }
        if (uris.isEmpty()) {
            setMessage(Message.Words(R.string.msg_cannot_share_files))
            return
        }
        _events.tryEmit(BrowserEvent.ShareFiles(uris))
    }

    /**
     * Packs the current selection with the answers the creation screen carries.
     *
     * The screen opens with the archive settings and lets him change any of them for this one
     * archive, so what it returns is what is used: the format, the name, the level, the folder,
     * the exceptions and whether pictures and video are left alone.
     */
    fun createArchive(
        settings: ArchiveDefaults,
        password: String? = null,
        /** The switch he set on the creation screen: the files go once the archive checks out. */
        deleteOriginals: Boolean = false,
    ) {
        createArchive(
            type = settings.type,
            archiveName = settings.name,
            password = password,
            wrap = settings.wrapInFolder,
            level = settings.level,
            exceptions = settings.exceptions,
            storeAlreadyCompressed = settings.storeAlreadyCompressed,
            splitBytes = settings.splitBytes,
            deleteOriginals = deleteOriginals,
        )
    }

    /** Packs the current selection into the folder being browsed, in the type asked for. */
    fun createArchive(
        type: ArchiveType,
        archiveName: String? = null,
        /** The password the archive is written with, or null for a plain one. */
        password: String? = null,
        /**
         * Whether what goes in is wrapped in a folder, or null to use the setting.
         *
         * The creation screen shows the setting and lets him change it for this archive, so
         * the answer it carries wins; a caller that has no screen passes nothing and the
         * setting stands, which is what every older path does.
         */
        wrap: Boolean? = null,
        /** How hard it is packed, or null to use the archive settings. */
        level: CompressionLevel? = null,
        /** Names that never go in, or null to use the archive settings. */
        exceptions: List<String>? = null,
        /** Leave pictures and video as they are, or null to use the archive settings. */
        storeAlreadyCompressed: Boolean? = null,
        /** The size of each part when the archive is split, or null for one file. */
        splitBytes: Long? = null,
        /**
         * Whether the files that went in are deleted once the archive is proved to hold them.
         *
         * The switch on the creation screen sets it before the work; nothing is deleted on the
         * strength of the write alone.
         */
        deleteOriginals: Boolean = false,
    ) {
        val selected = _state.value.selectedFiles
        val folderId = _state.value.folderId ?: return
        if (selected.isEmpty()) return
        val label = "Create " + type.label
        trackedLaunch {
            runAction(R.string.op_create_archive, type.label) {
                val stored = options().defaults
                val packedLevel = level ?: stored.level
                val leftOut = exceptions ?: stored.exceptions
                val keepPacked = storeAlreadyCompressed ?: stored.storeAlreadyCompressed
                // What the screen chose for this archive, or the setting when it said nothing.
                val partSize = splitBytes
                val sources = archiveBridge.sources(selected)
                    // What he does not want in never gets in, and it is dropped here so the
                    // rest of the work never sees it.
                    .filterNot { source -> ArchiveRules.isExcluded(leftOut, source.path) }
                // His exceptions can leave nothing at all. Writing an empty archive would look
                // like it worked, so it stops here and says why.
                if (sources.isEmpty()) {
                    setMessage(Message.Words(R.string.msg_nothing_left_to_pack))
                    return@runAction
                }
                val baseName = archiveName?.takeIf { it.isNotBlank() }
                    ?: if (selected.size == 1) selected.first().name else "archive"
                val taken = provider.namesIn(folderId)
                val targetName = FileNames.uniqueName(type.fileNameFor(baseName), taken)
                // Wrapping is what makes an archive open as one folder rather than
                // as a scatter of files; the setting decides, and the folder is
                // named after the archive itself.
                val wrapName = if (wrap ?: options().wrapOnCreate) {
                    FileNames.baseName(targetName).ifBlank { "archive" }
                } else {
                    null
                }
                val packed = if (wrapName == null) {
                    sources
                } else {
                    sources.map { source -> WrappedZipSource(source, wrapName) }
                }
                // Two files with one name inside the archive is a question for him,
                // asked now, while he can still answer it.
                var duplicates = ArchiveConflictRules.duplicates(packed.map { it.path })
                var settledSources = packed
                // A default he chose answers for him; "ask me" and renaming keep the
                // question, because renaming needs a name only he can give.
                val automatic = options().conflictDefault.automatic
                if (duplicates.isNotEmpty() && automatic != null) {
                    while (duplicates.isNotEmpty()) {
                        val plan = ArchiveConflictRules.plan(
                            settledSources.map { it.path },
                            duplicates.first(),
                            automatic,
                        )
                        settledSources = settledSources.mapIndexedNotNull { index, source ->
                            when {
                                index in plan.dropped -> null
                                plan.renames[index] != null ->
                                    RenamedZipSource(source, plan.renames.getValue(index))

                                else -> source
                            }
                        }
                        duplicates = ArchiveConflictRules.duplicates(settledSources.map { it.path })
                    }
                    writeArchive(
                        type = type,
                        folderId = folderId,
                        targetName = targetName,
                        sources = settledSources,
                        password = password,
                        level = packedLevel,
                        storeAlreadyCompressed = keepPacked,
                        splitBytes = partSize ?: stored.splitBytes,
                        originals = selected,
                        deleteOriginals = deleteOriginals,
                    )
                    return@runAction
                }
                if (duplicates.isNotEmpty()) {
                    pendingArchive = PendingArchive(
                        type = type,
                        folderId = folderId,
                        targetName = targetName,
                        sources = packed,
                        duplicate = duplicates.first(),
                        remaining = duplicates.drop(1),
                        password = password,
                        level = packedLevel,
                        storeAlreadyCompressed = keepPacked,
                    )
                    _state.update {
                        it.copy(
                            archiveConflict = ArchiveConflictRequest(
                                type = type,
                                sources = packed,
                                duplicate = duplicates.first(),
                                remaining = duplicates.drop(1),
                            ),
                        )
                    }
                    return@runAction
                }
                writeArchive(
                    type = type,
                    folderId = folderId,
                    targetName = targetName,
                    sources = packed,
                    password = password,
                    level = packedLevel,
                    storeAlreadyCompressed = keepPacked,
                    splitBytes = partSize ?: stored.splitBytes,
                    originals = selected,
                    deleteOriginals = deleteOriginals,
                )
            }
        }
    }

    /**
     * Writes the archive, once every name inside it is settled.
     *
     * One place, so the ordinary path and the path that had to ask a question end
     * with the same work: the same journal entry, the same record, the same line.
     */
    private suspend fun writeArchive(
        type: ArchiveType,
        folderId: String,
        targetName: String,
        sources: List<ZipSource>,
        password: String? = null,
        level: CompressionLevel = CompressionLevel.NORMAL,
        storeAlreadyCompressed: Boolean = false,
        splitBytes: Long? = null,
        /** The files that went in, so they can go once the archive is checked. */
        originals: List<StorageFile> = emptyList(),
        /** Whether they go once it is checked: the switch he set before the work. */
        deleteOriginals: Boolean = false,
    ) {
        // tar has no password of its own. Saying so beats making a plain archive that looks
        // protected, which is the one thing this screen must never do.
        if (type == ArchiveType.TAR && !password.isNullOrEmpty()) {
            setMessage(Message.Words(R.string.msg_tar_takes_no_password))
            return
        }
        if (splitBytes != null && splitBytes > 0) {
            writeSplitArchive(
                type = type,
                folderId = folderId,
                targetName = targetName,
                sources = sources,
                password = password,
                level = level,
                storeAlreadyCompressed = storeAlreadyCompressed,
                partBytes = splitBytes,
                originals = originals,
                deleteOriginals = deleteOriginals,
            )
            return
        }
        val label = "Create " + type.label
        journaledWork(
            operation = label,
            source = targetName,
            destination = _state.value.currentName,
            total = 1,
        ) {
            // Packing is blocking work on a stream: it goes where the file work
            // goes, not on the thread drawing the screen.
            withContext(Dispatchers.IO) {
                provider.openWrite(folderId, targetName, type.mimeType).use { output ->
                    when (type) {
                        ArchiveType.ZIP -> zipCreator.create(
                            output = output,
                            sources = sources,
                            password = password,
                            level = level,
                            storeAlreadyCompressed = storeAlreadyCompressed,
                        )
                        ArchiveType.SEVEN_Z -> sevenZCreator.create(
                            output = output,
                            sources = sources,
                            password = password,
                            level = level,
                            storeAlreadyCompressed = storeAlreadyCompressed,
                        )
                        ArchiveType.TAR -> tarCreator.create(
                            output = output,
                            sources = sources,
                        )
                    }
                }
            }
        }
        record(
            LoggedOperationKind.ZIP,
            provider.list(folderId)
                .filter { it.name == targetName }
                .map { LoggedEntry(fileId = it.id, name = it.name) },
            toFolderPath = _state.value.crumbs.joinToString("/") { it.name },
            destinationName = targetName,
        )
        loadNow(folderId)
        _state.update { it.copy(selection = emptySet(), picked = emptyMap()) }
        setMessage(Message.Words(R.string.msg_created_named, listOf(targetName)))
        deleteOriginalsIfChecked(folderId, targetName, type, sources, originals, deleteOriginals)
    }

    /**
     * Reads the new archive back and deletes the originals, if he asked for that and it holds
     * what went in.
     *
     * This is his rule, not a nicety: the originals may go only when the copy has been proved.
     * A check that failed deletes nothing, and a check that could not run deletes nothing
     * either - knowing nothing is never the same as passing. Both say why, because a switch
     * that quietly does nothing is worse than no switch.
     */
    private suspend fun deleteOriginalsIfChecked(
        folderId: String,
        archiveName: String,
        type: ArchiveType,
        sources: List<ZipSource>,
        originals: List<StorageFile>,
        delete: Boolean,
    ) {
        if (!delete || originals.isEmpty()) return
        val made = try {
            provider.list(folderId).firstOrNull { it.name == archiveName }
        } catch (error: Exception) {
            null
        } ?: run {
            setMessage(Message.Words(R.string.msg_originals_kept, listOf(archiveName)))
            return
        }
        val expected = sources.mapNotNull { source ->
            ArchivePaths.sanitizeOrNull(source.path)?.let { path ->
                ZipEntryInfo(path = path, isDirectory = false, size = 0L, compressedSize = 0L, lastModified = 0L)
            }
        }
        val result = try {
            val found = provider.openRead(made.id).use { input ->
                when (type) {
                    ArchiveType.ZIP -> zipReader.list(input, zipCharset())
                    ArchiveType.SEVEN_Z -> SevenZArchiveReader(limits = ArchiveLimits()).list(input)
                    ArchiveType.TAR -> TarArchiveReader(limits = ArchiveLimits()).list(input)
                }
            }
            ArchiveCheck.compare(expected, found)
        } catch (error: Exception) {
            ArchiveCheck.fromError(error)
        }
        when (result) {
            // Every entry is in the archive, so the files that went in may go where every
            // other delete goes: the bin, not straight out of reach.
            is ArchiveCheckResult.Passed -> delete(originals)
            is ArchiveCheckResult.Failed -> setMessage(
                Message.Run(
                    listOf(
                        Message.Archive(result.problem),
                        Message.Words(R.string.msg_originals_kept, listOf(archiveName)),
                    ),
                ),
            )
            is ArchiveCheckResult.CouldNotCheck -> setMessage(
                Message.Run(
                    listOf(
                        Message.Words(R.string.msg_check_could_not_run, listOf(archiveName)),
                        Message.Words(R.string.msg_originals_kept, listOf(archiveName)),
                    ),
                ),
            )
        }
    }

    /**
     * Writes a split archive: the archive is made once, in a folder of its own, and then
     * handed over part by part under the names its format wants.
     *
     * The parts are made where there is room for them rather than in the folder he is
     * standing in, so a failure halfway leaves nothing behind: what was written is thrown
     * away with the folder. A ZIP ends its parts between entries, because an entry cut in
     * two is unreadable on the other side; a 7z and a tar are cut as plain byte ranges,
     * which is the shape 7-Zip itself writes for them.
     */
    private suspend fun writeSplitArchive(
        type: ArchiveType,
        folderId: String,
        targetName: String,
        sources: List<ZipSource>,
        password: String?,
        level: CompressionLevel,
        storeAlreadyCompressed: Boolean,
        partBytes: Long,
        /** The files that went in, and whether they go once the parts are read back. */
        originals: List<StorageFile> = emptyList(),
        deleteOriginals: Boolean = false,
    ) {
        val label = "Create " + type.label
        val baseName = FileNames.baseName(targetName).ifBlank { "archive" }
        val scratch = try {
            File.createTempFile("catfe-split-", "").let { file ->
                file.delete()
                file.mkdirs()
                file
            }
        } catch (error: Exception) {
            throw ArchiveException(ArchiveProblem.NO_ROOM_TO_BUILD, cause = error)
        }
        val parts = try {
            journaledWork(
                operation = label,
                source = targetName,
                destination = _state.value.currentName,
                total = sources.size,
            ) {
                withContext(Dispatchers.IO) {
                    val pieces = when (type) {
                        ArchiveType.ZIP -> zipCreator.createSplit(
                            directory = scratch,
                            baseName = baseName,
                            sources = sources,
                            partBytes = partBytes,
                            password = password,
                            level = level,
                            storeAlreadyCompressed = storeAlreadyCompressed,
                        )
                        else -> {
                            val whole = File(scratch, baseName + ".whole")
                            whole.outputStream().use { output ->
                                if (type == ArchiveType.TAR) {
                                    tarCreator.create(output, sources)
                                } else {
                                    sevenZCreator.create(
                                        output = output,
                                        sources = sources,
                                        password = password,
                                        level = level,
                                        storeAlreadyCompressed = storeAlreadyCompressed,
                                    )
                                }
                            }
                            VolumeCutter.cut(whole, scratch, baseName, partBytes)
                        }
                    }
                    // Out of the scratch folder and into the place he is standing in, under
                    // the names the format wants for its parts.
                    val taken = provider.namesIn(folderId).toMutableSet()
                    pieces.mapIndexed { index, piece ->
                        val wanted = SplitVolumes.nameFor(baseName, type, index, pieces.size)
                        val name = FileNames.uniqueName(wanted, taken)
                        taken += name
                        provider.openWrite(folderId, name, type.mimeType).use { output ->
                            piece.inputStream().use { input -> input.copyTo(output) }
                        }
                        name
                    }
                }
            }
        } finally {
            scratch.deleteRecursively()
        }
        record(
            LoggedOperationKind.ZIP,
            provider.list(folderId)
                .filter { it.name in parts }
                .map { LoggedEntry(fileId = it.id, name = it.name) },
            toFolderPath = _state.value.crumbs.joinToString("/") { it.name },
            destinationName = targetName,
        )
        loadNow(folderId)
        _state.update { it.copy(selection = emptySet(), picked = emptyMap()) }
        setMessage(Message.Words(R.string.msg_created_parts, listOf(parts.size.toString(), baseName)))
        // A split archive is several files, so the check that guards the originals reads the
        // parts as one archive: the set is what has to hold what went in.
        deleteOriginalsIfChecked(folderId, parts.firstOrNull() ?: targetName, type, sources, originals, deleteOriginals)
    }

    /**
     * Pasting into a collection records a pointer for each item.
     *
     * One pointer per item, never one for the whole paste: removing one of them
     * later must not take the others with it. Nothing on the device is copied or
     * moved, which is what a collection is for, and a cut's clipboard is emptied
     * because the pointer has been placed.
     */
    private fun pasteIntoCollection(collectionId: String, clipboard: Clipboard) {
        val repository = collectionRepository ?: return
        val collection = _state.value.collections.firstOrNull { it.id == collectionId }
        if (collection == null) {
            setMessage(Message.Words(R.string.msg_collection_gone))
            return
        }
        val already = collection.entries.map { entry -> entry.providerId + "|" + entry.fileId }.toSet()
        var added = 0
        var skipped = 0
        clipboard.files.forEach { file ->
            val key = file.providerId + "|" + file.id
            if (key in already) {
                skipped++
                return@forEach
            }
            repository.addEntry(
                collectionId,
                CollectionEntry(
                    providerId = file.providerId,
                    fileId = file.id,
                    name = file.name,
                    isDirectory = file.isDirectory,
                ),
            )
            added++
        }
        _state.update {
            it.copy(
                collections = repository.all(),
                clipboard = if (clipboard.mode == ClipboardMode.MOVE) null else it.clipboard,
            )
        }
        _state.value.collections.firstOrNull { it.id == collectionId }?.let { updated ->
            trackedLaunch { loadCollectionPlace(updated) }
        }
        setMessage(
            BrowserWords.addedToCollection(
                added = added,
                name = Message.Words(R.string.msg_the_collection),
                skipped = skipped,
            ),
        )
    }

    /**
     * Applies his answer about two files with one name.
     *
     * Renaming and numbering both keep every file and only change the names;
     * overwriting drops the earlier one, which is what "one on top of the other"
     * means. If another name clashes after this answer, he is asked again rather
     * than having a rule chosen for him.
     */
    fun resolveArchiveConflict(choice: ArchiveConflictChoice, newName: String? = null) {
        val pending = pendingArchive ?: return
        _state.update { it.copy(archiveConflict = null) }
        val paths = pending.sources.map { it.path }
        val plan = ArchiveConflictRules.plan(paths, pending.duplicate, choice, newName)
        if (plan.isEmpty) {
            // Nothing to apply: an empty or unchanged name. The question comes back
            // rather than the file quietly keeping a name he did not choose.
            _state.update {
                it.copy(
                    archiveConflict = ArchiveConflictRequest(
                        type = pending.type,
                        sources = pending.sources,
                        duplicate = pending.duplicate,
                        remaining = pending.remaining,
                    ),
                    message = Message.Words(R.string.msg_index_name_same),
                )
            }
            return
        }
        val settled = pending.sources.mapIndexedNotNull { index, source ->
            when {
                index in plan.dropped -> null
                plan.renames[index] != null -> RenamedZipSource(source, plan.renames.getValue(index))
                else -> source
            }
        }
        val stillClashing = ArchiveConflictRules.duplicates(settled.map { it.path })
        if (stillClashing.isNotEmpty()) {
            val next = pending.copy(
                sources = settled,
                duplicate = stillClashing.first(),
                remaining = stillClashing.drop(1),
            )
            pendingArchive = next
            _state.update {
                it.copy(
                    archiveConflict = ArchiveConflictRequest(
                        type = next.type,
                        sources = settled,
                        duplicate = next.duplicate,
                        remaining = next.remaining,
                    ),
                )
            }
            return
        }
        pendingArchive = null
        trackedLaunch {
            runAction(R.string.op_create_archive, pending.type.label) {
                writeArchive(
                    type = pending.type,
                    folderId = pending.folderId,
                    targetName = pending.targetName,
                    sources = settled,
                    password = pending.password,
                    level = pending.level,
                    storeAlreadyCompressed = pending.storeAlreadyCompressed,
                )
            }
        }
    }

    /** Leaves the archive unmade, which is the honest answer to a question he cancels. */
    fun cancelArchiveConflict() {
        pendingArchive = null
        _state.update { it.copy(archiveConflict = null) }
        setMessage(Message.Words(R.string.msg_nothing_packed))
    }

    /**
     * Extracts an archive into a new folder named after it, next to the archive.
     *
     * ZIP and 7z go through the same steps and the same safety rules; only the
     * reader changes, because 7z keeps its index at the end of the file and has
     * to be read through a seekable copy.
     */
    fun extractArchive(archive: StorageFile) {
        // He asked for the answers before the work: where it goes, how much may come out and
        // what happens to a name that is already there. Nothing is read until he confirms.
        _state.update { it.copy(archiveExtractSetup = archive) }
    }

    /** The answers he gave on the extraction screen: run it now. */
    fun confirmExtract(archive: StorageFile, setup: ArchiveExtractSetup) {
        _state.update { it.copy(archiveExtractSetup = null) }
        extractArchiveAs(
            archive = archive,
            type = ArchiveType.ofFileName(archive.name),
            askOnFailure = true,
            setup = setup,
        )
    }

    /**
     * He answered the question about names that are already there: run it now.
     *
     * The answers go into the same setup the screen produced, so the extraction is the same
     * run with one more thing decided - nothing is restarted and nothing is half done.
     */
    fun resolveExtractConflicts(answers: Map<String, ExistingNameChoice>) {
        val ask = _state.value.archiveConflictAsk ?: return
        _state.update { it.copy(archiveConflictAsk = null) }
        extractArchiveAs(
            archive = ask.archive,
            type = ArchiveType.ofFileName(ask.archive.name),
            askOnFailure = ask.askOnFailure,
            setup = ask.setup.copy(answers = answers),
        )
    }

    /** Shuts the question without taking anything out. Nothing was written, so nothing is lost. */
    fun cancelExtractConflicts() {
        _state.update { it.copy(archiveConflictAsk = null) }
    }

    fun dismissExtractSetup() {
        _state.update {
            it.copy(
                archiveExtractSetup = null,
                archiveExtractDestination = null,
                archiveFolderPick = null,
                archiveConflictAsk = null,
            )
        }
    }

    /** Opens the folder tree at the folder he is in, so a destination can be picked. */
    fun pickExtractFolder() {
        val here = _state.value.crumbs.lastOrNull() ?: return
        loadPickLevel(here.id, here.name, emptyList())
    }

    /** Walks into a folder in the tree. */
    fun enterExtractFolder(folder: StorageFile) {
        val pick = _state.value.archiveFolderPick ?: return
        loadPickLevel(
            folderId = folder.id,
            name = folder.name,
            trail = pick.trail + (pick.folderId to pick.name),
        )
    }

    /** Walks back up one level, using the way he came rather than asking for a parent. */
    fun upExtractFolder() {
        val pick = _state.value.archiveFolderPick ?: return
        val previous = pick.trail.lastOrNull() ?: return
        loadPickLevel(previous.first, previous.second, pick.trail.dropLast(1))
    }

    /** Takes the folder on screen as where the contents land. */
    fun chooseExtractFolder() {
        val pick = _state.value.archiveFolderPick ?: return
        val path = (pick.trail.map { it.second } + pick.name).joinToString(" / ")
        _state.update {
            it.copy(
                archiveFolderPick = null,
                archiveExtractDestination = ArchiveDestination(pick.folderId, pick.name, path),
            )
        }
    }

    fun cancelExtractFolder() {
        _state.update { it.copy(archiveFolderPick = null) }
    }

    /** Back to landing where he is, which is what the screen says by itself. */
    fun clearExtractFolder() {
        _state.update { it.copy(archiveExtractDestination = null) }
    }

    /** One level of the tree: the folders in it, read now so the list is not stale. */
    private fun loadPickLevel(folderId: String, name: String, trail: List<Pair<String, String>>) {
        trackedLaunch {
            val folders = try {
                provider.list(folderId).filter { it.isDirectory }.sortedBy { it.name.lowercase() }
            } catch (error: Exception) {
                emptyList()
            }
            _state.update {
                it.copy(archiveFolderPick = ArchiveFolderPick(folderId, name, trail, folders))
            }
        }
    }

    /**
     * He chose to carry on past his size limit.
     *
     * What already landed stays, and only the entries that never ran are tried now, so the
     * archive is not taken apart a second time from the top.
     */
    fun continuePastLimit() {
        val ask = _state.value.extractionLimitAsk ?: return
        _state.update { it.copy(extractionLimitAsk = null) }
        extractArchiveAs(
            archive = ask.archive,
            type = ArchiveType.ofFileName(ask.archive.name),
            askOnFailure = false,
            setup = ask.setup,
            selection = ask.remaining.toSet(),
        )
    }

    /** He chose to stop at his limit: what landed stays and nothing more is written. */
    fun stopAtLimit() {
        val ask = _state.value.extractionLimitAsk
        _state.update { it.copy(extractionLimitAsk = null) }
        val stopped = Message.Words(R.string.msg_extract_stopped_at_limit)
        setMessage(
            if (ask != null && ask.setup?.deleteArchiveAfter == true) {
                Message.Run(
                    listOf(
                        stopped,
                        Message.Words(R.string.msg_archive_kept_partial, listOf(ask.archive.name)),
                    ),
                )
            } else {
                stopped
            },
        )
    }

    /** He gave the password for the archive he is opening. Tried once, then said plainly. */
    fun extractArchiveWithPassword(archive: StorageFile, password: String) {
        _state.update { it.copy(archivePasswordAsk = null) }
        extractArchiveAs(
            archive = archive,
            type = ArchiveType.ofFileName(archive.name),
            askOnFailure = false,
            password = password,
        )
    }

    fun dismissArchivePassword() {
        _state.update { it.copy(archivePasswordAsk = null) }
    }

    /** Extracts with the method the user picked after the first attempt failed. */
    fun extractArchiveWith(archive: StorageFile, type: ArchiveType) {
        _state.update { it.copy(extractionRetry = null) }
        extractArchiveAs(archive, type, askOnFailure = false)
    }

    fun dismissExtractionRetry() {
        _state.update { it.copy(extractionRetry = null) }
    }

    /**
     * Reads the archive the way its name says, and asks which method to try when
     * that does not work. Extraction never asks first: the extension is right far
     * more often than not, and a question before every extraction is a question
     * nobody wants.
     */
    private fun extractArchiveAs(
        archive: StorageFile,
        type: ArchiveType?,
        askOnFailure: Boolean,
        password: String? = null,
        /** What he answered on the extraction screen, or null for the older direct callers. */
        setup: ArchiveExtractSetup? = null,
        /** Entries to take out, or null for all of them. */
        selection: Set<String>? = null,
    ) {
        // Where it lands: the folder he picked on the screen, or the one he is standing in.
        val folderId = setup?.destinationFolderId ?: _state.value.folderId ?: return
        val label = "Extract " + (type?.label ?: "archive")
        trackedLaunch {
            // A split archive is read as the whole set it belongs to, so everything below
            // works from the archive's own name rather than from the name of one part.
            val source = try {
                archiveSource(archive)
            } catch (missing: SplitMissing) {
                setMessage(
                    Message.Words(
                        R.string.msg_split_part_missing,
                        listOf(missing.missing.joinToString(", ")),
                    ),
                )
                return@trackedLaunch
            }
            val sourceName = source.name
            val isSevenZ = type == ArchiveType.SEVEN_Z || sourceName.endsWith(".7z", ignoreCase = true)
            // tar is not a format the creation screen offers yet, so it never arrives as a type:
            // the name is what says it is one, the same way an unknown archive is recognised.
            val isTar = type == ArchiveType.TAR ||
                (type == null && sourceName.endsWith(".tar", ignoreCase = true))
            // RAR is not a format this app reads by itself: its reader lives in the extras folder,
            // and a build without that folder has no RAR at all.
            val isRar = sourceName.endsWith(".rar", ignoreCase = true)
            // A protected ZIP says so in its own headers, so it is asked for before the
            // extraction is tried: one question instead of a failed attempt, a message
            // about an archive that could not be opened, and then the same question.
            if (ArchiveType.ofFileName(sourceName) == ArchiveType.ZIP && password == null) {
                val protected = runCatching {
                    openSource(source).use { input ->
                        ArchivePassword.needsPassword(input, ArchiveType.ZIP)
                    }
                }.getOrDefault(false)
                if (protected) {
                    _state.update { it.copy(archivePasswordAsk = archive) }
                    setMessage(Message.Words(R.string.msg_archive_password_needed))
                    return@trackedLaunch
                }
            }
            runAction(
                if (type == null) R.string.op_extract_plain else R.string.op_extract_archive,
                type?.label,
            ) {
                if (isRar && rarBridge == null) {
                    // Not "damaged", and not "try another method": this build simply cannot
                    // open a RAR, and saying which build can is the whole answer.
                    setMessage(Message.Words(R.string.msg_rar_full_edition))
                    return@runAction
                }
                val entries = try {
                    openSource(source).use { input ->
                        when {
                            isRar -> rarBridge!!.list(input, password)
                            isTar -> TarArchiveReader(limits = ArchiveLimits()).list(input)
                            isSevenZ -> SevenZArchiveReader(limits = ArchiveLimits(), password = password)
                                .list(input)
                            // A protected ZIP needs the other reader: the plain one cannot
                            // open an encrypted entry at all, whatever the password.
                            password != null -> ZipPasswordArchive(
                                limits = ArchiveLimits(),
                                password = password,
                                charset = zipCharset(),
                            ).list(input)
                            else -> zipReader.list(input, zipCharset())
                        }
                    }
                } catch (error: Exception) {
                    // A refused archive is not a broken one and not a matter of the wrong
                    // method: it is the archive that is the problem, and the listing is
                    // where it is caught, before a single byte has been written.
                    val refused = (error as? ArchiveException)?.problem?.takeIf {
                        it == ArchiveProblem.UNSAFE_ENTRY || it == ArchiveProblem.BOMB
                    }
                    if (refused != null) {
                        setMessage(Message.Archive(refused))
                        return@runAction
                    }
                    val problem = (error as? ArchiveException)?.problem
                    // A protected archive is not a broken one: ask for the password instead
                    // of suggesting the other method, which would not help.
                    if (problem == ArchiveProblem.NEEDS_PASSWORD || problem == ArchiveProblem.WRONG_PASSWORD) {
                        _state.update { it.copy(archivePasswordAsk = archive) }
                        setMessage(
                            if (problem == ArchiveProblem.WRONG_PASSWORD) {
                                Message.Words(R.string.msg_archive_password_wrong)
                            } else {
                                Message.Words(R.string.msg_archive_password_needed)
                            },
                        )
                    } else if (askOnFailure) {
                        _state.update { it.copy(extractionRetry = archive) }
                        setMessage(Message.Words(R.string.msg_archive_open_other_method))
                    } else {
                        setMessage(Message.Words(R.string.msg_archive_open_failed))
                    }
                    return@runAction
                }
                if (entries.isEmpty()) {
                    if (askOnFailure) {
                        _state.update { it.copy(extractionRetry = archive) }
                    }
                    setMessage(Message.Words(R.string.msg_archive_empty))
                    return@runAction
                }
                val baseName = FileNames.baseName(archive.name)
                val taken = provider.namesIn(folderId)
                // Straight out means straight into the folder he is standing in,
                // with the usual clash handling for each name that lands there.
                // The screen's folder name wins when he typed one; an empty one keeps the
                // archive's own name, which is what extracting used to do.
                val asked = setup?.folderName?.trim().orEmpty()
                val wrap = asked.isNotEmpty() || options().wrapOnExtract
                val folderName = if (wrap) {
                    FileNames.uniqueName(
                        asked.ifBlank { baseName }.ifBlank { "extracted" },
                        taken,
                        isDirectory = true,
                    )
                } else {
                    ""
                }
                // Ask before anything is written: every name that clashes is known from the
                // listing, so one question covers all of them and cancelling costs nothing.
                // Wrapping puts the contents in a folder that does not exist yet, so nothing
                // there can clash and there is nothing to ask.
                if (setup != null && setup.conflict == ExistingNameChoice.ASK &&
                    setup.answers.isEmpty() && !wrap
                ) {
                    val probe = ExtractionRules.plan(entries, taken, ExistingNameChoice.ASK)
                    if (probe.asking.isNotEmpty()) {
                        _state.update {
                            it.copy(
                                archiveConflictAsk = ArchiveConflictAsk(
                                    archive = archive,
                                    clashing = probe.asking,
                                    setup = setup,
                                    askOnFailure = askOnFailure,
                                ),
                            )
                        }
                        setMessage(
                            Message.Words(
                                R.string.msg_extract_names_taken,
                                listOf(probe.asking.size.toString()),
                            ),
                        )
                        return@runAction
                    }
                }
                // Where the files landed, kept for the record history makes of this.
                var landedIn: String? = null
                // The plan that was used, so the summary can say what happened to the clashes.
                var planUsed: ExtractionPlan? = null
                // What came out before the size limit stopped it, so the question can say it.
                var extractedSoFar: List<String> = emptyList()
                val report = try {
                journaledWork(
                    operation = label,
                    source = archive.name,
                    destination = folderName.ifEmpty { _state.value.currentName },
                    total = entries.size,
                ) { checkpoint ->
                    // Unpacking reads and writes streams: it belongs on the same
                    // thread as every other piece of file work.
                    val unpacked = withContext(Dispatchers.IO) {
                        val destinationId = if (wrap) {
                            provider.createDirectory(folderId, folderName).id
                        } else {
                            folderId
                        }
                        landedIn = destinationId
                        var written = 0
                        val landed = mutableListOf<String>()
                        val sizes = entries.associate { it.path to it.size }
                        var outBytes = 0L
                        val maxBytes = setup?.maxBytes
                        val packed = openSource(source).use { input ->
                            // What he chose about a name that is already there is applied by
                            // the plan, so the readers keep writing by path and the answer
                            // still reaches the disk.
                            val plain = archiveBridge.sink(destinationId)
                            val sink = if (setup != null) {
                                val plan = ExtractionRules.plan(
                                    entries = entries,
                                    taken = provider.namesIn(destinationId),
                                    // What he answered for each name wins; anything he did not
                                    // answer for follows the answer he applied to the rest. An
                                    // answer of ASK left over here keeps both, because by now he
                                    // has been asked and a second question is not coming.
                                    answers = setup.answers,
                                    fallback = if (setup.conflict == ExistingNameChoice.ASK) {
                                        ExistingNameChoice.RENAME_ALL
                                    } else {
                                        setup.conflict
                                    },
                                )
                                // A file that is bigger than the limit by itself is a
                                // different question from the running total: the setting says
                                // whether such a file is left out or stops the whole thing.
                                val oversized = if (setup.maxBytes == null) {
                                    emptyList()
                                } else {
                                    entries
                                        .filter { !it.isDirectory && it.size > setup.maxBytes }
                                        .map { it.path }
                                }
                                val decided = if (
                                    oversized.isNotEmpty() &&
                                    options().oversizedFile == OversizedFile.SKIP
                                ) {
                                    plan.copy(
                                        writes = plan.writes - oversized.toSet(),
                                        skipped = plan.skipped + oversized,
                                    )
                                } else {
                                    plan
                                }
                                planUsed = decided
                                PlannedZipSink(plain, decided)
                            } else {
                                plain
                            }
                            val progress = { entry: String ->
                                written++
                                landed += entry
                                outBytes += sizes[entry] ?: 0L
                                _state.update {
                                    it.copy(message = Message.Words(R.string.msg_extracting, listOf(entry)))
                                }
                                checkpoint(written, 0)
                                // The limit is judged on what has actually come out, at the
                                // end of an entry, so a file is never left half written.
                                if (maxBytes != null && outBytes > maxBytes) throw OverLimit()
                            }
                            val done = when {
                                isRar -> rarBridge!!.extract(
                                    input = input,
                                    sink = sink,
                                    selection = selection,
                                    password = password,
                                    onProgress = progress,
                                )
                                isTar -> TarExtractor(limits = ArchiveLimits())
                                    .extract(input, sink, selection = selection, onProgress = progress)
                                isSevenZ -> SevenZExtractor(limits = ArchiveLimits(), password = password)
                                    .extract(input, sink, selection = selection, onProgress = progress)
                                password != null -> ZipPasswordArchive(
                                    limits = ArchiveLimits(),
                                    password = password,
                                    charset = zipCharset(),
                                ).extract(input, sink, selection = selection, onProgress = progress)
                                else -> zipExtractor.extract(
                                    input = input,
                                    sink = sink,
                                    selection = selection,
                                    onProgress = progress,
                                    charset = zipCharset(),
                                )
                            }
                            done
                        }
                        extractedSoFar = landed.toList()
                        packed
                    }
                    unpacked
                }
                } catch (limit: OverLimit) {
                    // Nothing is lost: every entry that finished is written and committed, and
                    // the question says how many. What has not been tried is kept, so carrying
                    // on picks up from there instead of starting the archive again.
                    val done = extractedSoFar
                    val left = entries.map { it.path }.filterNot { it in done }
                    val answered = setup
                    if (answered != null && options().limitBehaviour == LimitBehaviour.ASK) {
                        _state.update {
                            it.copy(
                                extractionLimitAsk = ExtractionLimitAsk(
                                    archive = archive,
                                    done = done.size,
                                    remaining = left,
                                    setup = answered,
                                ),
                            )
                        }
                    } else {
                        setMessage(
                            if (setup?.deleteArchiveAfter == true) {
                                Message.Run(
                                    listOf(
                                        Message.Words(R.string.msg_extract_stopped_at_limit),
                                        Message.Words(
                                            R.string.msg_archive_kept_partial,
                                            listOf(archive.name),
                                        ),
                                    ),
                                )
                            } else {
                                Message.Words(R.string.msg_extract_stopped_at_limit)
                            },
                        )
                    }
                    loadNow(folderId)
                    return@runAction
                } catch (error: Exception) {
                    // The contents can be protected while the names are not: the archive
                    // opened, and the password is only needed to take anything out of it.
                    val problem = (error as? ArchiveException)?.problem
                    if (problem == ArchiveProblem.NEEDS_PASSWORD || problem == ArchiveProblem.WRONG_PASSWORD ||
                        ArchivePassword.looksEncrypted(error) ||
                        (!isSevenZ && password == null)
                    ) {
                        // A ZIP that will not give up its contents is either protected or
                        // broken, and the plain reader cannot tell them apart: asking for a
                        // password is the only way to find out, and cancelling costs nothing.
                        _state.update { it.copy(archivePasswordAsk = archive) }
                        setMessage(
                            if (!isSevenZ && password == null && !ArchivePassword.looksEncrypted(error)) {
                                Message.Words(R.string.msg_zip_needs_password)
                            } else {
                                Message.Words(R.string.msg_archive_password_needed)
                            },
                        )
                    } else {
                        setMessage(
                            Message.Around(
                                R.string.msg_nothing_extracted,
                                listOf(
                                    (error as? ArchiveException)?.let { failure ->
                                        Message.Archive(failure.problem, failure.limit)
                                    } ?: Message.Said(error.message.orEmpty()),
                                ),
                            ),
                        )
                    }
                    return@runAction
                }
                // What came out of the archive is recorded, so the history says it was
                // unpacked and can take it back out again.
                val made = landedIn?.let { where ->
                    val top = entries.map { it.path.substringBefore('/') }.toSet()
                    try {
                        provider.list(where).filter { it.name in top }
                    } catch (error: Exception) {
                        emptyList()
                    }
                }.orEmpty()
                if (made.isNotEmpty()) {
                    record(
                        kind = LoggedOperationKind.EXTRACTED,
                        destinationName = folderName.ifEmpty { _state.value.currentName },
                        entries = made.map { LoggedEntry(fileId = it.id, name = it.name) },
                        toFolderPath = _state.value.crumbs.joinToString("/") { it.name },
                        destinationParentId = landedIn,
                    )
                }
                loadNow(folderId)
                val plan = planUsed
                val clashes = if (plan == null) 0 else plan.renamed + plan.replaced + plan.skipped.size
                val summary = if (plan != null && clashes > 0) {
                    Message.Words(
                        R.string.msg_extract_conflict_summary,
                        listOf(
                            plan.renamed.toString(),
                            plan.replaced.toString(),
                            plan.skipped.size.toString(),
                        ),
                    )
                } else {
                    BrowserWords.extractSummary(report)
                }
                // The switch he set before the run decides, and it only ever acts on a whole
                // extraction: a partial one still needs the archive it came from, and saying
                // that is the difference between a switch and a switch that does nothing.
                val wantedGone = setup?.deleteArchiveAfter == true
                val kept = wantedGone && !report.isFullSuccess
                setMessage(
                    if (kept) {
                        Message.Run(
                            listOf(
                                summary,
                                Message.Words(R.string.msg_archive_kept_partial, listOf(archive.name)),
                            ),
                        )
                    } else {
                        summary
                    },
                )
                if (wantedGone && report.isFullSuccess) delete(listOf(archive))
                // Where it went, said with a way there: the folder an extraction landed in is
                // the one thing he cannot see from here.
                val landedFolder = landedIn
                if (report.extracted.isNotEmpty() && landedFolder != null) {
                    _state.update {
                        it.copy(
                            landedNotice = LandedNotice(
                                folderId = landedFolder,
                                folderName = folderName.ifEmpty { _state.value.currentName },
                                files = report.extracted.size,
                            ),
                        )
                    }
                }
            }
        }
    }

    /** Opens the details sheet for one item, worded for a person. */
    fun showProperties(file: StorageFile) {
        val current = _state.value
        val properties = FilePropertyBuilder.describe(
            file = file,
            location = current.crumbs.map { it.name },
            capabilities = current.capabilities,
            locationStartsWithDeviceRoot = current.crumbs.firstOrNull()?.id ==
                current.deviceStorageRootId,
        )
        _state.update { it.copy(properties = properties) }
        if (file.isDirectory) {
            // Counting what a folder holds is a walk, so it lands in the sheet
            // after it finishes instead of holding the sheet shut.
            trackedLaunch {
                try {
                    val summary = fileTools.summarize(file.id)
                    val contents = FilePropertyBuilder.contents(
                        bytes = summary.bytes,
                        files = summary.files,
                        folders = summary.folders,
                        truncated = summary.truncated,
                    )
                    _state.update { current ->
                        current.properties
                            ?.takeIf { open -> open.name == file.name }
                            ?.let { open -> current.copy(properties = open.copy(contents = contents)) }
                            ?: current
                    }
                } catch (error: Exception) {
                    // A folder that cannot be walked simply has no contents line.
                }
            }
        }
    }

    fun dismissProperties() {
        _state.update { it.copy(properties = null) }
    }

    /**
     * Ends the search: the query goes, the scan stops, and the list of the
     * folder comes back.
     */
    fun closeSearch() {
        searchJob?.cancel()
        _state.update {
            it.copy(searchQuery = "", searchOutcome = null, searching = false)
        }
    }

    fun updateSearchQuery(text: String) {
        _state.update { it.copy(searchQuery = text) }
        // A path is not a search: it goes somewhere, so the field offers folders as he types
        // rather than files that match the words.
        if (PathEntry.looksLikeAPath(text)) {
            searchJob?.cancel()
            // The hits follow the outcome, so clearing it clears the list.
            _state.update { it.copy(searching = false, searchOutcome = null) }
            suggestPaths(text)
            return
        }
        _state.update { it.copy(pathSuggestions = emptyList()) }
        startSearch(text.trim())
    }

    /**
     * Keeps the question on screen under a name he chose.
     *
     * The whole text is kept, filters and all: the field reads both, and a saved search that
     * dropped the filters would answer a different question than the one he saved.
     */
    fun saveCurrentSearch(name: String) {
        val query = _state.value.searchQuery.trim()
        if (query.isEmpty()) return
        val kept = savedSearchBridge?.add(name, query) ?: return
        _state.update { it.copy(savedSearches = kept) }
    }

    /** Asks a kept question again: its words go back in the field, which runs the search. */
    fun runSavedSearch(id: String) {
        val saved = _state.value.savedSearches.firstOrNull { it.id == id } ?: return
        updateSearchQuery(saved.query)
    }

    fun forgetSavedSearch(id: String) {
        val kept = savedSearchBridge?.remove(id) ?: return
        _state.update { it.copy(savedSearches = kept) }
    }

    /**
     * The folders a typed path could mean.
     *
     * The parts he has finished are walked one listing at a time, then the last part is a
     * prefix: only folders are offered, because a path leads to a folder.
     */
    private fun suggestPaths(text: String) {
        val query = PathEntry.parse(text) ?: return
        val start = when (query.base) {
            PathQuery.Base.TOP -> rootFolderId
            PathQuery.Base.CURRENT -> _state.value.folderId ?: rootFolderId
            PathQuery.Base.PARENT -> _state.value.crumbs.dropLast(1).lastOrNull()?.id ?: rootFolderId
        }
        pathJob?.cancel()
        pathJob = viewModelScope.launch {
            var at = start
            val walked = mutableListOf<Crumb>()
            for (part in PathEntry.settledParts(query)) {
                val child = try {
                    provider.list(at).firstOrNull {
                        it.isDirectory && it.name.equals(part, ignoreCase = true)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    null
                }
                if (child == null) {
                    _state.update { it.copy(pathSuggestions = emptyList()) }
                    return@launch
                }
                at = child.id
                walked += Crumb(child.id, child.name)
            }
            val prefix = PathEntry.prefixOf(query)
            val found = try {
                provider.list(at)
                    .filter { it.isDirectory && it.name.startsWith(prefix, ignoreCase = true) }
                    .sortedBy { it.name.lowercase() }
                    .take(PATH_SUGGESTIONS)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                emptyList()
            }
            val trail = _state.value.crumbs + walked
            _state.update {
                it.copy(
                    pathSuggestions = found.map { folder ->
                        PathSuggestion(id = folder.id, name = folder.name, trail = trail)
                    },
                )
            }
        }
    }

    /** Opens one of the folders the typed path offered. */
    fun openPathSuggestion(suggestion: PathSuggestion) {
        pathJob?.cancel()
        _state.update {
            it.copy(
                searchQuery = "",
                pathSuggestions = emptyList(),
                searchOutcome = null,
                searching = false,
            )
        }
        _state.update { it.copy(crumbs = crumbsFor(suggestion.id, suggestion.name)) }
        load(suggestion.id)
    }

    /**
     * Enter on a typed path.
     *
     * One folder offered is the answer; a name typed in full opens even if it is the only one
     * that matches; anything else says the folder is not here rather than searching for the
     * words, which is what a path was never meant to be.
     */
    fun submitTypedPath() {
        val text = _state.value.searchQuery
        if (!PathEntry.looksLikeAPath(text)) return
        val offered = _state.value.pathSuggestions
        val typed = PathEntry.parse(text)?.parts?.lastOrNull().orEmpty()
        val chosen = when {
            offered.size == 1 -> offered.first()
            else -> offered.firstOrNull { it.name.equals(typed, ignoreCase = true) }
        }
        if (chosen != null) {
            openPathSuggestion(chosen)
        } else {
            _state.update { it.copy(pathMissing = true) }
        }
    }

    fun dismissPathMissing() {
        _state.update { it.copy(pathMissing = false) }
    }

    /** Widens or narrows a search that is already running, without retyping it. */
    fun setSearchScope(scope: SearchScope) {
        if (_state.value.searchScope == scope) return
        _state.update { it.copy(searchScope = scope) }
        startSearch(_state.value.searchQuery.trim())
    }

    /**
     * Chooses how a search is answered: the indexes first, or one named index.
     *
     * Neither choice is a promise the app cannot keep: a smart scan falls back to
     * the live scan when every index comes back empty, and "scan in" refuses
     * rather than quietly searching somewhere else when no index is pointed at.
     */
    fun setSearchMode(mode: SearchMode) {
        if (_state.value.searchMode == mode) return
        _state.update { it.copy(searchMode = mode, searchGroupId = it.searchGroupId) }
        startSearch(_state.value.searchQuery.trim())
    }

    /** Points "Scan in" at one index, which is what makes that mode do anything. */
    fun setSearchGroup(groupId: String) {
        _state.update { it.copy(searchGroupId = groupId, searchMode = SearchMode.IN_GROUP) }
        startSearch(_state.value.searchQuery.trim())
    }

    /** Re-reads the indexes, for a group that was just built or changed. */
    fun refreshIndexes() {
        _state.update { it.copy(indexGroups = indexBridge?.groups() ?: emptyList()) }
    }

    private fun startSearch(query: String) {
        searchJob?.cancel()
        // What he typed is words plus the filters around them: the words are what the index
        // and the walk are asked for, and the filters narrow what comes back.
        val parsed = SearchQuery.parse(query)
        _state.update { it.copy(searchParsed = parsed) }
        if (query.isEmpty()) {
            _state.update {
                it.copy(
                    searchOutcome = null,
                    searching = false,
                    searchNote = null,
                    searchGroupsAsked = 0,
                    searchFellBack = false,
                )
            }
            return
        }
        val state = _state.value
        // Filters on their own are a search too: "type:image" asks for every picture, and the
        // words being empty is not the same as nothing to look for.
        if (parsed.text.isEmpty() && !parsed.filters.isEmpty) {
            startLiveSearch("", fellBack = false)
            return
        }
        val index = indexBridge
        if (index != null) {
            val groups = index.groups()
            val asked = when (state.searchMode) {
                SearchMode.SMART -> IndexSearchRules.order(groups)
                SearchMode.IN_GROUP -> listOfNotNull(
                    groups.firstOrNull { it.id == state.searchGroupId && it.state.exists },
                )
                // A full scan does not ask an index at all: what was built covers what it
                // was built for, and he asked for everything.
                SearchMode.FULL -> emptyList()
            }
            if (state.searchMode == SearchMode.IN_GROUP && asked.isEmpty()) {
                _state.update {
                    it.copy(
                        indexGroups = groups,
                        searchOutcome = null,
                        searching = false,
                        searchNote = null,
                        searchGroupsAsked = 0,
                        message = if (groups.any { group -> group.state.exists }) {
                            Message.Words(R.string.msg_choose_index)
                        } else {
                            Message.Words(R.string.msg_no_index_yet)
                        },
                    )
                }
                return
            }
            if (asked.isNotEmpty()) {
                startIndexSearch(parsed.text, index, asked, state.searchMode)
                return
            }
            // A smart scan with nothing built has nothing to ask: the live scan is
            // the whole answer, and the count line says so.
        }
        startLiveSearch(parsed.text, fellBack = false)
    }

    /**
     * Answers the question from the named indexes.
     *
     * A smart scan asks every built index, newest build first, and only when all
     * of them come back empty does it walk the folders instead. A scan inside one
     * index asks that one and stops there, because "search in this index" means
     * exactly that.
     */
    private fun startIndexSearch(
        query: String,
        index: IndexBridge,
        asked: List<IndexGroup>,
        mode: SearchMode,
    ) {
        _state.update { it.copy(searching = true, searchNote = null) }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            try {
                // One index covers every place the app can reach, so the rows that
                // belong to another place are left out: this browser can only open
                // what its own provider can read.
                val entries = withContext(Dispatchers.IO) {
                    val found = LinkedHashMap<String, IndexEntry>()
                    asked.forEach { group ->
                        index.search(listOf(group.id), IndexQuery(text = query), INDEX_RESULT_LIMIT)
                            .filter { it.providerId == provider.providerId }
                            .forEach { entry ->
                                found.putIfAbsent(entry.providerId + "|" + entry.fileId, entry)
                            }
                    }
                    found.values.toList()
                }
                if (entries.isEmpty() && mode == SearchMode.SMART) {
                    startLiveSearch(query, fellBack = true)
                    return@launch
                }
                val hits = rank(entries.map { it.asSearchHit() }.filter { keeps(it) })
                _state.update {
                    it.copy(
                        indexGroups = index.groups(),
                        searchOutcome = SearchOutcome(
                            query = query,
                            hits = hits,
                            scanned = asked.sumOf { group -> group.state.entries },
                            stoppedEarly = false,
                        ),
                        // A smart search is not finished when the indexes answer: they only
                        // know what was there when they were built, so the folders are walked
                        // for the rest and the count line keeps saying it is still looking.
                        searching = mode == SearchMode.SMART,
                        searchGroupsAsked = asked.size,
                        searchFellBack = false,
                        searchNote = IndexSearchRules.note(asked),
                    )
                }
                if (mode != SearchMode.SMART) return@launch
                // An index holds what was in the folders when it was built. Searching only the
                // indexes left out every file made or copied since, which is why a file he
                // could see in the folder never came back: the folders are walked for the rest
                // and what they add comes after the index's own results.
                val rest = withContext(Dispatchers.IO) { liveOutcome(query, _state.value) } ?: return@launch
                val seen = hits.mapTo(mutableSetOf()) { it.file.providerId + "|" + it.file.id }
                val extra = rank(
                    rest.hits
                        .filter { keeps(it) }
                        .filter { seen.add(it.file.providerId + "|" + it.file.id) },
                )
                _state.update {
                    it.copy(
                        searchOutcome = SearchOutcome(
                            query = query,
                            hits = hits + extra,
                            scanned = asked.sumOf { group -> group.state.entries } + rest.scanned,
                            stoppedEarly = rest.stoppedEarly,
                        ),
                        searching = false,
                        searchNote = SearchNote.IndexThenFolders(hits.size),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        searching = false,
                        searchNote = null,
                        message = Message.Words(R.string.msg_index_error, listOf(errorWords.forError(error))),
                    )
                }
            }
        }
    }

    /**
     * Walks the folders for a query, from the place the search is scoped to.
     *
     * Null when there is no folder to walk from, which is the case in a collection:
     * its rows are pointers, not a tree.
     */
    private suspend fun liveOutcome(
        query: String,
        state: BrowserUiState,
        onProgress: (Int) -> Unit = {},
    ): SearchOutcome? {
        val folderId = state.folderId ?: return null
        // The whole storage means the root the user opened, not the folder they
        // happen to be standing in.
        val storageRootId = state.crumbs.firstOrNull()?.id ?: folderId
        val full = state.searchMode == SearchMode.FULL
        val scope = state.searchScope
        // A full scan walks where he is standing, not the whole device: inside a folder it
        // takes that folder and everything under it, and at the top of a storage it is the
        // whole device because that is the folder he is in. He asked for this after the
        // first build walked everything wherever he stood.
        val searchRoot = if (scope == SearchScope.STORAGE) storageRootId else folderId
        val rootLabel = state.crumbs.joinToString(" / ") { it.name }
        val engine = when {
            full -> fullScanEngine
            scope == SearchScope.STORAGE -> deepSearchEngine
            else -> searchEngine
        }
        return engine.search(searchRoot, rootLabel, query, onProgress)
    }

    /** The hits, best first, by the words he typed and what he actually opens. */
    private fun rank(hits: List<SearchHit>): List<SearchHit> {
        val text = _state.value.searchParsed?.text.orEmpty()
        return SearchRank.order(
            hits = hits,
            text = text,
            opens = { file -> opens?.count(file.providerId, file.id) ?: 0 },
        )
    }

    /** Whether a hit passes the filters he typed, which are the ones on screen now. */
    private fun keeps(hit: SearchHit): Boolean {
        val filters = _state.value.searchParsed?.filters ?: return true
        if (filters.isEmpty) return true
        val tags = tagRepository?.assignment()?.tagsFor(hit.file.providerId, hit.file.id)
            ?: emptySet()
        return SearchQuery.keeps(hit.file, hit.folderPath, tags, filters)
    }

    /** Walks the folders now, which is what a smart scan falls back to. */
    private fun startLiveSearch(query: String, fellBack: Boolean) {
        val state = _state.value
        if (state.folderId == null) return
        // One search at a time on the screen: a walk of the whole device and a fingerprint
        // search both report on the main screen, and two bars saying different things at
        // once is the confusion worth avoiding. Starting this one puts the other away.
        hashJob?.cancel()
        _state.update { it.copy(searching = true, searchScanned = 0, hashSearch = null) }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            try {
                val outcome = liveOutcome(query, _state.value) { scanned ->
                    _state.update { it.copy(searchScanned = scanned) }
                }
                    ?: return@launch
                _state.update {
                    it.copy(
                        searchOutcome = outcome,
                        searching = false,
                        searchGroupsAsked = 0,
                        searchFellBack = fellBack,
                        searchNote = SearchNote.LiveScan(fellBack),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        searching = false,
                        errorMessage = errorWords.forError(error),
                        errorLabelRes = R.string.op_search,
                    )
                }
            }
        }
    }

    /** Opens a search result: folders are browsed, files are handed to an app. */
    fun openSearchHit(hit: SearchHit) {
        val state = _state.value
        if (state.searchGroupsAsked > 0 && !state.searchFellBack) {
            openIndexHit(hit)
            return
        }
        closeSearch()
        openHit(hit)
    }

    /**
     * Opens a result that came from the index, after asking the device about it.
     *
     * An index is a picture with an age, and a file can move or go after the
     * picture was taken. Opening one that has gone would show an error from deep
     * inside the storage layer, so the row is checked first: a file that is still
     * there opens as usual, and one that is not says so, leaves the list, and is
     * forgotten by the index so it cannot come back.
     */
    private fun openIndexHit(hit: SearchHit) {
        viewModelScope.launch {
            val stillThere = try {
                provider.get(hit.file.id) != null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                false
            }
            if (stillThere) {
                closeSearch()
                openHit(hit)
                return@launch
            }
            indexBridge?.forget(hit.file.providerId, hit.file.id)
            _state.update { state ->
                val outcome = state.searchOutcome
                state.copy(
                    searchOutcome = outcome?.copy(
                        hits = outcome.hits.filterNot { it.file.id == hit.file.id },
                    ),
                    message = null,
                    messageVerdict = IndexRevalidation.verdict(false),
                )
            }
        }
    }

    private fun openHit(hit: SearchHit) {
        if (hit.file.isDirectory) {
            openFolderById(hit.file.id, hit.file.name)
        } else {
            _events.tryEmit(BrowserEvent.OpenFile(hit.file))
        }
    }

    /** Turns one of the small details under a file name on or off. */
    fun setDetailField(field: DetailField, on: Boolean) {
        val repository = detailSettings ?: return
        val next = repository.read().with(field, on)
        repository.write(next)
        _state.update { it.copy(detailSettings = next) }
    }

    /** Which of folders, files or both a folder row says are inside it. */
    fun setFolderContents(contents: FolderContents) {
        val repository = detailSettings ?: return
        val next = repository.read().withContents(contents)
        repository.write(next)
        _state.update { it.copy(detailSettings = next) }
    }

    /**
     * Removes one of the folders the device already has from the favourites.
     *
     * It is remembered, so the row does not come back at the next launch: an
     * automatic favourite he removed once is a decision, not a default.
     */
    /**
     * Takes a favourite off the rail without going to it.
     *
     * He asked for this: a thing saved on the right could only be removed by finding it in
     * its folder and unmarking it there.
     */
    fun removeFavourite(favourite: Favourite) {
        val repository = favouritesRepository ?: return
        repository.remove(favourite.id)
        _state.update {
            it.copy(
                favourites = repository.all(),
                message = if (favourite.isFile) {
                    Message.Words(R.string.msg_bookmark_removed, listOf(favourite.name))
                } else {
                    Message.Words(R.string.msg_removed_from_favourites_named, listOf(favourite.name))
                },
            )
        }
    }

    fun removeAutoFavourite(file: StorageFile) {
        autoFavourites?.remove(AutoFavourites.key(file))
        _state.update {
            it.copy(
                autoFavourites = AutoFavourites.visible(
                    deviceFolders = deviceFolders,
                    pinned = it.favourites,
                    removed = autoFavourites?.removed() ?: emptySet(),
                ),
                message = Message.Words(R.string.msg_removed_from_favourites_named, listOf(file.name)),
            )
        }
    }

    /**
     * Pins or unpins a folder or a single file.
     *
     * A bookmarked file keeps the folder it lives in, because reaching it means going where
     * it is: the app opens the folder and marks the file in it, which is what a bookmark to
     * one file has to mean.
     */
    fun toggleFavourite(file: StorageFile) {
        val repository = favouritesRepository ?: return
        val existing = _state.value.favourites.firstOrNull { it.id == file.id }
        if (existing != null) {
            repository.remove(existing.id)
            _state.update {
                it.copy(
                    message = if (existing.isFile) {
                        Message.Words(R.string.msg_bookmark_removed, listOf(file.name))
                    } else {
                        Message.Words(R.string.msg_removed_from_favourites)
                    },
                )
            }
        } else {
            repository.add(
                Favourite(
                    id = file.id,
                    name = file.name,
                    providerId = file.providerId,
                    isFile = !file.isDirectory,
                    parentId = if (file.isDirectory) null else file.parentId,
                    parentName = if (file.isDirectory) null else _state.value.currentName,
                ),
            )
            _state.update {
                it.copy(
                    message = if (file.isDirectory) {
                        Message.Words(R.string.msg_added_to_favourites)
                    } else {
                        Message.Words(R.string.msg_bookmarked, listOf(file.name))
                    },
                )
            }
        }
        _state.update {
            it.copy(
                favourites = repository.all(),
                autoFavourites = AutoFavourites.visible(
                    deviceFolders = deviceFolders,
                    pinned = repository.all(),
                    removed = autoFavourites?.removed() ?: emptySet(),
                ),
            )
        }
    }

    /** Opens the tools sheet: checksums, empty folders, largest files. */
    /** Opens the icon picker for one file or folder. */
    fun openIconPicker(file: StorageFile) {
        _state.update { it.copy(iconTarget = file) }
    }

    fun closeIconPicker() {
        _state.update { it.copy(iconTarget = null) }
    }

    /** Sets the icon of the item the picker is open for, or clears it. */
    fun setItemIcon(choice: FileIconChoice?) {
        val target = _state.value.iconTarget ?: return
        val repository = iconRepository ?: return
        repository.setItemIcon(target.providerId, target.id, choice)
        _state.update { it.copy(iconOverrides = repository.overrides(), iconTarget = null) }
    }

    /** Sets the icon for every file with the same extension, or clears it. */
    fun setExtensionIcon(choice: FileIconChoice?) {
        val target = _state.value.iconTarget ?: return
        val repository = iconRepository ?: return
        repository.setExtensionIcon(IconRules.extensionKey(target.name, target.isDirectory), choice)
        _state.update { it.copy(iconOverrides = repository.overrides(), iconTarget = null) }
    }

    /**
     * Sets the icon for a whole kind of file from anywhere, not only from the
     * sheet that is tied to one item, so settings can change it too.
     */
    fun setKindIcon(extension: String, choice: FileIconChoice?) {
        val repository = iconRepository ?: return
        repository.setExtensionIcon(extension, choice)
        _state.update { it.copy(iconOverrides = repository.overrides()) }
    }

    /** Opens the tag sheet for one item. */
    fun openTagSheet(file: StorageFile) {
        _state.update { it.copy(tagTarget = file) }
    }

    fun closeTagSheet() {
        _state.update { it.copy(tagTarget = null) }
    }

    /** Opens the question that tags everything he has picked, from any folder. */
    fun openSelectionTags() {
        _state.update { it.copy(selectionTags = true) }
    }

    fun closeSelectionTags() {
        _state.update { it.copy(selectionTags = false) }
    }

    /**
     * Puts one tag on everything picked, or takes it off.
     *
     * A tag is the thing he reaches for when a dozen files belong together, and setting them
     * one at a time was the wrong way round. The selection spans folders, so every item is
     * tagged where it actually lives.
     */
    fun tagSelection(tag: String, present: Boolean) {
        val repository = tagRepository ?: return
        val clean = TagRules.normalize(tag)
        if (!TagRules.isValid(clean)) return
        val picked = _state.value.picked.values.toList()
        if (picked.isEmpty()) return
        val place = _state.value.crumbs.joinToString("/") { it.name }
        picked.forEach { item ->
            repository.setTag(item.file.providerId, item.file.id, clean, present)
            if (present) {
                repository.note(item.file.providerId, item.file.id, item.file.name, place)
            }
        }
        val assignment = repository.assignment()
        _state.update {
            it.copy(
                tags = assignment,
                selectionTags = false,
                // A filter that no longer matches anything would empty the list.
                tagFilter = it.tagFilter?.takeIf { active ->
                    assignment.allTags.any { used -> used.equals(active, ignoreCase = true) }
                },
            )
        }
    }

    /** Adds or removes one tag on the item whose sheet is open. */
    fun setTag(tag: String, present: Boolean) {
        val target = _state.value.tagTarget ?: return
        val repository = tagRepository ?: return
        val clean = TagRules.normalize(tag)
        if (!TagRules.isValid(clean)) return
        repository.setTag(target.providerId, target.id, clean, present)
        if (present) {
            // Where it is, written down while it is in hand: an id cannot say later.
            val place = _state.value.crumbs.joinToString("/") { it.name }
            val name = _state.value.tagTarget?.name ?: target.id
            repository.note(target.providerId, target.id, name, place)
        }
        val assignment = repository.assignment()
        _state.update {
            it.copy(
                tags = assignment,
                // A filter that no longer matches anything would empty the list.
                tagFilter = it.tagFilter?.takeIf { active ->
                    assignment.allTags.any { used -> used.equals(active, ignoreCase = true) }
                },
            )
        }
    }

    /** Narrows the list to one tag, or clears the filter with null. */
    fun setTagFilter(tag: String?) {
        _state.update { it.copy(tagFilter = tag) }
    }

    fun openCollections() {
        _state.update {
            it.copy(collections = collectionRepository?.all() ?: it.collections, collectionsOpen = true)
        }
    }

    fun closeCollections() {
        _state.update { it.copy(collectionsOpen = false) }
    }

    fun createCollection(name: String, folderId: String? = null, folderName: String? = null) {
        val repository = collectionRepository ?: return
        val created = repository.create(name)
        if (folderId != null) {
            repository.setDestination(created.id, folderId, folderName)
        }
        _state.update { it.copy(collections = repository.all()) }
    }

    /**
     * Sets the folder a collection creates things in.
     *
     * The list is re-read from the repository afterwards, so the collection being looked
     * at and the collection in the sheet agree about where new things go.
     */
    fun setCollectionDestination(collectionId: String, folderId: String?, folderName: String?) {
        val repository = collectionRepository ?: return
        repository.setDestination(collectionId, folderId, folderName)
        _state.update { it.copy(collections = repository.all()) }
    }

    fun deleteCollection(id: String) {
        val repository = collectionRepository ?: return
        repository.delete(id)
        _state.update {
            it.copy(
                collections = repository.all(),
            )
        }
    }

    /**
     * Opens a collection as a place: its contents are the list.
     *
     * A collection is a set of pointers, so what the list shows is the files they
     * point at, looked up when the place is opened. A pointer whose file has gone
     * is counted and named rather than shown as a row that opens into an error.
     */
    fun viewCollection(id: String) {
        val collection = _state.value.collections.firstOrNull { it.id == id } ?: return
        placeReturn = _state.value.crumbs to _state.value.folderId
        _state.update {
            it.copy(
                collectionsOpen = false,
                collectionPlaceId = id,
                crumbs = listOf(Crumb(id, collection.name)),
                selection = emptySet(), picked = emptyMap(),
                selectionMode = false,
                isLoading = true,
                errorMessage = null,
            )
        }
        trackedLaunch { loadCollectionPlace(collection) }
    }

    /** Reads the files a collection points at, and says what has gone. */
    private suspend fun loadCollectionPlace(collection: Collection) {
        // The list is a collection now, not a folder: a folder read still on its way is
        // dropped rather than painting the folder's rows over the collection's.
        askedFolderId = null
        val items = mutableListOf<StorageFile>()
        val missing = mutableSetOf<String>()
        collection.entries.forEach { entry ->
            val file = try {
                provider.get(entry.fileId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            if (file == null) missing += entryKey(entry) else items += file
        }
        _state.update {
            it.copy(
                collectionPlaceId = collection.id,
                items = items,
                missingEntries = missing,
                folderId = null,
                capabilities = ProviderCapabilities(),
                manualOrder = emptyList(),
                isLoading = false,
                selection = emptySet(), picked = emptyMap(),
                message = if (missing.isEmpty()) {
                    null
                } else {
                    Message.Count(R.plurals.msg_missing_from_folders, missing.size)
                },
            )
        }
    }

    /** Leaves the collection place and goes back to the folder it was opened from. */
    fun leaveCollectionPlace() {
        val (crumbs, folderId) = placeReturn ?: (_state.value.crumbs to null)
        placeReturn = null
        _state.update {
            it.copy(
                collectionPlaceId = null,
                crumbs = crumbs.ifEmpty { listOf(Crumb(rootFolderId, rootFolderName)) },
                missingEntries = emptySet(),
            )
        }
        val target = folderId ?: crumbs.lastOrNull()?.id ?: rootFolderId
        load(target)
    }

        /** Opens the picker for adding an item to a collection. */
    fun startAddToCollection(file: StorageFile) {
        _state.update {
            it.copy(
                addToCollectionTarget = file,
                collections = collectionRepository?.all() ?: it.collections,
            )
        }
    }

    fun cancelAddToCollection() {
        _state.update { it.copy(addSelectionToCollection = false) }
        _state.update { it.copy(addToCollectionTarget = null) }
    }

    /** Opens the collection picker for everything selected, rather than one file. */
    fun startAddSelectionToCollection() {
        val state = _state.value
        if (state.selectedFiles.isEmpty()) {
            setMessage(Message.Words(R.string.msg_choose_collection_items))
            return
        }
        _state.update {
            it.copy(addToCollectionTarget = null, addSelectionToCollection = true)
        }
    }

    fun addToCollection(collectionId: String) {
        val state = _state.value
        val repository = collectionRepository ?: return
        if (state.addSelectionToCollection) {
            val files = state.selectedFiles
            if (files.isEmpty()) {
                _state.update { it.copy(addSelectionToCollection = false) }
                return
            }
            files.forEach { file ->
                repository.addEntry(
                    collectionId,
                    CollectionEntry(
                        providerId = file.providerId,
                        fileId = file.id,
                        name = file.name,
                        isDirectory = file.isDirectory,
                    ),
                )
            }
            val name = state.collections.firstOrNull { it.id == collectionId }?.name
            _state.update {
                it.copy(
                    collections = repository.all(),
                    addSelectionToCollection = false,
                    selection = emptySet(), picked = emptyMap(),
                    selectionMode = false,
                    message = BrowserWords.addedToCollection(
                        added = files.size,
                        name = name?.let { Message.Said(it) }
                            ?: Message.Words(R.string.msg_the_collection),
                        skipped = 0,
                    ),
                )
            }
            return
        }
        val file = _state.value.addToCollectionTarget ?: return
        repository.addEntry(
            collectionId,
            CollectionEntry(
                providerId = file.providerId,
                fileId = file.id,
                name = file.name,
                isDirectory = file.isDirectory,
            ),
        )
        _state.update {
            it.copy(
                collections = repository.all(),
                addToCollectionTarget = null,
                message = Message.Words(R.string.msg_added_to_the_collection),
            )
        }
    }

        /** Removes every entry whose file has gone. */
        /** Opens an entry: a folder is browsed, a file is handed to an app. */
        /**
     * Shows a file inside the app when it is a picture or text.
     *
     * The read is capped: text from the start of the file, a picture only when
     * it is small enough to decode. Everything else gets a line saying so, which
     * is more useful than a spinner that never finishes.
     */
    fun showPreview(file: StorageFile) {
        val kind = PreviewRules.kindFor(file.name, file.isDirectory)
        if (kind == PreviewKind.NONE) {
            _state.update {
                it.copy(
                    preview = PreviewState(
                        name = file.name,
                        kind = kind,
                        loading = false,
                        noteWords = Message.Words(R.string.msg_preview_cannot_draw),
                    ),
                )
            }
            return
        }
        if (kind == PreviewKind.IMAGE && !PreviewRules.fitsImageLimit(file.size)) {
            _state.update {
                it.copy(
                    preview = PreviewState(
                        name = file.name,
                        kind = kind,
                        loading = false,
                        noteWords = Message.Words(R.string.msg_preview_picture_too_large),
                    ),
                )
            }
            return
        }

        _state.update { it.copy(preview = PreviewState(name = file.name, kind = kind)) }
        if (kind == PreviewKind.ARCHIVE) {
            showArchivePreview(file)
            return
        }
        trackedLaunch {
            val state = try {
                val limit = if (kind == PreviewKind.TEXT) {
                    PreviewRules.MAX_TEXT_BYTES
                } else {
                    PreviewRules.MAX_IMAGE_BYTES.toInt()
                }
                val bytes = provider.openRead(file.id).use { input ->
                    val buffer = ByteArray(limit)
                    var read = 0
                    while (read < limit) {
                        val step = input.read(buffer, read, limit - read)
                        if (step <= 0) break
                        read += step
                    }
                    buffer.copyOf(read)
                }
                if (kind == PreviewKind.TEXT) {
                    PreviewState(
                        name = file.name,
                        kind = kind,
                        loading = false,
                        text = String(bytes, Charsets.UTF_8),
                    )
                } else {
                    PreviewState(name = file.name, kind = kind, loading = false, bytes = bytes)
                }
            } catch (error: Exception) {
                PreviewState(
                    name = file.name,
                    kind = kind,
                    loading = false,
                    note = errorWords.forError(error),
                )
            }
            _state.update { it.copy(preview = state) }
        }
    }

    /**
     * Lists what an archive holds without unpacking it.
     *
     * Only the entry names and sizes are read, so looking inside costs nothing on
     * the device and nothing is written anywhere. The list is capped, and the note
     * says so when the cap was reached rather than pretending the archive is short.
     */
    /**
     * The bytes of an archive, which for a split archive are all of its parts in order.
     *
     * A split archive is not a smaller archive with one part missing: it is a broken one. The
     * parts are read in the order they were written, joined as they are read, so nothing has to
     * be copied to the disk first and a 4 GB set costs no extra space.
     */
    private class ArchiveSource(
        /** What to read it as: the archive's own name, not the name of a part. */
        val name: String,
        val split: SplitReading.Split?,
        val parts: List<StorageFile>,
    )

    /** A split archive with a part missing, which is named rather than called damaged. */
    private class SplitMissing(val missing: List<String>) : Exception()

    /** The archive as one thing: the file itself, or every part of the set it belongs to. */
    private suspend fun archiveSource(file: StorageFile): ArchiveSource {
        val folderId = file.parentId
        if (folderId != null) {
            val siblings = runCatching { provider.list(folderId) }.getOrNull().orEmpty()
            val split = SplitReading.partsOf(file.name, siblings.map { it.name }.toSet())
            if (split != null) {
                if (!split.complete) throw SplitMissing(split.missing)
                val ordered = split.parts.mapNotNull { part ->
                    siblings.firstOrNull { it.name.equals(part, ignoreCase = true) }
                }
                if (ordered.size == split.parts.size) {
                    val name = when (split.type) {
                        ArchiveType.ZIP -> split.baseName + ".zip"
                        ArchiveType.SEVEN_Z -> split.baseName + ".7z"
                        ArchiveType.TAR -> split.baseName + ".tar"
                    }
                    return ArchiveSource(name = name, split = split, parts = ordered)
                }
            }
        }
        return ArchiveSource(name = file.name, split = null, parts = listOf(file))
    }

    /** Opens the archive for reading: one stream, over one part or over all of them. */
    private suspend fun openSource(source: ArchiveSource): InputStream {
        val parts = source.parts
        if (parts.size == 1) return provider.openRead(parts[0].id)
        val streams = parts.map { provider.openRead(it.id) }
        return java.io.SequenceInputStream(java.util.Collections.enumeration(streams))
    }

    private fun showArchivePreview(file: StorageFile) {
        trackedLaunch {
            val preview = try {
                val limits = ArchiveLimits(maxEntries = PreviewRules.MAX_ARCHIVE_ENTRIES)
                val source = archiveSource(file)
                val extension = FileNames.extensionOf(source.name).lowercase()
                val rar = rarBridge?.takeIf { extension == "rar" }
                val entries = openSource(source).use { input ->
                    when {
                        rar != null -> rar.list(input, null)
                        extension == "7z" -> SevenZArchiveReader(limits).list(input)
                        extension == "tar" -> TarArchiveReader(limits).list(input)
                        else -> ZipArchiveReader(limits).list(input)
                    }
                }
                PreviewState(
                    name = file.name,
                    kind = PreviewKind.ARCHIVE,
                    loading = false,
                    // Folders are kept as well as files: looking inside an archive is walking
                    // it the way a folder is walked, not reading one long list of paths.
                    entries = entries.map {
                        PreviewEntry(path = it.path, size = it.size, isDirectory = it.isDirectory)
                    },
                    archiveFile = file,
                    // The numbers are the listing's own: nothing is unpacked to count them.
                    inspection = ArchiveInspector.inspect(entries, file.size ?: 0L),
                    encrypted = runCatching {
                        openSource(source).use { input ->
                            ArchivePassword.needsPassword(input, ArchiveType.ofFileName(source.name) ?: ArchiveType.ZIP)
                        }
                    }.getOrDefault(false),
                    // Said plainly, because a set of parts read as one archive is exactly the
                    // kind of thing that looks wrong when it works.
                    noteWords = source.split?.let {
                        Message.Words(R.string.msg_split_joined, listOf(it.parts.size))
                    },
                )
            } catch (missing: SplitMissing) {
                PreviewState(
                    name = file.name,
                    kind = PreviewKind.ARCHIVE,
                    loading = false,
                    noteWords = Message.Words(
                        R.string.msg_split_part_missing,
                        listOf(missing.missing.joinToString(", ")),
                    ),
                )
            } catch (error: Exception) {
                // A refused archive has its own sentence, and it is the whole answer: "this
                // holds an entry that would be written outside the folder" is not something
                // to bury behind "could not be read".
                val refusal = error as? ArchiveException
                PreviewState(
                    name = file.name,
                    kind = PreviewKind.ARCHIVE,
                    loading = false,
                    noteWords = if (refusal != null) {
                        Message.Words(
                            R.string.msg_archive_read_failed,
                            listOf(errorWords.forArchive(refusal.problem, refusal.limit)),
                        )
                    } else {
                        Message.Words(
                            R.string.msg_archive_read_failed,
                            listOf(errorWords.forError(error)),
                        )
                    },
                )
            }
            _state.update { it.copy(preview = preview) }
        }
    }

    /** Goes into a folder inside the archive being previewed. */
    fun openArchiveFolder(path: String) {
        _state.update { state ->
            val preview = state.preview ?: return@update state
            state.copy(preview = preview.copy(folder = path.trim('/')))
        }
    }

    /** Goes up one folder inside the archive being previewed. */
    fun archiveUp() {
        _state.update { state ->
            val preview = state.preview ?: return@update state
            state.copy(preview = preview.copy(folder = ArchiveBrowse.parentOf(preview.folder)))
        }
    }

    /** Unpacks the archive he is looking inside, through the same question any extract asks. */
    fun extractPreviewed() {
        val file = _state.value.preview?.archiveFile ?: return
        _state.update { it.copy(preview = null) }
        extractArchive(file)
    }

    fun dismissPreview() {
        // A file opened out of an archive goes back to the archive rather than shutting the
        // place he was standing in: closing one file should not lose the folder around it.
        val place = archivePlace
        archivePlace = null
        _state.update { it.copy(preview = place) }
    }

    /**
     * One file out of the archive, opened the way a file on the disk is opened.
     *
     * Nothing is unpacked to his folders and nothing is written: the entry is read out of the
     * archive into memory, up to the same cap a preview already uses, and shown. A file this
     * app cannot show says so instead of opening a viewer that would fail.
     */
    fun openArchiveEntry(path: String) {
        val preview = _state.value.preview ?: return
        val file = preview.archiveFile ?: return
        val kind = PreviewRules.kindFor(path)
        if (kind != PreviewKind.TEXT && kind != PreviewKind.IMAGE) {
            setMessage(
                Message.Words(
                    R.string.msg_archive_entry_not_openable,
                    listOf(path.substringAfterLast('/')),
                ),
            )
            return
        }
        // A protected archive cannot give a file up without its password, and the reading
        // happens off the main thread, so the question is asked before the read rather than
        // out of a failure that has already been tried.
        if (preview.encrypted && preview.password == null) {
            _state.update { it.copy(entryPasswordAsk = path) }
            setMessage(Message.Words(R.string.msg_archive_entry_password_needed))
            return
        }
        readArchiveEntry(file, path, kind, preview.password)
    }

    /** He gave the password for a file inside the archive he is looking at. */
    fun openArchiveEntryWithPassword(password: String) {
        val path = _state.value.entryPasswordAsk ?: return
        _state.update { it.copy(entryPasswordAsk = null) }
        val preview = _state.value.preview ?: return
        val file = preview.archiveFile ?: return
        // Kept for this archive only: the next file inside it opens without asking again,
        // and nothing about the password is written anywhere.
        _state.update { it.copy(preview = it.preview?.copy(password = password)) }
        readArchiveEntry(file, path, PreviewRules.kindFor(path), password)
    }

    fun dismissArchiveEntryPassword() {
        _state.update { it.copy(entryPasswordAsk = null) }
    }

    /**
     * One file out of the archive, read into memory and shown.
     *
     * RAR and a protected archive are read through their own extractors into a sink that keeps
     * the bytes in memory instead of writing them: the plain reader knows neither, which is why
     * opening a file inside either of them used to fail.
     */
    private fun readArchiveEntry(
        file: StorageFile,
        path: String,
        kind: PreviewKind,
        password: String?,
    ) {
        val place = _state.value.preview
        trackedLaunch {
            val next = try {
                val limit = if (kind == PreviewKind.TEXT) {
                    PreviewRules.MAX_TEXT_BYTES
                } else {
                    PreviewRules.MAX_IMAGE_BYTES.toInt()
                }
                val source = archiveSource(file)
                val read = openSource(source).use { input ->
                    readEntryBytes(input, source.name, path, password, limit)
                }
                PreviewState(
                    name = path.substringAfterLast('/'),
                    kind = kind,
                    loading = false,
                    text = if (kind == PreviewKind.TEXT) String(read.bytes, Charsets.UTF_8) else null,
                    bytes = if (kind == PreviewKind.IMAGE) read.bytes else null,
                    noteWords = if (read.partial) {
                        Message.Words(
                            R.string.msg_preview_partial,
                            listOf(path.substringAfterLast('/')),
                        )
                    } else {
                        null
                    },
                )
            } catch (missing: SplitMissing) {
                PreviewState(
                    name = path.substringAfterLast('/'),
                    kind = kind,
                    loading = false,
                    noteWords = Message.Words(
                        R.string.msg_split_part_missing,
                        listOf(missing.missing.joinToString(", ")),
                    ),
                )
            } catch (error: Exception) {
                val refusal = error as? ArchiveException
                PreviewState(
                    name = path.substringAfterLast('/'),
                    kind = kind,
                    loading = false,
                    note = if (refusal != null) {
                        errorWords.forArchive(refusal.problem, refusal.limit)
                    } else {
                        errorWords.forError(error)
                    },
                )
            }
            archivePlace = place
            _state.update { it.copy(preview = next) }
        }
    }

    /**
     * One entry's bytes, by whichever reader can open that archive.
     *
     * The plain reader reads ZIP, 7z and tar from the top and stops at the entry. A RAR, and
     * any archive that wants a password, has to go through its extractor: the entry is
     * selected, written into memory and read from there, so nothing lands in his folders.
     */
    private fun readEntryBytes(
        input: InputStream,
        archiveName: String,
        path: String,
        password: String?,
        maxBytes: Int,
    ): ArchiveEntryReader.Read {
        val type = ArchiveType.ofFileName(archiveName)
        val extension = FileNames.extensionOf(archiveName).lowercase()
        val rar = rarBridge?.takeIf { extension == "rar" }
        val sink = MemoryZipSink(maxBytes)
        when {
            rar != null -> rar.extract(input, sink, setOf(path), password) {}
            password != null && type == ArchiveType.SEVEN_Z ->
                SevenZExtractor(limits = ArchiveLimits(), password = password)
                    .extract(input, sink, setOf(path)) {}
            password != null && type != ArchiveType.TAR -> ZipPasswordArchive(
                limits = ArchiveLimits(),
                password = password,
                charset = zipCharset(),
            ).extract(input, sink, setOf(path)) {}
            else -> return ArchiveEntryReader.read(
                input = input,
                path = path,
                type = type,
                maxBytes = maxBytes,
            )
        }
        // An extractor that wrote nothing found nothing: the entry is not in this archive
        // under that name, which is not the same as an empty file.
        if (!sink.wrote) throw ArchiveException(ArchiveProblem.ENTRY_UNWRITABLE)
        return ArchiveEntryReader.Read(path, sink.bytes(), sink.partial)
    }

    /** The archive's own CRC-32, read through the stream without taking anything out. */
    fun testArchiveCrc() = checksumOf(R.string.msg_archive_crc, ArchiveInspector::crc32Of)

    /** The archive's own SHA-256, read the same way. */
    fun testArchiveSha() = checksumOf(R.string.msg_archive_sha, ArchiveInspector::sha256Of)

    /**
     * Reads the archive's own bytes and says what they come out as.
     *
     * It is the file he has that is measured, not the entries inside it: that is the number he
     * can compare with the same archive somewhere else, and it costs one pass over the file
     * with nothing written anywhere.
     */
    private fun checksumOf(
        @androidx.annotation.StringRes labelRes: Int,
        read: (java.io.InputStream) -> Any,
    ) {
        val file = _state.value.preview?.archiveFile ?: return
        trackedLaunch {
            runAction(labelRes) {
                val value = try {
                    provider.openRead(file.id).use { input -> read(input).toString() }
                } catch (error: Exception) {
                    errorWords.forError(error)
                }
                _state.update { state ->
                    val preview = state.preview ?: return@update state
                    state.copy(
                        preview = preview.copy(checksumLabel = labelRes, checksumValue = value),
                    )
                }
            }
        }
    }

    fun openHistory() {
        // The five minutes run whether or not the app was open, so what has expired is
        // dropped the next time history is looked at.
        recentDeletes?.purge()
        _state.update {
            it.copy(
                history = historyRepository?.all() ?: it.history,
                unfinishedOperations = unfinishedFromJournal(),
                historyOpen = true,
            )
        }
    }

    fun closeHistory() {
        _state.update { it.copy(historyOpen = false) }
    }

    /** How many operations the history keeps. Shortening it drops the oldest now. */
    fun setHistoryKeep(keep: Int) {
        historySettings?.saveKeep(keep)
        _state.update {
            it.copy(
                historyKeep = historySettings?.keep() ?: it.historyKeep,
                history = historyRepository?.all() ?: it.history,
            )
        }
    }

    /** Whether the history records new operations. Turning it off keeps what is there. */
    fun setHistoryRecording(recording: Boolean) {
        historySettings?.saveRecording(recording)
        _state.update { it.copy(historyRecording = recording) }
    }

    /**
     * Removes the rows he picked from the history, and only those.
     *
     * Nothing on the device is touched: the history records what happened, and dropping a
     * row from it is forgetting the note, not undoing the work. A row that was saved goes
     * with the rest, because he picked it here, in the list it sits in.
     */
    fun deleteHistoryEntries(ids: Set<String>) {
        val repository = historyRepository ?: return
        if (ids.isEmpty()) return
        ids.forEach { id -> repository.remove(id) }
        _state.update { it.copy(history = repository.all()) }
        setMessage(Message.Count(R.plurals.msg_history_removed, ids.size))
    }

    fun clearHistory() {
        val repository = historyRepository ?: return
        repository.all().forEach { repository.remove(it.id) }
        _state.update { it.copy(history = emptyList()) }
    }

    /**
     * Reverses one finished operation, as far as that can be done honestly.
     *
     * The entry is removed from the history once it is undone, so the same undo
     * cannot be pressed twice and delete something that was made since.
     */
    fun undoOperation(operation: LoggedOperation) {
        val repository = historyRepository ?: return
        if (!operation.undoable) {
            setMessage(Message.Words(R.string.msg_undo_impossible))
            return
        }
        // A delete with the bin off is held for five minutes by the app's own storage, and
        // its journal entries carry those hold ids rather than the bin's. That is what he
        // reported: undo went to the bin, which had never seen these files, and failed.
        val heldUntil = operation.heldUntil
        if (operation.kind == LoggedOperationKind.DELETE && heldUntil != null) {
            val keeper = recentDeletes
            if (keeper == null) {
                setMessage(Message.Words(R.string.msg_undo_copy_missing))
                return
            }
            if (System.currentTimeMillis() >= heldUntil) {
                setMessage(Message.Words(R.string.msg_undo_too_old))
                return
            }
            trackedLaunch {
                runAction(R.string.op_put_it_back) {
                    var back = 0
                    operation.entries.forEach { entry ->
                        val holdId = entry.fileId ?: return@forEach
                        if (keeper.restore(holdId)) back++
                    }
                    repository.remove(operation.id)
                    _state.update { it.copy(history = repository.all()) }
                    _state.value.folderId?.let { loadNow(it) }
                    setMessage(
                        if (back == 0) {
                            Message.Words(R.string.msg_undo_nothing_back)
                        } else {
                            Message.Count(R.plurals.msg_undo_back, back)
                        },
                    )
                }
            }
            return
        }
        // A delete the bin took is a different thing from a delete that removed the file:
        // the first one still exists, in the bin, and putting it back is what undo means
        // there. It goes back to the folder it came from, not to the one on screen.
        if (operation.fromBin) {
            val bridge = binBridge
            if (bridge == null) {
                setMessage(Message.Words(R.string.msg_undo_bin_not_open))
                return
            }
            trackedLaunch {
                runAction(R.string.op_put_it_back) {
                    var back = 0
                    var missing = 0
                    operation.entries.forEach { entry ->
                        val binId = entry.fileId ?: return@forEach
                        val into = entry.originalParentId?.takeIf { it.isNotBlank() }
                            ?: _state.value.folderId
                            ?: return@forEach
                        if (bridge.restore(binId, into)) back++ else missing++
                    }
                    repository.remove(operation.id)
                    _state.update { it.copy(history = repository.all()) }
                    refreshBin()
                    _state.value.folderId?.let { loadNow(it) }
                    setMessage(
                        when {
                            missing == 0 && back == 1 -> Message.Words(R.string.msg_undo_from_bin_one)
                            missing == 0 -> Message.Count(R.plurals.msg_undo_from_bin, back)
                            back == 0 -> Message.Words(R.string.msg_undo_bin_gone)
                            else -> Message.Words(
                                R.string.msg_undo_bin_partly,
                                listOf(back, missing),
                            )
                        },
                    )
                }
            }
            return
        }
        val folderId = _state.value.folderId
        trackedLaunch {
            runAction(R.string.op_undo) {
                when (operation.kind) {
                    // Nothing to undo: the change was made by something else, not by the
                    // app, and putting it back would be a change of the app's own making.
                    LoggedOperationKind.TRACKED -> Unit
                    LoggedOperationKind.RENAME -> {
                        operation.entries.forEach { entry ->
                            val id = entry.fileId ?: return@forEach
                            val name = entry.originalName ?: return@forEach
                            val file = provider.get(id) ?: return@forEach
                            val back = engine.rename(file, name)
                            collectionRepository?.followFile(
                                providerId = file.providerId,
                                fileId = file.id,
                                newFileId = back.id,
                                newName = back.name,
                            )
                        }
                    }

                    LoggedOperationKind.REPLACE -> {
                        operation.entries.forEach { entry ->
                            val id = entry.fileId ?: return@forEach
                            val before = entry.previousText ?: return@forEach
                            val file = provider.get(id) ?: return@forEach
                            provider.openWrite(
                                parentId = requireNotNull(file.parentId) {
                                    "a file with no folder cannot be written back"
                                },
                                name = file.name,
                                mimeType = file.mimeType ?: "text/plain",
                            ).use { out -> out.write(before.toByteArray(Charsets.UTF_8)) }
                        }
                    }

                    LoggedOperationKind.CREATE, LoggedOperationKind.ZIP -> {
                        operation.entries.forEach { entry ->
                            val id = entry.fileId ?: return@forEach
                            val file = provider.get(id) ?: return@forEach
                            engine.delete(listOf(file))
                        }
                    }

                    LoggedOperationKind.COPY, LoggedOperationKind.EXTRACTED -> {
                        val parentId = operation.destinationParentId ?: return@runAction
                        val names = operation.entries.map { it.name }.toSet()
                        val copies = provider.list(parentId).filter { it.name in names }
                        if (copies.isNotEmpty()) engine.delete(copies)
                    }

                    LoggedOperationKind.MOVE -> {
                        val parentId = operation.destinationParentId ?: return@runAction
                        val names = operation.entries.map { it.name }.toSet()
                        val moved = provider.list(parentId).filter { it.name in names }
                        moved.forEach { file ->
                            val back = operation.entries.firstOrNull { it.name == file.name }
                                ?.originalParentId ?: return@forEach
                            engine.move(listOf(file), back)
                            // The file is back where it came from, under the id the
                            // journal recorded, so every pointer follows it home.
                            collectionRepository?.followFile(
                                providerId = file.providerId,
                                fileId = file.id,
                                newFileId = operation.entries.firstOrNull { it.name == file.name }
                                    ?.fileId ?: file.id,
                                newName = file.name,
                            )
                        }
                    }

                    LoggedOperationKind.DELETE -> {
                        // Only a delete that was kept can come back, and only while its five
                        // minutes are running. Anything else says so instead of pretending.
                        val keeper = recentDeletes
                        val until = operation.heldUntil
                        if (keeper == null || until == null || System.currentTimeMillis() >= until) {
                            setMessage(Message.Words(R.string.msg_undo_too_old))
                            _state.update { it.copy(redoOffer = null) }
                            return@runAction
                        }
                        var back = 0
                        operation.entries.forEach { entry ->
                            val holdId = entry.fileId ?: return@forEach
                            if (keeper.restore(holdId)) back++
                        }
                        setMessage(
                            if (back == 0) {
                                Message.Words(R.string.msg_undo_nothing_back)
                            } else {
                                Message.Count(R.plurals.msg_undo_back, back)
                            },
                        )
                    }
                    // An index is the app's own record, not a file: there is nothing here
                    // to put back, and the row says so instead of offering it.
                    LoggedOperationKind.INDEX_BUILD, LoggedOperationKind.INDEX_DELETE -> Unit
                }
                repository.remove(operation.id)
                _state.update { it.copy(history = repository.all()) }
                folderId?.let { loadNow(it) }
                // Five minutes to change his mind: the undo is offered back as a redo,
                // with the operation it undid in hand so the redo is the same work again.
                _state.update {
                    it.copy(
                        undoneNotice = true,
                        redoOffer = RedoOffer(operation = operation, undoneAt = System.currentTimeMillis()),
                    )
                }
            }
        }
    }

    /**
     * Does the undone operation again, within five minutes of undoing it.
     *
     * It is the same work, done from the facts the history kept: a rename renamed back, a
     * move or a copy made again from where the files came from. What cannot be done again
     * from those facts says so rather than pretending.
     */
    fun redoLast() {
        val offer = _state.value.redoOffer ?: return
        if (!RedoRules.canRedo(offer.undoneAt, System.currentTimeMillis())) {
            _state.update { it.copy(redoOffer = null) }
            setMessage(Message.Words(R.string.msg_redo_too_old))
            return
        }
        val operation = offer.operation
        val folderId = _state.value.folderId
        trackedLaunch {
            runAction(R.string.op_redo) {
                val destination = operation.destinationParentId
                when (operation.kind) {
                    // Nothing to redo, for the same reason there is nothing to undo.
                    LoggedOperationKind.TRACKED -> Unit
                    LoggedOperationKind.RENAME -> operation.entries.forEach { entry ->
                        val parent = entry.originalParentId ?: return@forEach
                        val before = entry.originalName ?: return@forEach
                        val file = provider.list(parent).firstOrNull { it.name == before } ?: return@forEach
                        engine.rename(file, entry.name)
                    }

                    LoggedOperationKind.MOVE, LoggedOperationKind.COPY -> {
                        if (destination == null) {
                            setMessage(Message.Words(R.string.msg_redo_no_folder))
                            _state.update { it.copy(redoOffer = null) }
                            return@runAction
                        }
                        // The files are back where they came from, so they are found there by
                        // name, which is how the undo found them too.
                        val sources = operation.entries.mapNotNull { entry ->
                            entry.originalParentId?.let { parent ->
                                provider.list(parent).firstOrNull { it.name == entry.name }
                            }
                        }
                        if (sources.isEmpty()) {
                            setMessage(Message.Words(R.string.msg_redo_files_gone))
                            _state.update { it.copy(redoOffer = null) }
                            return@runAction
                        }
                        if (operation.kind == LoggedOperationKind.MOVE) {
                            engine.move(sources, destination)
                        } else {
                            engine.copy(sources, destination, ConflictPolicy.RENAME) { }
                        }
                    }

                    LoggedOperationKind.CREATE, LoggedOperationKind.ZIP -> {
                        setMessage(Message.Words(R.string.msg_redo_create))
                        _state.update { it.copy(redoOffer = null) }
                        return@runAction
                    }

                    LoggedOperationKind.EXTRACTED -> {
                        setMessage(Message.Words(R.string.msg_redo_unpack))
                        _state.update { it.copy(redoOffer = null) }
                        return@runAction
                    }

                    LoggedOperationKind.DELETE -> {
                        setMessage(Message.Words(R.string.msg_redo_delete))
                        _state.update { it.copy(redoOffer = null) }
                        return@runAction
                    }

                    LoggedOperationKind.REPLACE -> {
                        setMessage(Message.Words(R.string.msg_redo_replace))
                        _state.update { it.copy(redoOffer = null) }
                        return@runAction
                    }
                    LoggedOperationKind.INDEX_BUILD, LoggedOperationKind.INDEX_DELETE -> Unit
                }
                _state.update { it.copy(redoOffer = null) }
                folderId?.let { loadNow(it) }
                setMessage(Message.Words(R.string.msg_redone))
            }
        }
    }

    /** Drops the offer without redoing anything. */
    fun dismissRedo() {
        _state.update { it.copy(redoOffer = null) }
    }

    /** Opens the batch rename sheet for the current selection. */
    fun openBatchRename() {
        val files = _state.value.selectedFiles
        if (files.isEmpty()) {
            setMessage(Message.Words(R.string.msg_select_to_rename))
            return
        }
        _state.update { it.copy(batchRenameOpen = true, renameTexts = emptyMap()) }
        trackedLaunch {
            // A pattern can ask for a line of a file, and the preview is worked out on every
            // keystroke, so the text is read once here rather than on each one. Only text
            // files are read, and only the part a preview would read.
            val texts = mutableMapOf<String, String?>()
            files.filter {
                PreviewRules.kindFor(it.name) == com.engemaa.fileflow.core.model.PreviewKind.TEXT
            }.forEach { file ->
                texts[file.id] = runCatching {
                    provider.openRead(file.id).use { input ->
                        val buffer = ByteArray(PreviewRules.MAX_TEXT_BYTES)
                        var read = 0
                        while (read < buffer.size) {
                            val step = input.read(buffer, read, buffer.size - read)
                            if (step <= 0) break
                            read += step
                        }
                        val bytes = if (read == buffer.size) buffer else buffer.copyOf(read)
                        (TextBytes.decode(bytes) as? TextBytes.Decoded.Text)?.text
                    }
                }.getOrNull()
            }
            _state.update { it.copy(renameTexts = texts) }
        }
    }

    /** The page that explains the pattern commands, opened from the rename sheet. */
    fun openRenameDocs() {
        _state.update { it.copy(renameDocsOpen = true) }
    }

    fun closeRenameDocs() {
        _state.update { it.copy(renameDocsOpen = false) }
    }

    fun closeBatchRename() {
        _state.update { it.copy(batchRenameOpen = false, renameTexts = emptyMap()) }
    }

    /**
     * Renames the selection by pattern.
     *
     * The plan is worked out first and every step is applied only when the whole
     * plan is clean, so a clash cannot leave half the selection renamed.
     */
    fun applyBatchRename(pattern: String) {
        val current = _state.value
        val files = current.selectedFiles
        val folderId = current.folderId ?: return
        val plan = BatchRename.plan(
            files = files,
            pattern = pattern,
            textOf = { file -> current.renameTexts[file.id] },
        )
        val steps = plan.steps
        val patternProblem = plan.patternProblem
        if (patternProblem != null) {
            setMessage(Message.Problem(patternProblem))
            return
        }
        if (!BatchRename.canApply(steps)) {
            setMessage(Message.Words(R.string.msg_pattern_not_for_all))
            return
        }
        val changes = BatchRename.changes(steps)
        if (changes.isEmpty()) {
            _state.update { it.copy(batchRenameOpen = false) }
            setMessage(Message.Words(R.string.msg_nothing_would_change))
            return
        }
        trackedLaunch {
            runAction(R.string.op_rename) {
                val done = mutableListOf<LoggedEntry>()
                // A rename by pattern is a list of renames, so it can stop
                // halfway with some of them applied. That is exactly what the
                // journal is for.
                journaledWork(
                    operation = "Rename by pattern",
                    source = changes.size.toString() + " items",
                    destination = _state.value.currentName,
                    total = changes.size,
                ) {
                    changes.forEach { step ->
                        val renamed = engine.rename(step.file, step.newName)
                        // A pointer follows the file under its new name here too: a
                        // rename by pattern is still a rename.
                        collectionRepository?.followFile(
                            providerId = step.file.providerId,
                            fileId = step.file.id,
                            newFileId = renamed.id,
                            newName = renamed.name,
                        )
                        done += LoggedEntry(
                            fileId = renamed.id,
                            name = renamed.name,
                            originalParentId = step.file.parentId,
                            originalName = step.file.name,
                        )
                    }
                }
                record(LoggedOperationKind.RENAME, done)
                _state.update { it.copy(batchRenameOpen = false, selection = emptySet(), picked = emptyMap(), selectionMode = false) }
                loadNow(folderId)
                setMessage(Message.Count(R.plurals.msg_renamed_count, done.size))
            }
        }
    }

    /** Narrows the search results to one kind of file. */
    fun setSearchKind(kind: SearchKind) {
        _state.update { it.copy(searchKind = kind) }
    }

    /**
     * Compares the two selected text files.
     *
     * Exactly two text files, because comparing anything else would need a
     * decision this app should not make for the user: a folder, a picture, or
     * five files at once are refused with a sentence saying why.
     */
    fun compareSelection() {
        val files = _state.value.selectedFiles
        if (files.size != 2) {
            setMessage(Message.Words(R.string.msg_select_two_to_compare))
            return
        }
        if (files.any { it.isDirectory }) {
            setMessage(Message.Words(R.string.msg_compare_files_only))
            return
        }
        if (files.any { PreviewRules.kindFor(it.name) != com.engemaa.fileflow.core.model.PreviewKind.TEXT }) {
            setMessage(Message.Words(R.string.msg_compare_text_only))
            return
        }
        val first = files[0]
        val second = files[1]
        trackedLaunch {
            runAction(R.string.op_compare) {
                // The bytes, and whether there were more of them than the cap allows: a
                // comparison that reads half a file has to know it did.
                val read: suspend (StorageFile) -> Pair<ByteArray, Boolean> = { file ->
                    provider.openRead(file.id).use { input ->
                        val buffer = ByteArray(PreviewRules.MAX_COMPARE_BYTES)
                        var read = 0
                        while (read < buffer.size) {
                            val step = input.read(buffer, read, buffer.size - read)
                            if (step <= 0) break
                            read += step
                        }
                        val more = read == buffer.size && input.read() >= 0
                        (if (read == buffer.size) buffer else buffer.copyOf(read)) to more
                    }
                }
                val (firstBytes, firstCut) = read(first)
                val (secondBytes, secondCut) = read(second)

                // Decoding is a decision, not a shrug: text that is not UTF-8 is refused
                // with the reason rather than shown as a difference made of rubbish.
                val before = when (val decoded = TextBytes.decode(firstBytes)) {
                    is TextBytes.Decoded.Text -> decoded.text
                    is TextBytes.Decoded.Refused -> {
                        setMessage(BrowserWords.compareRefusal(first.name, decoded.reason))
                        return@runAction
                    }
                }
                val after = when (val decoded = TextBytes.decode(secondBytes)) {
                    is TextBytes.Decoded.Text -> decoded.text
                    is TextBytes.Decoded.Refused -> {
                        setMessage(BrowserWords.compareRefusal(second.name, decoded.reason))
                        return@runAction
                    }
                }

                val report = TextDiff.compare(before, after)
                val cut = listOfNotNull(
                    first.name.takeIf { firstCut },
                    second.name.takeIf { secondCut },
                )
                _state.update {
                    it.copy(
                        diff = DiffState(
                            firstName = first.name,
                            secondName = second.name,
                            lines = report.lines,
                            firstTotal = report.firstTotal,
                            secondTotal = report.secondTotal,
                            firstCompared = report.firstCompared,
                            secondCompared = report.secondCompared,
                            cutByBytes = cut,
                            byteCap = PreviewRules.MAX_COMPARE_BYTES,
                            firstText = before,
                            secondText = after,
                            firstFile = first,
                            secondFile = second,
                        ),
                    )
                }
            }
        }
    }

    /** Which lines the compare screen shows: all, the differences, or the matches. */
    fun setDiffFilter(filter: DiffFilter) {
        _state.update { current ->
            val diff = current.diff ?: return@update current
            current.copy(diff = diff.copy(filter = filter))
        }
    }

    /**
     * How strictly two lines are matched.
     *
     * The comparison is worked out again from the two texts that were read, so switching to
     * the loose rule can turn a block of "differences" that only differ in capitals into
     * matches, and the counts follow.
     */
    fun setDiffStrictness(strictness: DiffStrictness) {
        _state.update { current ->
            val diff = current.diff ?: return@update current
            val report = TextDiff.compare(diff.firstText, diff.secondText, strictness)
            current.copy(
                diff = diff.copy(
                    strictness = strictness,
                    lines = report.lines,
                    firstTotal = report.firstTotal,
                    secondTotal = report.secondTotal,
                    firstCompared = report.firstCompared,
                    secondCompared = report.secondCompared,
                ),
            )
        }
    }

    /** The smart replace: one piece of text for another, with the count said first. */
    fun openDiffReplace() {
        _state.update { current ->
            val diff = current.diff ?: return@update current
            current.copy(diff = diff.copy(replaceOpen = true))
        }
    }

    fun closeDiffReplace() {
        _state.update { current ->
            val diff = current.diff ?: return@update current
            current.copy(diff = diff.copy(replaceOpen = false))
        }
    }

    /**
     * Replaces one piece of text with another in both files, and says how many places moved.
     *
     * The count is worked out from the same texts the comparison used, with the same
     * strictness, so the number he is shown is the number that changes. Only the files that
     * hold the text are written, and the comparison is worked out again afterwards, so the
     * screen shows the result rather than what it used to be.
     */
    fun replaceInDiff(find: String, replace: String) {
        val diff = _state.value.diff ?: return
        if (find.isEmpty()) {
            setMessage(Message.Words(R.string.msg_type_replacement))
            return
        }
        val ignoreCase = diff.strictness == DiffStrictness.LOOSE
        val first = diff.firstFile
        val second = diff.secondFile
        val firstNew = TextReplace.replace(diff.firstText, find, replace, ignoreCase)
        val secondNew = TextReplace.replace(diff.secondText, find, replace, ignoreCase)
        val places = TextReplace.count(diff.firstText, find, ignoreCase) +
            TextReplace.count(diff.secondText, find, ignoreCase)
        if (places == 0) {
            setMessage(Message.Words(R.string.msg_text_in_neither))
            return
        }
        trackedLaunch {
            runAction(R.string.op_replace_compare) {
                var files = 0
                val journal = mutableListOf<LoggedEntry>()
                suspend fun write(file: StorageFile?, text: String, before: String, changed: Boolean) {
                    if (file == null || !changed) return
                    journaledWork(
                        operation = "Replace in the comparison",
                        source = file.name,
                        destination = _state.value.currentName,
                        total = 1,
                    ) {
                        provider.openWrite(
                            parentId = requireNotNull(file.parentId) {
                                "a file with no folder cannot be written back"
                            },
                            name = file.name,
                            mimeType = file.mimeType ?: "text/plain",
                        ).use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
                    }
                    // The text it held is kept with the entry, so undo puts the file back.
                    // A file too big to keep a copy of says so instead: an undo offered and
                    // then failing is worse than no undo.
                    val kept = if (before.length <= MAX_REPLACE_UNDO_CHARS) before else null
                    journal += LoggedEntry(
                        fileId = file.id,
                        name = file.name,
                        previousText = kept,
                        replacedPlaces = TextReplace.count(before, find, ignoreCase),
                    )
                    files++
                }
                write(first, firstNew, diff.firstText, firstNew != diff.firstText)
                write(second, secondNew, diff.secondText, secondNew != diff.secondText)
                val report = TextDiff.compare(firstNew, secondNew, diff.strictness)
                _state.update { current ->
                    val open = current.diff ?: return@update current
                    current.copy(
                        diff = open.copy(
                            lines = report.lines,
                            firstTotal = report.firstTotal,
                            secondTotal = report.secondTotal,
                            firstCompared = report.firstCompared,
                            secondCompared = report.secondCompared,
                            firstText = firstNew,
                            secondText = secondNew,
                            replaceOpen = false,
                        ),
                    )
                }
                record(LoggedOperationKind.REPLACE, journal)
                setMessage(BrowserWords.replacedIn(places, files))
            }
        }
    }

    /**
     * Opens one line of the comparison for editing.
     *
     * His sixth: the files can be changed from inside the comparison, one line at a time,
     * rather than walking back to the folder, opening the editor, and losing the comparison.
     * The line is taken from the file as it was read, so what he edits is what the panels
     * showed him.
     */
    fun openDiffLineEdit(fileIndex: Int, line: Int) {
        val diff = _state.value.diff ?: return
        val text = when (fileIndex) {
            0 -> diff.firstText
            1 -> diff.secondText
            else -> return
        }
        val lines = text.split("\n")
        if (line !in lines.indices) return
        _state.update { current ->
            val open = current.diff ?: return@update current
            current.copy(
                diff = open.copy(
                    editOpen = true,
                    editFileIndex = fileIndex,
                    editLine = line,
                    editText = lines[line],
                    editAddToAll = false,
                ),
            )
        }
    }

    /** What the line says while he is typing it. */
    fun setDiffEditText(text: String) {
        _state.update { current ->
            val open = current.diff ?: return@update current
            current.copy(diff = open.copy(editText = text))
        }
    }

    /** His add-to-all switch, turned on or off while the line is open. */
    fun setDiffEditAddToAll(on: Boolean) {
        _state.update { current ->
            val open = current.diff ?: return@update current
            current.copy(diff = open.copy(editAddToAll = on))
        }
    }

    fun closeDiffLineEdit() {
        _state.update { current ->
            val open = current.diff ?: return@update current
            current.copy(diff = open.copy(editOpen = false))
        }
    }

    /**
     * Writes the edited line back, and the comparison is worked out again.
     *
     * One line is replaced by its position in its own file, and with add-to-all on the same
     * line number in the other file gets the same words - which is what he asked for: what he
     * writes in one file goes down to all of them. Only the files whose text actually changed
     * are written, and the entry is the journaled replace, so undo puts both back.
     */
    fun saveDiffLineEdit() {
        val diff = _state.value.diff ?: return
        if (!diff.editOpen) return
        val first = diff.firstFile
        val second = diff.secondFile
        if (first == null || second == null) return
        val newText = diff.editText
        fun withLine(text: String): String {
            val lines = text.split("\n").toMutableList()
            if (diff.editLine !in lines.indices) return text
            lines[diff.editLine] = newText
            return lines.joinToString("\n")
        }
        val firstNew = if (diff.editFileIndex == 0 || diff.editAddToAll) withLine(diff.firstText) else diff.firstText
        val secondNew = if (diff.editFileIndex == 1 || diff.editAddToAll) withLine(diff.secondText) else diff.secondText
        if (firstNew == diff.firstText && secondNew == diff.secondText) {
            closeDiffLineEdit()
            return
        }
        trackedLaunch {
            runAction(R.string.op_edit_line) {
                val journal = mutableListOf<LoggedEntry>()
                suspend fun write(file: StorageFile, text: String, before: String) {
                    journaledWork(
                        operation = "Edit a line in the comparison",
                        source = file.name,
                        destination = _state.value.currentName,
                        total = 1,
                    ) {
                        provider.openWrite(
                            parentId = requireNotNull(file.parentId) {
                                "a file with no folder cannot be written back"
                            },
                            name = file.name,
                            mimeType = file.mimeType ?: "text/plain",
                        ).use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
                    }
                    journal += LoggedEntry(
                        fileId = file.id,
                        name = file.name,
                        previousText = if (before.length <= MAX_REPLACE_UNDO_CHARS) before else null,
                        replacedPlaces = 1,
                    )
                }
                if (firstNew != diff.firstText) write(first, firstNew, diff.firstText)
                if (secondNew != diff.secondText) write(second, secondNew, diff.secondText)
                val report = TextDiff.compare(firstNew, secondNew, diff.strictness)
                _state.update { current ->
                    val open = current.diff ?: return@update current
                    current.copy(
                        diff = open.copy(
                            lines = report.lines,
                            firstTotal = report.firstTotal,
                            secondTotal = report.secondTotal,
                            firstCompared = report.firstCompared,
                            secondCompared = report.secondCompared,
                            firstText = firstNew,
                            secondText = secondNew,
                            editOpen = false,
                        ),
                    )
                }
                record(LoggedOperationKind.REPLACE, journal)
                setMessage(
                    if (journal.size == 1) {
                        Message.Words(R.string.msg_changed_line_named, listOf(journal.first().name))
                    } else {
                        Message.Words(R.string.msg_changed_line_both)
                    },
                )
            }
        }
    }

    /** Opens the question about carrying one file's lines across so the two match. */
    fun openDiffMatch() {
        _state.update { current ->
            val diff = current.diff ?: return@update current
            current.copy(diff = diff.copy(matchOpen = true))
        }
    }

    fun closeDiffMatch() {
        _state.update { current ->
            val diff = current.diff ?: return@update current
            current.copy(diff = diff.copy(matchOpen = false))
        }
    }

    /**
     * Carries the differences across: one file's text is written into the other, so the two
     * end up the same.
     *
     * He asked for a button that does this, and it overwrites a whole file, so the question
     * names both files and which one keeps its text before anything is written.
     */
    fun matchDiff(keepFirst: Boolean) {
        val diff = _state.value.diff ?: return
        val source = if (keepFirst) diff.firstFile else diff.secondFile
        val target = if (keepFirst) diff.secondFile else diff.firstFile
        val text = if (keepFirst) diff.firstText else diff.secondText
        if (source == null || target == null) {
            setMessage(Message.Words(R.string.msg_file_not_writable))
            return
        }
        trackedLaunch {
            runAction(R.string.op_make_match) {
                provider.openWrite(
                    parentId = requireNotNull(target.parentId) {
                        "a file with no folder cannot be written back"
                    },
                    name = target.name,
                    mimeType = target.mimeType ?: "text/plain",
                ).use { out -> out.write(text.toByteArray(Charsets.UTF_8)) }
                val report = TextDiff.compare(text, text, diff.strictness)
                _state.update { current ->
                    val open = current.diff ?: return@update current
                    current.copy(
                        diff = open.copy(
                            lines = report.lines,
                            firstTotal = report.firstTotal,
                            secondTotal = report.secondTotal,
                            firstCompared = report.firstCompared,
                            secondCompared = report.secondCompared,
                            firstText = if (keepFirst) text else open.firstText,
                            secondText = if (keepFirst) open.secondText else text,
                            matchOpen = false,
                        ),
                    )
                }
                setMessage(target.name + " now holds what " + source.name + " holds")
            }
        }
    }

    /** Whether the compare screen lines the matches up or shows each file as it is. */
    fun setDiffLinedUp(linedUp: Boolean) {
        _state.update { current ->
            val diff = current.diff ?: return@update current
            current.copy(diff = diff.copy(linedUp = linedUp))
        }
    }

    /** Copies the lines the screen is showing, so they can be pasted anywhere. */
    fun copyDiff() {
        val diff = _state.value.diff ?: return
        val shown = diff.lines.filter { line ->
            when (diff.filter) {
                DiffFilter.ALL -> true
                DiffFilter.DIFFERENCES -> line.kind != DiffKind.SAME
                DiffFilter.SAME -> line.kind == DiffKind.SAME
            }
        }
        if (shown.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_to_copy))
            return
        }
        val text = shown.joinToString("\n") { line ->
            when (line.kind) {
                DiffKind.SAME -> "  " + line.text
                DiffKind.REMOVED -> "- " + line.text
                DiffKind.ADDED -> "+ " + line.text
            }
        }
        _events.tryEmit(BrowserEvent.CopyText(text))
        setMessage(Message.Count(R.plurals.msg_copied_lines, shown.size))
    }

    /**
     * Compares a set of files picked in the tools page: two of them, or more.
     *
     * Two is the case the screen was built for and keeps every tool on it. More than two
     * compares each of the others against the first, so the panels are the same shape and he
     * scrolls sideways instead of being shown an alignment he did not ask for.
     */
    fun openCompareFor(files: List<StorageFile>) {
        val textFiles = files.filter {
            !it.isDirectory &&
                PreviewRules.kindFor(it.name) == com.engemaa.fileflow.core.model.PreviewKind.TEXT
        }
        if (textFiles.size < 2) {
            setMessage(Message.Words(R.string.msg_pick_two_or_more))
            return
        }
        trackedLaunch {
            runAction(R.string.op_compare) {
                val read: suspend (StorageFile) -> String? = { file ->
                    runCatching {
                        provider.openRead(file.id).use { input ->
                            val buffer = ByteArray(PreviewRules.MAX_COMPARE_BYTES)
                            var read = 0
                            while (read < buffer.size) {
                                val step = input.read(buffer, read, buffer.size - read)
                                if (step <= 0) break
                                read += step
                            }
                            val bytes = if (read == buffer.size) buffer else buffer.copyOf(read)
                            (TextBytes.decode(bytes) as? TextBytes.Decoded.Text)?.text
                        }
                    }.getOrNull()
                }
                val texts = textFiles.map { it to read(it) }
                val unreadable = texts.firstOrNull { it.second == null }
                if (unreadable != null) {
                    setMessage(
                        Message.Words(R.string.msg_compare_not_utf8, listOf(unreadable.first.name)),
                    )
                    return@runAction
                }
                val first = textFiles.first()
                val firstText = texts.first().second.orEmpty()
                val report = TextDiff.compare(firstText, firstText)
                val others = texts.drop(1).map { (file, text) ->
                    DiffPanel(
                        name = file.name,
                        lines = TextDiff.compare(firstText, text.orEmpty()).lines,
                        text = text.orEmpty(),
                        file = file,
                    )
                }
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(fullTool = null, comparePicked = emptySet()),
                        diff = DiffState(
                            firstName = first.name,
                            secondName = others.firstOrNull()?.name ?: "",
                            lines = report.lines,
                            firstTotal = report.firstTotal,
                            secondTotal = report.secondTotal,
                            firstCompared = report.firstCompared,
                            secondCompared = report.secondCompared,
                            firstText = firstText,
                            secondText = others.firstOrNull()?.text.orEmpty(),
                            firstFile = first,
                            secondFile = others.firstOrNull()?.file,
                            others = if (others.size > 1) others else emptyList(),
                        ),
                    )
                }
            }
        }
    }

    /** Ticks or unticks a file in the compare tool's picker. */
    fun toggleComparePick(file: StorageFile) {
        _state.update { current ->
            val tools = current.tools ?: return@update current
            val picked = tools.comparePicked
            current.copy(
                tools = tools.copy(
                    comparePicked = if (file.id in picked) picked - file.id else picked + file.id,
                ),
            )
        }
    }

    fun dismissDiff() {
        _state.update { it.copy(diff = null) }
    }

    /**
     * Puts the item's path on the clipboard.
     *
     * The path is built from the breadcrumbs the user is looking at, not from a
     * provider id, because a document id is meaningless outside the app while a
     * folder path is something a person can type somewhere else.
     */
    fun copyPath(file: StorageFile) {
        val path = (_state.value.crumbs.map { it.name } + file.name).joinToString(" / ")
        _events.tryEmit(BrowserEvent.CopyPath(path))
    }

    fun openTools() {
        _state.update { it.copy(tools = ToolsState()) }
    }

    fun closeTools() {
        _state.update { it.copy(tools = null) }
    }

    /** SHA-256 for the selection, or for every file in the folder when nothing is selected. */
    fun runChecksums() {
        val current = _state.value
        val files = current.selectedFiles.ifEmpty { current.items.filter { !it.isDirectory } }
        if (files.isEmpty()) {
            _state.update { it.copy(tools = it.tools?.copy(lines = listOf("There is no file here."))) }
            return
        }
        trackedLaunch {
            _state.update { it.copy(tools = it.tools?.copy(running = "Checksums", error = null)) }
            try {
                val lines = fileTools.checksums(files).map { it.file.name + "  " + it.sha256 }
                _state.update { it.copy(tools = it.tools?.copy(running = null, lines = lines)) }
            } catch (error: Exception) {
                _state.update {
                    it.copy(tools = it.tools?.copy(running = null, error = errorWords.forError(error)))
                }
            }
        }
    }

    /** The fingerprint of one file he picked, rather than of everything in the folder. */
    /** What he types into the search by fingerprint. */
    fun setHashQuery(query: String) {
        _state.update { it.copy(tools = it.tools?.copy(hashQuery = query)) }
    }

    /**
     * Finds the files in this folder whose fingerprint starts with what he typed.
     *
     * A fingerprint search means hashing every file until one matches, which is slow on a
     * folder of big files, so it says how many it looked at and stops at a cap instead of
     * running until the phone gives up. Both lengths are matched: what he pasted may be a
     * SHA-1 from somewhere or a SHA-256 from here.
     */
    fun searchByHash() = searchByHash(wholeDevice = false)

    /**
     * Looks for a fingerprint, nearby first and the whole device only when he says so.
     *
     * He asked for this: the search used to look at the files sitting in this one folder,
     * which is neither "nearby" nor "everywhere", and it never said that it had stopped
     * there. Now the first search goes under the folder he is standing in, and if nothing
     * matches it asks whether to search the whole device instead of deciding for him.
     */
    fun searchByHash(wholeDevice: Boolean) {
        val state = _state.value
        val tools = state.tools ?: return
        val query = tools.hashQuery.replace(" ", "").replace(":", "").lowercase()
        val folderId = state.folderId ?: return
        if (query.isEmpty()) {
            setMessage(Message.Words(R.string.msg_type_fingerprint))
            return
        }
        runHashSearch(wholeDevice = wholeDevice, query = query, folderId = folderId, carryOn = false)
    }

    /**
     * Carries on with the fingerprint search that stopped at its allowance.
     *
     * He reported the search stopping at a number and never moving again. The allowance is why
     * it stopped, and this is the way on: it steps over the files the last run already read and
     * hashes the next lot, adding what it finds to what it already found.
     */
    fun carryOnHashSearch() {
        val search = _state.value.hashSearch ?: return
        if (search.running || !search.stoppedShort) return
        val folderId = _state.value.folderId ?: return
        runHashSearch(
            wholeDevice = search.wholeDevice,
            query = search.query,
            folderId = folderId,
            carryOn = true,
        )
    }

    private fun runHashSearch(
        wholeDevice: Boolean,
        query: String,
        folderId: String,
        carryOn: Boolean,
    ) {
        val before = if (carryOn) _state.value.hashSearch else null
        val allowance = when {
            before == null -> if (wholeDevice) WHOLE_DEVICE_HASHES else NEARBY_HASHES
            // Each "carry on" doubles the allowance: a phone with more files than the last
            // round covered takes one more tap, not a new search.
            else -> before.allowance * 2
        }
        // The search runs on its own job rather than the operation job: every other action in
        // the app cancels the operation job, and a background search that any tap ends is the
        // halt he saw.
        hashJob?.cancel()
        // The other way round from a scan starting: one search at a time on the screen.
        searchJob?.cancel()
        hashJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    searching = false,
                    searchScanned = 0,
                    tools = it.tools?.copy(hashOfferWhole = false),
                    hashSearch = HashSearch(
                        query = query,
                        wholeDevice = wholeDevice,
                        hashed = before?.hashed ?: 0,
                        running = true,
                        found = before?.found ?: 0,
                        allowance = allowance,
                        matches = before?.matches ?: emptyList(),
                    ),
                )
            }
            try {
                val root = if (wholeDevice) fileTools.storageRootOf(folderId) else folderId
                val scan = fileTools.findByFingerprint(
                    rootId = root,
                    query = query,
                    maxEntries = if (wholeDevice) 200_000 else 20_000,
                    maxHashed = allowance,
                    alreadyHashed = before?.hashed ?: 0,
                    onHashed = { hashed ->
                        _state.update { current ->
                            current.copy(hashSearch = current.hashSearch?.copy(hashed = hashed))
                        }
                    },
                )
                val matches = (before?.matches ?: emptyList())
                    .plus(scan.files)
                    .distinctBy { it.providerId + "\u0000" + it.id }
                val total = (before?.hashed ?: 0) + scan.hashed
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(
                            hashMatches = matches,
                            hashScanned = total,
                            hashWhole = wholeDevice,
                            // Nothing nearby is the moment to ask, not to keep hashing.
                            hashOfferWhole = !wholeDevice && matches.isEmpty(),
                        ),
                        // It stays, finished and openable, until he opens it or closes the bar.
                        hashSearch = it.hashSearch?.copy(
                            hashed = total,
                            running = false,
                            found = matches.size,
                            stoppedShort = scan.truncated,
                            matches = matches,
                        ),
                    )
                }
                setMessage(
                    when {
                        matches.isNotEmpty() -> Message.Words(
                            R.string.msg_fingerprint_found,
                            listOf(matches.size, total),
                        )
                        wholeDevice -> Message.Words(R.string.msg_fingerprint_none_device)
                        else -> Message.Words(R.string.msg_fingerprint_none_near)
                    },
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        // A search that failed is not a search that found nothing, so the bar
                        // goes and the error says what happened instead.
                        hashSearch = null,
                        tools = it.tools?.copy(error = errorWords.forError(error)),
                    )
                }
            }
        }
    }

    /** Closes the fingerprint bar, after the result has been opened or instead of it. */
    fun dismissHashSearch() {
        _state.update { it.copy(hashSearch = null) }
    }

    /** He said no to the wide search, so the question goes away and nothing is hashed. */
    fun dismissHashOffer() {
        _state.update { it.copy(tools = it.tools?.copy(hashOfferWhole = false)) }
    }

    fun runChecksumFor(file: StorageFile) {
        trackedLaunch {
            _state.update {
                it.copy(
                    tools = it.tools?.copy(
                        running = "Fingerprint",
                        error = null,
                        checksumFile = file,
                        checksum = null,
                    ),
                )
            }
            try {
                val digest = fileTools.sha256(file.id)
                val shorter = runCatching { fileTools.sha1(file.id) }.getOrNull()
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(
                            running = null,
                            checksumFile = file,
                            checksum = digest,
                            checksumSha1 = shorter,
                        ),
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(
                            running = null,
                            error = errorWords.forError(error),
                        ),
                    )
                }
            }
        }
    }

    /** Whether the empty-folder scan looks only at what is directly in this folder. */
    fun setEmptyFolderScope(scope: EmptyFolderScope) {
        _state.update { it.copy(tools = it.tools?.copy(scope = scope)) }
    }

    /** The size the largest-files tool works from. */
    fun setLargestMinBytes(bytes: Long) {
        _state.update { it.copy(tools = it.tools?.copy(minBytes = bytes.coerceAtLeast(0L))) }
    }

    /** Ticks or unticks one empty folder, so only the ones he picks are deleted. */
    fun toggleEmptyFolder(id: String) {
        _state.update { state ->
            val tools = state.tools
            if (tools == null) {
                state
            } else {
                val chosen = if (id in tools.emptyChosen) {
                    tools.emptyChosen - id
                } else {
                    tools.emptyChosen + id
                }
                state.copy(tools = tools.copy(emptyChosen = chosen))
            }
        }
    }

    /** Ticks every empty folder the scan found, or clears them all. */
    fun chooseAllEmptyFolders(chosen: Boolean) {
        _state.update { state ->
            val tools = state.tools
            if (tools == null) {
                state
            } else {
                state.copy(
                    tools = tools.copy(
                        emptyChosen = if (chosen) {
                            tools.emptyFolders.map { it.file.id }.toSet()
                        } else {
                            emptySet()
                        },
                    ),
                )
            }
        }
    }

    /** Deletes the empty folders he ticked, and leaves the rest alone. */
    fun deleteChosenEmptyFolders() {
        val tools = _state.value.tools ?: return
        val chosen = tools.emptyFolders.filter { it.file.id in tools.emptyChosen }
        if (chosen.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_ticked_deleted))
            return
        }
        _state.update {
            it.copy(
                tools = it.tools?.copy(
                    emptyFolders = it.tools.emptyFolders.filterNot { folder ->
                        folder.file.id in tools.emptyChosen
                    },
                    emptyChosen = emptySet(),
                ),
            )
        }
        delete(chosen.map { it.file })
    }

    /** Finds files with nothing in them, with the same where-to-look choice the folders use. */
    fun runEmptyFileScan() {
        val folderId = _state.value.folderId ?: return
        trackedLaunch {
            _state.update { it.copy(tools = it.tools?.copy(running = "Empty files", error = null)) }
            try {
                val scan = fileTools.emptyFiles(
                    folderId,
                    descendants = (_state.value.tools?.scope ?: EmptyFolderScope.EVERYTHING) ==
                        EmptyFolderScope.EVERYTHING,
                )
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(
                            running = null,
                            lines = emptyList(),
                            emptyFileCount = scan.files.size,
                            emptyFilesStoppedEarly = scan.truncated,
                            emptyFiles = scan.files,
                            emptyFileChosen = emptySet(),
                        ),
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(tools = it.tools?.copy(running = null, error = errorWords.forError(error)))
                }
            }
        }
    }

    /** Ticks or unticks one of the empty files. */
    fun toggleEmptyFile(id: String) {
        _state.update { state ->
            val tools = state.tools ?: return@update state
            val chosen = if (id in tools.emptyFileChosen) tools.emptyFileChosen - id else tools.emptyFileChosen + id
            state.copy(tools = tools.copy(emptyFileChosen = chosen))
        }
    }

    /** Ticks every empty file the scan found, or clears them all. */
    fun chooseAllEmptyFiles(chosen: Boolean) {
        _state.update { state ->
            val tools = state.tools ?: return@update state
            state.copy(
                tools = tools.copy(
                    emptyFileChosen = if (chosen) tools.emptyFiles.map { it.file.id }.toSet() else emptySet(),
                ),
            )
        }
    }

    /** Deletes the empty files he ticked, and leaves the rest alone. */
    fun deleteChosenEmptyFiles() {
        val tools = _state.value.tools ?: return
        val chosenIds = tools.emptyFileChosen
        if (chosenIds.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_ticked_deleted))
            return
        }
        val chosen = tools.emptyFiles.filter { it.file.id in chosenIds }
        _state.update {
            it.copy(
                tools = it.tools?.copy(
                    emptyFiles = it.tools.emptyFiles.filterNot { file -> file.file.id in chosenIds },
                    emptyFileChosen = emptySet(),
                ),
            )
        }
        delete(chosen.map { it.file })
    }

    /** Opens one of the empty folders in the browser, leaving the tools where they are. */
    fun openEmptyFolder(folder: StorageFile) {
        openFolderById(folder.id, folder.name)
    }

    /** Opens one tool as a page of its own, where there is room for its result. */
    /** Puts the fingerprint on the clipboard, so it can be pasted where it is being compared. */
    fun copyChecksum() {
        val digest = _state.value.tools?.checksum ?: return
        _events.tryEmit(BrowserEvent.CopyText(digest))
    }

    /** The shorter fingerprint, copied the same way. */
    fun copyChecksumSha1() {
        val digest = _state.value.tools?.checksumSha1 ?: return
        _events.tryEmit(BrowserEvent.CopyText(digest))
    }

    fun openToolFull(tool: BrowserTool) {
        _state.update { it.copy(tools = (it.tools ?: ToolsState()).copy(fullTool = tool)) }
    }

    fun closeToolFull() {
        _state.update { it.copy(tools = it.tools?.copy(fullTool = null)) }
    }

    /** Finds folders with nothing in them under the folder being browsed. */
    fun runEmptyFolderScan() {
        val folderId = _state.value.folderId ?: return
        trackedLaunch {
            _state.update { it.copy(tools = it.tools?.copy(running = "Empty folders", error = null)) }
            try {
                val here = _state.value.crumbs
                val scan = fileTools.emptyFolders(
                    folderId,
                    descendants = (_state.value.tools?.scope ?: EmptyFolderScope.EVERYTHING) ==
                        EmptyFolderScope.EVERYTHING,
                )
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(
                            running = null,
                            lines = emptyList(),
                            emptyFolderCount = scan.folders.size,
                            emptyFoldersStoppedEarly = scan.truncated,
                            emptyFolderRoot = here,
                            emptyFolders = scan.folders,
                        ),
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(tools = it.tools?.copy(running = null, error = errorWords.forError(error)))
                }
            }
        }
    }

    /** The biggest files in the folder being browsed. */
    fun runLargestFileScan() = scanLargest(deep = false)

    /**
     * The biggest files anywhere under the folder being browsed.
     *
     * The other half of his item: the ordinary scan answers "what is big here", and this one
     * goes into every folder under it and says, per file, which folders it had to walk to
     * reach it.
     */
    fun runLargestFullScan() = scanLargest(deep = true)

    private fun scanLargest(deep: Boolean) {
        val folderId = _state.value.folderId ?: return
        trackedLaunch {
            _state.update {
                it.copy(tools = it.tools?.copy(running = if (deep) "Full scan" else "Largest files", error = null))
            }
            try {
                val scan = fileTools.largestFiles(
                    folderId,
                    minBytes = _state.value.tools?.minBytes ?: 0L,
                    descendants = deep,
                )
                val largest = scan.files.map { found ->
                    LargestFileView(
                        id = found.file.id,
                        name = found.file.name,
                        bytes = found.file.size ?: 0L,
                        trail = found.trail,
                        parentId = found.file.parentId,
                        providerId = found.file.providerId,
                    )
                }
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(
                            running = null,
                            lines = emptyList(),
                            largest = largest,
                            largestEntriesSeen = scan.entriesSeen,
                            largestStoppedEarly = scan.truncated,
                            largestDeep = deep,
                            largestChosen = emptySet(),
                        ),
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(tools = it.tools?.copy(running = null, error = errorWords.forError(error)))
                }
            }
        }
    }

    /** Ticks or unticks one of the large files, so only the ones he picks are deleted. */
    fun toggleLargestFile(id: String) {
        _state.update { state ->
            val tools = state.tools ?: return@update state
            val chosen = if (id in tools.largestChosen) tools.largestChosen - id else tools.largestChosen + id
            state.copy(tools = tools.copy(largestChosen = chosen))
        }
    }

    /** Ticks every large file the scan found, or clears them all. */
    fun chooseAllLargest(chosen: Boolean) {
        _state.update { state ->
            val tools = state.tools ?: return@update state
            state.copy(
                tools = tools.copy(
                    largestChosen = if (chosen) tools.largest.map { it.id }.toSet() else emptySet(),
                ),
            )
        }
    }

    /**
     * Deletes the large files he ticked.
     *
     * The same delete as anywhere else, so the bin and the history's five-minute hold apply
     * to it: a file picked off a list of big files is a file he may well want back.
     */
    fun deleteChosenLargest() {
        val tools = _state.value.tools ?: return
        val chosenIds = tools.largestChosen
        if (chosenIds.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_ticked_deleted))
            return
        }
        val files = tools.largest.filter { it.id in chosenIds }
        _state.update {
            it.copy(
                tools = it.tools?.copy(
                    largest = it.tools.largest.filterNot { row -> row.id in chosenIds },
                    largestChosen = emptySet(),
                ),
            )
        }
        // Found by a scan, not by a listing: the folder it was found in is the one to delete
        // from, and that is the folder he is standing in when the scan was shallow. A deep
        // scan found files further down, so each one is deleted by the file the scan kept.
        val here = _state.value.folderId
        val found = files.map { row ->
            StorageFile(
                id = row.id,
                name = row.name,
                parentId = row.parentId ?: here,
                isDirectory = false,
                size = row.bytes,
                modifiedAt = null,
                mimeType = null,
                providerId = row.providerId,
            )
        }
        delete(found)
    }

    /** Opens the folder one of the large files sits in, so he can see it in place. */
    fun openLargestFile(file: StorageFile) {
        val parent = file.parentId ?: _state.value.folderId ?: return
        openFolderById(parent, file.name)
    }

    /** Finds files that hold the same bytes under the folder being browsed. */
    fun runDuplicateScan() {
        val folderId = _state.value.folderId ?: return
        trackedLaunch {
            _state.update { it.copy(tools = it.tools?.copy(running = "Duplicates", error = null)) }
            try {
                val scan = fileTools.duplicates(folderId)
                val duplicates = scan.groups.map { group ->
                    DuplicateGroupView(
                        name = group.files.first().name,
                        copies = group.files.size,
                        bytes = group.size,
                    )
                }
                _state.update {
                    it.copy(
                        tools = it.tools?.copy(
                            running = null,
                            lines = emptyList(),
                            duplicates = duplicates,
                            duplicateWastedBytes = scan.wastedBytes,
                        ),
                    )
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(tools = it.tools?.copy(running = null, error = errorWords.forError(error)))
                }
            }
        }
    }

    /** Shows how much space each folder here takes, largest first. */
    fun runStorageScan() = scanSpace(deep = false, root = null)

    /**
     * The same numbers for every folder under this one.
     *
     * His full scan: the folder eating the room is often not the one he is standing in, and
     * this is what finds it. Each row keeps the way down, so he can see where it is before
     * opening anything.
     */
    fun runSpaceFullScan() = scanSpace(deep = true, root = null)

    /**
     * Packs each ticked folder into an archive beside it.
     *
     * His other half of "delete or compress them". One archive per folder, written next to
     * the folder it came from and named after it, so the result is a zip he can move or send
     * rather than a folder that takes the room. The contents are not wrapped in another
     * folder named after the archive: the folder being packed already is that folder, and
     * wrapping it again would open as Movies/Movies.
     */
    fun compressChosenSpace() {
        val tools = _state.value.tools ?: return
        val chosenIds = tools.spaceChosen
        if (chosenIds.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_ticked_compressed))
            return
        }
        val chosen = tools.space.filter { it.id != null && it.id in chosenIds }
        trackedLaunch {
            runAction(R.string.op_compress) {
                val made = mutableListOf<String>()
                chosen.forEach { row ->
                    val id = row.id ?: return@forEach
                    val parentId = row.parentId ?: _state.value.folderId ?: return@forEach
                    val folder = StorageFile(
                        id = id,
                        name = row.name,
                        parentId = parentId,
                        isDirectory = true,
                        size = null,
                        modifiedAt = null,
                        mimeType = null,
                        providerId = row.providerId,
                    )
                    val sources = archiveBridge.sources(listOf(folder))
                    if (sources.isEmpty()) return@forEach
                    val taken = provider.namesIn(parentId)
                    val targetName = FileNames.uniqueName(ArchiveType.ZIP.fileNameFor(row.name), taken)
                    writeArchive(ArchiveType.ZIP, parentId, targetName, sources)
                    made += targetName
                }
                setMessage(
                    when (made.size) {
                        0 -> Message.Words(R.string.msg_nothing_compressed)
                        1 -> Message.Words(R.string.msg_compressed_named, listOf(made.first()))
                        else -> Message.Count(R.plurals.msg_folders_compressed, made.size)
                    },
                )
                _state.update { it.copy(tools = it.tools?.copy(spaceChosen = emptySet())) }
            }
        }
    }

    /**
     * Opens one folder from the space list, and measures what is inside it.
     *
     * Drilling down rather than walking there: the screen keeps its place, and the numbers
     * inside replace the numbers outside, which is what makes a big folder a place to keep
     * looking rather than one line in a list.
     */
    fun drillSpace(folder: StorageFile) = scanSpace(deep = false, root = folder)

    /** Back up to the folder he was standing in, measured again. */
    fun climbSpace() = scanSpace(deep = false, root = null)

    private fun scanSpace(deep: Boolean, root: StorageFile?) {
        val folderId = root?.id ?: _state.value.folderId ?: return
        trackedLaunch {
            _state.update {
                it.copy(tools = it.tools?.copy(running = if (deep) "Full scan" else "Space", error = null))
            }
            try {
                if (deep) {
                    val scan = fileTools.fullSpaceScan(folderId)
                    val space = scan.folders.map { size ->
                        FolderSpace(
                            name = size.folder.name,
                            bytes = size.bytes,
                            files = size.files,
                            id = size.folder.id,
                            parentId = size.folder.parentId,
                            providerId = size.folder.providerId,
                            trail = size.trail,
                        )
                    }
                    val treemap = scan.folders.take(12).map { it.folder.name to it.bytes }
                    _state.update {
                        it.copy(
                            tools = it.tools?.copy(
                                running = null,
                                lines = emptyList(),
                                space = space,
                                spaceTotalBytes = scan.totalBytes,
                                spaceStoppedEarly = scan.truncated,
                                spaceDeep = true,
                                spaceRoot = null,
                                spaceChosen = emptySet(),
                                treemap = treemap,
                            ),
                        )
                    }
                } else {
                    val scan = fileTools.folderSizes(folderId)
                    val space = scan.folders.map { size ->
                        FolderSpace(
                            name = size.folder.name,
                            bytes = size.bytes,
                            files = size.files,
                            id = size.folder.id,
                            parentId = size.folder.parentId,
                            providerId = size.folder.providerId,
                        )
                    }
                    // The same numbers as a picture: a treemap is what makes a
                    // folder that is most of the space obvious at a glance.
                    val treemap = scan.folders.map { it.folder.name to it.bytes }
                    _state.update {
                        it.copy(
                            tools = it.tools?.copy(
                                running = null,
                                lines = emptyList(),
                                space = space,
                                spaceTotalBytes = scan.totalBytes,
                                spaceStoppedEarly = scan.truncated,
                                spaceDeep = false,
                                spaceRoot = root,
                                spaceChosen = emptySet(),
                                treemap = treemap,
                            ),
                        )
                    }
                }
            } catch (error: Exception) {
                _state.update {
                    it.copy(tools = it.tools?.copy(running = null, error = errorWords.forError(error)))
                }
            }
        }
    }

    /** Ticks or unticks one folder in the space list. */
    fun toggleSpace(id: String) {
        _state.update { state ->
            val tools = state.tools ?: return@update state
            val chosen = if (id in tools.spaceChosen) tools.spaceChosen - id else tools.spaceChosen + id
            state.copy(tools = tools.copy(spaceChosen = chosen))
        }
    }

    /** Ticks every folder the space list is showing, or clears them all. */
    fun chooseAllSpace(chosen: Boolean) {
        _state.update { state ->
            val tools = state.tools ?: return@update state
            state.copy(
                tools = tools.copy(
                    spaceChosen = if (chosen) tools.space.mapNotNull { it.id }.toSet() else emptySet(),
                ),
            )
        }
    }

    /** Deletes the folders he ticked in the space list, through the ordinary delete. */
    fun deleteChosenSpace() {
        val tools = _state.value.tools ?: return
        val chosenIds = tools.spaceChosen
        if (chosenIds.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_ticked_deleted))
            return
        }
        val chosen = tools.space.filter { it.id != null && it.id in chosenIds }
        _state.update {
            it.copy(
                tools = it.tools?.copy(
                    space = it.tools.space.filterNot { row -> row.id != null && row.id in chosenIds },
                    spaceChosen = emptySet(),
                ),
            )
        }
        val here = _state.value.folderId
        delete(
            chosen.map { row ->
                StorageFile(
                    id = row.id.orEmpty(),
                    name = row.name,
                    parentId = row.parentId ?: here,
                    isDirectory = true,
                    size = null,
                    modifiedAt = null,
                    mimeType = null,
                    providerId = row.providerId,
                )
            },
        )
    }

    /** Deletes the folders the last empty-folder scan found. */
    fun deleteEmptyFolders() {
        val folders = _state.value.tools?.emptyFolders ?: return
        if (folders.isEmpty()) return
        _state.update { it.copy(tools = null) }
        delete(folders.map { it.file })
    }

    fun dismissMessage() {
        _state.update { it.copy(message = null, messageVerdict = null, startNotice = null) }
    }

    fun dismissError() {
        _state.update { it.copy(errorMessage = null, errorKind = null) }
    }

    private fun setClipboard(files: List<StorageFile>, mode: ClipboardMode) {
        if (files.isEmpty()) return
        _state.update {
            it.copy(
                clipboard = Clipboard(files, mode),
                selection = emptySet(), picked = emptyMap(),
                selectionMode = false,
                message = when (mode) {
                    ClipboardMode.COPY -> Message.Count(R.plurals.msg_copied_items, files.size)
                    ClipboardMode.MOVE -> Message.Count(R.plurals.msg_cut_items, files.size)
                },
            )
        }
    }

    private fun load(folderId: String) {
        // The folder he asked for last. A read that comes back for an earlier one is dropped:
        // the list must show where he is, not where he was a moment ago.
        askedFolderId = folderId
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                loadNow(folderId)
            } catch (error: Exception) {
                _state.update {
                    it.copy(isLoading = false, errorMessage = errorWords.forError(error))
                }
            }
        }
    }

    private suspend fun loadNow(folderId: String) {
        rememberPosition()
        val capabilities = provider.capabilities(folderId)
        val manualOrder = manualOrderRepository?.order(provider.providerId, folderId) ?: emptyList()
        // What the folder held last time is shown at once, labelled with when it was
        // read, so a slow server costs a notice instead of a blank screen.
        val kept = listingCache?.read(provider.providerId, folderId)
        if (kept != null) {
            _state.update { state ->
                // He may have opened another folder while this read was on its way. A late
                // answer must not put the folder he left back on the screen, which is what
                // made a quick walk down two folders land on the wrong one.
                if (askedFolderId != folderId) return@update state
                state.copy(
                    folderId = folderId,
                    items = visibleFiles(kept.files, state.showHidden),
                    capabilities = capabilities,
                    manualOrder = manualOrder,
                    isLoading = false,
                    listingReadAt = kept.readAt,
                    listingFromCache = true,
                    errorMessage = null,
                    selection = state.selection.filter { id ->
                        kept.files.any { item -> item.id == id }
                    }.toSet(),
                )
            }
        }
        // A folder with thousands of files is read in pieces, and the screen shows
        // each piece as it arrives: waiting for the last entry would leave him
        // looking at a spinner that says nothing about how long it will be.
        var collected = emptyList<StorageFile>()
        val readAt = System.currentTimeMillis()
        try {
            provider.listInBatches(folderId) { batch, last ->
                if (batch.isNotEmpty()) collected = collected + batch
                val shown = collected
                _state.update { state ->
                    // A batch for a folder he has already left is dropped, the same as the
                    // cached read above: two folders opened in a row must not paint the
                    // first one's rows over the second.
                    if (askedFolderId != folderId) return@update state
                    state.copy(
                        folderId = folderId,
                        items = visibleFiles(shown, state.showHidden),
                        capabilities = capabilities,
                        manualOrder = manualOrder,
                        isLoading = !last,
                        listingReadAt = null,
                        listingFromCache = false,
                        listingReadFailed = false,
                        errorMessage = null,
                        selection = state.selection.filter { id ->
                            shown.any { item -> item.id == id }
                        }.toSet(),
                    )
                }
                if (last) {
                    countFolders(shown)
                    listingCache?.write(provider.providerId, folderId, shown)
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // A folder that cannot be read now is not the same as a folder that is
            // empty: when a snapshot is on screen it stays, saying it is one.
            val snapshot = _state.value
            if (snapshot.listingFromCache && snapshot.items.isNotEmpty()) {
                _state.update {
                    it.copy(isLoading = false, errorMessage = null, listingReadFailed = true)
                }
                setMessage(errorWords.forError(error))
            } else {
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = errorWords.forError(error),
                        errorKind = (error as? StorageException)?.kind,
                    )
                }
            }
        }
    }

    /**
     * Counts the folders directly inside each folder in the list.
     *
     * It runs after the list is on screen and fills in as it goes, because a
     * folder count is a second read of every subfolder and making the list wait
     * for it would make every folder open slower for a detail. A count that
     * belongs to a folder he has already left is dropped: the list has moved on.
     */
    private fun countFolders(items: List<StorageFile>) {
        countJob?.cancel()
        val folders = items.filter { it.isDirectory }
        _state.update { it.copy(folderCounts = emptyMap()) }
        if (folders.isEmpty()) return
        // A count per folder is a listing per folder. On a server that is a round
        // trip each, so a folder holding hundreds of subfolders would ask the
        // server hundreds of questions to put a small number under each name.
        val worthCounting = folders.take(COUNT_LIMIT)
        countJob = viewModelScope.launch {
            worthCounting.forEach { folder ->
                val tally = try {
                    val inside = provider.list(folder.id)
                    FolderTally(
                        folders = inside.count { it.isDirectory },
                        files = inside.count { !it.isDirectory },
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    return@forEach
                }
                _state.update { state ->
                    if (state.items.none { it.id == folder.id }) {
                        state
                    } else {
                        state.copy(folderCounts = state.folderCounts + (folder.id to tally))
                    }
                }
            }
        }
    }

    /** A line for the screen, from whoever is driving the provider from outside. */
    fun showMessage(text: String) {
        setMessage(text)
    }

    private fun setMessage(message: Message) {
        _state.update { it.copy(message = message) }
    }

    /** Text that was worded elsewhere: a report's summary, or a failure already said. */
    private fun setMessage(text: String) {
        setMessage(Message.Said(text))
    }

    /** Runs one long action, replacing any earlier one. */
    /** Adds one finished operation to the history, when a history is configured. */
    /**
     * Keeps one operation in the saved part of history, or lets it go again.
     *
     * His "زرار save عشان لو يوزر حابب يحفظ عملية معينة دائما": a saved row is not a copy, it
     * is the same row marked, so undo still works on it and it still says what it did.
     */
    /**
     * Puts rows out of sight, or brings them back.
     *
     * His "pick more than one history entry and hide them". A hidden row is not deleted: it
     * keeps what it did, undo still works on it, and it is listed again the moment it comes
     * back. Deleting is the separate choice beside it, which is why both are offered.
     */
    fun setHistoryHidden(ids: Set<String>, hidden: Boolean) {
        val repository = historyRepository ?: return
        if (ids.isEmpty()) return
        repository.all().filter { it.id in ids }.forEach { row ->
            repository.record(row.copy(hidden = hidden))
        }
        _state.update { it.copy(history = repository.all()) }
        setMessage(
            Message.Words(if (hidden) R.string.msg_history_hidden else R.string.msg_history_shown),
        )
    }

    fun setHistorySaved(operation: LoggedOperation, saved: Boolean) {
        val repository = historyRepository ?: return
        repository.record(operation.copy(saved = saved))
        _state.update { it.copy(history = repository.all()) }
        setMessage(
                if (saved) {
                    Message.Words(R.string.msg_saved_history)
                } else {
                    Message.Words(R.string.msg_no_longer_saved)
                },
            )
    }

    /**
     * Keeps an index built, or an index thrown away, in the history.
     *
     * He asked for it there: an index is work the app did for him, and the history is where
     * he looks for what the app did. The row names the group and says how many items the
     * build took, and nothing in it can be undone, because no file moved.
     */
    fun recordIndex(kind: LoggedOperationKind, groupName: String) {
        val repository = historyRepository ?: return
        repository.record(
            LoggedOperation(
                id = java.util.UUID.randomUUID().toString(),
                kind = kind,
                atMillis = System.currentTimeMillis(),
                entries = listOf(LoggedEntry(name = groupName)),
            ),
        )
        _state.update { it.copy(history = repository.all()) }
    }

    private fun record(
        kind: LoggedOperationKind,
        entries: List<LoggedEntry>,
        destinationParentId: String? = null,
        destinationName: String? = null,
        madeFolder: Boolean = false,
        heldUntil: Long? = null,
        /** The folder the items were in, so the row can say where they came from. */
        fromFolderPath: String? = null,
        /** The folder they ended up in, so the row can say where they went. */
        toFolderPath: String? = null,
    ) {
        val repository = historyRepository ?: return
        if (entries.isEmpty()) return
        // The row keeps the readable paths now, not the ids: a history row has to still say
        // where a file was after the file has gone.
        fun join(folder: String?, name: String?): String? {
            if (folder == null || name == null) return null
            return if (folder.isEmpty()) name else folder + "/" + name
        }
        val placed = entries.map { entry ->
            entry.copy(
                fromPath = entry.fromPath ?: join(fromFolderPath, entry.originalName ?: entry.name),
                toPath = entry.toPath ?: join(toFolderPath, entry.name),
            )
        }
        repository.record(
            LoggedOperation(
                id = kind.name + "-" + System.currentTimeMillis() + "-" + entries.size,
                kind = kind,
                atMillis = System.currentTimeMillis(),
                destinationParentId = destinationParentId,
                destinationName = destinationName,
                madeFolder = madeFolder,
                heldUntil = heldUntil,
                entries = placed,
            ),
        )
        _state.update { it.copy(history = repository.all()) }
    }

    private fun trackedLaunch(block: suspend () -> Unit) {
        operationJob?.cancel()
        operationJob = viewModelScope.launch { block() }
    }

    /** Stops the running copy, move, ZIP or delete after the current chunk. */
    fun cancelOperation() {
        operationJob?.cancel()
    }

    /**
     * Finishes an operation that stopped, from what the recovery notice kept.
     *
     * It runs the same files into the same place again with clashes skipped rather than
     * renamed, so what already landed is left alone and only the rest is carried: the point
     * is to end up with one copy of everything, not two of anything. The journal entry for
     * this run carries the same request, so an interruption here can be finished too.
     */
    fun finishInterrupted(request: RepeatRequest) {
        if (request.files.isEmpty()) {
            setMessage(Message.Words(R.string.msg_nothing_left_to_run))
            return
        }
        val moving = request.kind == RepeatKind.MOVE
        val label = if (moving) "Move" else "Copy"
        val labelRes = if (moving) R.string.op_move else R.string.op_copy
        trackedLaunch {
            runAction(if (moving) R.string.op_finish_move else R.string.op_finish_copy) {
                val report = journaledReport(
                    operation = label,
                    source = request.files.joinToString(", ") { it.name },
                    destination = request.destinationName,
                    total = request.files.size,
                    repeat = request,
                ) { checkpoint ->
                    val onProgress: (TransferProgress) -> Unit = { progress ->
                        _state.update { it.copy(progress = progress) }
                        checkpoint(progress.itemIndex - 1, 0)
                    }
                    if (moving) {
                        engine.move(request.files, request.destinationFolderId, ConflictPolicy.SKIP, onProgress)
                    } else {
                        engine.copy(request.files, request.destinationFolderId, ConflictPolicy.SKIP, onProgress)
                    }
                }
                // A file that was skipped was already in the destination, which is what
                // finishing looks like from here: say so rather than call it a failure.
                val skipped = report.skipped
                val done = report.succeeded
                setMessage(
                    when {
                        report.failed > 0 && report.firstFailure != null ->
                            Message.Run(
                                listOf(
                                    BrowserWords.reportSummary(report),
                                    BrowserWords.itemProblem(report.firstFailure!!),
                                ).filterNotNull(),
                                separator = " ",
                            )

                        skipped > 0 && done > 0 -> Message.Around(
                            R.string.msg_op_finished_skipped,
                            listOf(
                                Message.Words(labelRes),
                                Message.Count(R.plurals.msg_carried, done),
                                Message.Count(R.plurals.msg_carried, skipped),
                            ),
                        )

                        skipped > 0 -> Message.Around(
                            R.string.msg_nothing_left_to_do,
                            listOf(Message.Count(R.plurals.msg_carried, skipped)),
                        )

                        else -> Message.Around(
                            R.string.msg_op_finished_carried,
                            listOf(
                                Message.Words(labelRes),
                                Message.Count(R.plurals.msg_carried, done),
                            ),
                        )
                    },
                )
                val folderId = _state.value.folderId
                if (folderId != null) loadNow(folderId)
            }
        }
    }

    /**
     * Writes down what is about to happen, before it happens.
     *
     * The journal is what makes an interrupted operation explainable: without
     * this line there is nothing to find on the next launch but a folder that
     * is not quite what it was.
     */
    private fun journalStart(
        operation: String,
        source: String,
        destination: String?,
        total: Int,
        repeat: RepeatRequest? = null,
    ): String? {
        val journal = journal ?: return null
        val now = System.currentTimeMillis()
        val id = "op-" + java.util.UUID.randomUUID().toString()
        journal.begin(
            JournalEntry(
                id = id,
                operation = operation,
                source = source,
                destination = destination,
                startedAt = now,
                updatedAt = now,
                total = total,
                completed = 0,
                failed = 0,
                state = JournalState.QUEUED,
                repeat = repeat,
            ),
        )
        return id
    }

    /** Closes the journal entry with what actually happened, never with a guess. */
    private fun journalFinish(id: String?, report: OperationReport) {
        val journal = journal ?: return
        val entryId = id ?: return
        val state = when {
            report.failed == 0 -> JournalState.SUCCEEDED
            report.succeeded > 0 -> JournalState.PARTIALLY_SUCCEEDED
            else -> JournalState.FAILED
        }
        journal.finish(
            id = entryId,
            state = state,
            completed = report.succeeded,
            failed = report.failed,
            lastMessage = report.firstFailureMessage,
        )
    }

    /**
     * Runs a batch operation and closes its journal entry however it ends.
     *
     * The entry has to be closed even when the engine throws, or an operation
     * that failed outright would be reported on the next launch as interrupted,
     * which is a worse lie than saying it failed.
     */
    private suspend fun journaledReport(
        operation: String,
        source: String,
        destination: String?,
        total: Int,
        repeat: RepeatRequest? = null,
        block: suspend (checkpoint: (Int, Int) -> Unit) -> OperationReport,
    ): OperationReport {
        val id = journalStart(operation, source, destination, total, repeat)
        // Progress is written down as it happens, so an operation that stops
        // halfway is described as halfway instead of as never started.
        val checkpoint: (Int, Int) -> Unit = { completed, failed ->
            if (id != null) journal?.checkpoint(id, completed, failed)
        }
        val report = try {
            block(checkpoint)
        } catch (cancellation: CancellationException) {
            if (id != null) {
                journal?.finish(id, JournalState.CANCELLED, 0, 0, "Stopped")
            }
            throw cancellation
        } catch (error: Exception) {
            if (id != null) {
                journal?.finish(
                    id,
                    JournalState.NEEDS_RECOVERY,
                    completed = 0,
                    failed = 0,
                    lastMessage = errorWords.forError(error),
                )
            }
            throw error
        }
        if (id != null) journalFinish(id, report)
        return report
    }

    /**
     * Runs work that is one thing rather than a list of items, and journals it.
     *
     * A stop leaves the entry open or needing recovery rather than closed as a
     * success, because the app cannot prove what the last step left behind.
     */
    private suspend fun <T> journaledWork(
        operation: String,
        source: String,
        destination: String?,
        total: Int,
        block: suspend (checkpoint: (Int, Int) -> Unit) -> T,
    ): T {
        val id = journalStart(operation, source, destination, total)
        val checkpoint: (Int, Int) -> Unit = { completed, failed ->
            if (id != null) journal?.checkpoint(id, completed, failed)
        }
        return try {
            val result = block(checkpoint)
            if (id != null) {
                journal?.finish(id, JournalState.SUCCEEDED, completed = total, failed = 0)
            }
            result
        } catch (stop: OverLimit) {
            // Reaching the size limit is him being obeyed, not a job that fell over. The
            // journal says it stopped; leaving it as needing recovery would send him looking
            // for damage that is not there, and what did land is whole.
            if (id != null) {
                journal?.finish(
                    id,
                    JournalState.CANCELLED,
                    completed = 0,
                    failed = 0,
                    lastMessage = "Stopped at the size limit",
                )
            }
            throw stop
        } catch (cancellation: CancellationException) {
            if (id != null) {
                journal?.finish(
                    id,
                    JournalState.CANCELLED,
                    completed = 0,
                    failed = 0,
                    lastMessage = "Stopped",
                )
            }
            throw cancellation
        } catch (error: Exception) {
            if (id != null) {
                journal?.finish(
                    id,
                    JournalState.NEEDS_RECOVERY,
                    completed = 0,
                    failed = 1,
                    lastMessage = errorWords.forError(error),
                )
            }
            throw error
        }
    }

    /**
     * Journal entries that are not a plain success, newest first.
     *
     * A recovery notice that was dismissed must not vanish with the dialog it
     * was shown in, so the history reads them back from the journal.
     */
    private fun unfinishedFromJournal(): List<JournalEntry> =
        journal?.recent(20)?.filter { it.state != JournalState.SUCCEEDED } ?: emptyList()

    private suspend fun runAction(
        @androidx.annotation.StringRes labelRes: Int,
        arg: String? = null,
        block: suspend () -> Unit,
    ) {
        _state.update {
            it.copy(
                isBusy = true,
                operationLabel = labelRes,
                operationLabelArg = arg,
                errorMessage = null,
                errorLabelRes = null,
                progress = null,
            )
        }
        try {
            block()
        } catch (cancelled: CancellationException) {
            _state.update {
                it.copy(
                    message = Message.Around(
                        R.string.msg_op_stopped,
                        listOf(Message.Words(labelRes, listOfNotNull(arg))),
                    ),
                )
            }
        } catch (error: Exception) {
            _state.update {
                it.copy(errorMessage = errorWords.forError(error), errorLabelRes = labelRes)
            }
        } finally {
            _state.update {
                it.copy(
                    isBusy = false,
                    operationLabel = null,
                    operationLabelArg = null,
                    errorLabelRes = null,
                    progress = null,
                )
            }
        }
    }

    /** What the archive needs once every name inside it is settled. */
    private data class PendingArchive(
        val type: ArchiveType,
        val folderId: String,
        val targetName: String,
        val sources: List<ZipSource>,
        val duplicate: String,
        val remaining: List<String>,
        val password: String? = null,
        val level: CompressionLevel = CompressionLevel.NORMAL,
        val storeAlreadyCompressed: Boolean = false,
    )

    /** One thing to pack, under a name the conflict question settled on. */
    private class RenamedZipSource(
        private val source: ZipSource,
        private val newPath: String,
    ) : ZipSource {
        override val path: String get() = newPath

        override val size: Long? get() = source.size

        override fun open() = source.open()
    }

    /**
     * One thing to pack, written under a folder named after the archive.
     *
     * The wrapper exists so wrapping is a decision about names and nothing else:
     * the bytes are read exactly as they were.
     */
    private class WrappedZipSource(
        private val source: ZipSource,
        private val folder: String,
    ) : ZipSource {
        override val path: String get() = folder + "/" + source.path

        override val size: Long? get() = source.size

        override fun open() = source.open()
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 250L

        /** How much of a file's old text a replace keeps, so undo can put it back. */
        const val MAX_REPLACE_UNDO_CHARS = 64 * 1024

        /** How many files a nearby fingerprint search hashes before it stops and offers more. */
        const val NEARBY_HASHES = 300

        /** How many files the whole-device search hashes before it stops and offers more. */
        const val WHOLE_DEVICE_HASHES = 900

        /** How long a delete can be taken back, which the history row says out loud. */
        const val FIVE_MINUTES: Long = 5 * 60 * 1000L

        /** How many index rows one search may return. */
        const val INDEX_RESULT_LIMIT = 400

        /** How many subfolders are worth a separate listing just to count them. */
        const val COUNT_LIMIT = 30

        /** How many folders a typed path offers at once. */
        const val PATH_SUGGESTIONS = 8
    }

    class Factory(private val create: () -> BrowserViewModel) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            return create() as T
        }
    }
}

/**
 * Thrown by the progress callback when an extraction passes the size limit he set.
 *
 * It is thrown between entries rather than inside one, so the file being written is finished
 * and committed before the limit stops anything: the answer to "what landed" is never a list
 * with a half file in it.
 */
private class OverLimit : Exception()
