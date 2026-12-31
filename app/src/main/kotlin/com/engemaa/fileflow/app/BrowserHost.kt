package com.engemaa.fileflow.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import com.engemaa.fileflow.app.sftp.ServerPickerDialog
import com.engemaa.fileflow.app.sftp.SftpPaths
import com.engemaa.fileflow.app.sftp.SftpStorageProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.model.OperationJournal
import com.engemaa.fileflow.core.model.RepeatRequest
import com.engemaa.fileflow.core.bin.BinPolicy
import com.engemaa.fileflow.core.index.IndexRebuildRules
import com.engemaa.fileflow.app.sftp.DownloadsStorageProvider
import com.engemaa.fileflow.app.sftp.PickedDocument
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.SurfaceTint
import com.engemaa.fileflow.core.model.ThemeText
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.ShareUriSource
import com.engemaa.fileflow.app.automation.DeleteQueueHost
import com.engemaa.fileflow.app.data.TextDocuments
import com.engemaa.fileflow.app.screens.TextDocument
import com.engemaa.fileflow.app.screens.TextEditor
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.core.storage.StorageRoot
import com.engemaa.fileflow.core.storage.android.SafStorageProvider
import com.engemaa.fileflow.feature.browser.BrowserEvent
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.ports.FavouritesRepository
import com.engemaa.fileflow.feature.browser.ports.IndexBridge
import com.engemaa.fileflow.feature.browser.ports.IconRepository
import com.engemaa.fileflow.feature.browser.ports.LastFolderRepository
import com.engemaa.fileflow.feature.browser.ports.ViewModeRepository
import com.engemaa.fileflow.feature.browser.ports.OperationHistoryRepository
import com.engemaa.fileflow.feature.browser.SheetEntry
import com.engemaa.fileflow.feature.browser.SheetHeading
import com.engemaa.fileflow.feature.browser.ports.SortRepository
import com.engemaa.fileflow.feature.browser.ports.CollectionRepository
import com.engemaa.fileflow.feature.browser.ports.TagRepository
import com.engemaa.fileflow.feature.browser.list.ManualOrderRepository
import com.engemaa.fileflow.feature.browser.rememberBrowserActions
import com.engemaa.fileflow.feature.browser.ports.SheetItem
import com.engemaa.fileflow.app.automation.AutomationNotifications
import com.engemaa.fileflow.app.automation.AutomationOnIndexScan
import com.engemaa.fileflow.app.automation.AutomationRuleStore
import com.engemaa.fileflow.app.automation.AutomationSheet
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.app.automation.LastRun
import com.engemaa.fileflow.app.data.ArchiveOptionsStore
import com.engemaa.fileflow.app.data.ArchiveTypeStore
import com.engemaa.fileflow.app.data.AutoFavouriteStore
import com.engemaa.fileflow.app.data.DetailSettingsStore
import com.engemaa.fileflow.app.data.PreferencesListingCache
import com.engemaa.fileflow.app.data.OpenCountsStore
import com.engemaa.fileflow.app.data.SavedSearchesStore
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.data.SelectionActionStore
import com.engemaa.fileflow.app.data.SheetItemStore
import com.engemaa.fileflow.app.data.ToolVisibilityStore
import com.engemaa.fileflow.app.data.WatchedFileStore
import com.engemaa.fileflow.app.screens.BinIntroOverlay
import com.engemaa.fileflow.app.screens.IndexGroupsScreen
import com.engemaa.fileflow.app.screens.IndexGroupsSheet
import com.engemaa.fileflow.app.screens.SettingsScreen
import com.engemaa.fileflow.app.screens.holdsRes
import com.engemaa.fileflow.app.services.LongOperationPolicy
import com.engemaa.fileflow.app.services.LongOperationService
import com.engemaa.fileflow.app.services.ProviderArchiveBridge
import com.engemaa.fileflow.app.services.ProviderBinBridge
import com.engemaa.fileflow.app.services.IndexBuildProgress
import com.engemaa.fileflow.app.services.ProviderRecentDeletes
import com.engemaa.fileflow.app.services.ProviderSecretBridge
import com.engemaa.fileflow.app.services.IndexBuilds
import com.engemaa.fileflow.app.services.buildIndexGroup
import com.engemaa.fileflow.app.sftp.SftpConnection
import com.engemaa.fileflow.app.sftp.SftpConnectionStore
import com.engemaa.fileflow.app.screens.describe
import com.engemaa.fileflow.app.screens.labelRes
import com.engemaa.fileflow.feature.browser.list.HiddenFilesRepository
import com.engemaa.fileflow.feature.browser.pages.HistorySettingsRepository

/**
 * Wires one storage root to the browser: provider, operation engine, ZIP
 * bridge and view model. Everything is remembered per root, so switching root
 * or access mode starts clean instead of reusing stale state.
 */
@Composable
internal fun BrowserHost(
    root: StorageRoot,
    provider: StorageProvider,
    /** An interrupted operation the recovery notice asked to finish, run once. */
    repeatRequest: RepeatRequest? = null,
    /**
     * Whether a folder here can be addressed by a typed path. True only where the app works
     * with real paths; under a single granted folder Android hands out opaque ids instead.
     */
    /** The language the app speaks, and where a new choice goes. */
    language: AppLanguage = AppLanguage.SYSTEM,
    onLanguageChange: (AppLanguage) -> Unit = {},
    /** Told once it has been handed over, so it is not run twice. */
    onRepeatHandled: () -> Unit = {},
    bin: ProviderBinBridge? = null,
    index: IndexBridge? = null,
    indexStore: SearchIndexStore? = null,
    rootOptions: List<StorageRoot> = emptyList(),
    onSelectRoot: (StorageRoot) -> Unit = {},
    onSwitchAccess: (() -> Unit)? = null,
    switchAccessLabel: String? = null,
    onRequestAllFiles: (() -> Unit)? = null,
    offerAllFiles: Boolean = false,
    onOpenAccessSettings: () -> Unit = {},
    onDismissAccessOffer: () -> Unit = {},
    shortcuts: List<StorageFile> = emptyList(),
    favourites: FavouritesRepository? = null,
    manualOrder: ManualOrderRepository? = null,
    icons: IconRepository? = null,
    tags: TagRepository? = null,
    collections: CollectionRepository? = null,
    history: OperationHistoryRepository? = null,
    /** What the history keeps, and whether it keeps anything. */
    historySettings: com.engemaa.fileflow.feature.browser.pages.HistorySettingsRepository? = null,
    automationRules: List<AutomationRule> = emptyList(),
    onAutomationRules: (List<AutomationRule>) -> Unit = {},
    automationCopyMemory: CopyMemoryStore? = null,
    sftpConnections: SftpConnectionStore? = null,
    onBrowseSftp: (SftpConnection) -> Unit = {},
    /**
     * A bar at the bottom of the list, for a place that needs a way out of its
     * own. It is told whether work is running, so leaving can wait until a
     * transfer is done instead of cutting it.
     */
    footer: (@Composable (busy: Boolean) -> Unit)? = null,
    /** A Settings section to open on arrival, and the signal that it has been opened. */
    startSettingsSection: String? = null,
    onSettingsSectionOpened: () -> Unit = {},
    /**
     * Offers carrying files between the phone and this place, for a place that
     * lives somewhere else. A folder on the phone leaves it off: there, a copy
     * inside the browser already stays on the phone.
     */
    phoneTransfer: Boolean = false,
    automationLastRun: AutomationRuleStore? = null,
    sort: SortRepository? = null,
    lastFolder: LastFolderRepository? = null,
    viewMode: ViewModeRepository? = null,
    journal: OperationJournal? = null,
    theme: ThemeSettings = ThemeSettings(),
    onThemeChange: ((ThemeSettings) -> Unit)? = null,
    onThemePreview: ((ThemeSettings?) -> Unit)? = null,
    /** A theme the editor is holding open but has not saved, which this screen wears. */
    previewTheme: ThemeSettings? = null,
    /** A run a notification named, to be opened in Settings. */
    openAutomationRun: String? = null,
    onAutomationRunOpened: () -> Unit = {},
    /** The place a launcher shortcut named, opened once and then cleared. */
    openPanel: ShortcutTarget? = null,
    onPanelOpened: () -> Unit = {},
    /**
     * The servers a file can be carried to from here, or null where this place cannot
     * carry one. Only servers the app can sign in to are offered, so the list never
     * holds a row that cannot work.
     */
    sftpTargets: (() -> List<SftpConnection>)? = null,
    /** Opens one server, or null when it cannot be opened. Closed when this screen goes. */
    sftpProvider: ((SftpConnection) -> SftpStorageProvider?)? = null,
    /** Which side of a two-pane screen this is, or null where there is only one. */
    paneKey: String? = null,
    /** The folder this place opens on, when it has one in mind. */
    startFolderId: String? = null,
    /** Whether the dot files are on screen, kept between visits. */
    hiddenFiles: com.engemaa.fileflow.feature.browser.list.HiddenFilesRepository? = null,
    /** The other folder on a screen that holds two, or null where there is only one. */
    carryTarget: CarryTarget? = null,
    /** Where this screen is, so the other side can be told what to copy into. */
    onFolderChanged: (String, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    // Which tools the Tools page offers, read once and re-read when he changes it.
    // The themes he keeps by name. They share the theme's preferences file, so the backup
    // part that already carries the theme carries them without a new part to remember.
    val savedThemesStore = remember { com.engemaa.fileflow.app.SavedThemesStore(context) }
    var savedThemes by remember { mutableStateOf(savedThemesStore.all()) }
    val toolStore = remember { ToolVisibilityStore(context) }
    var toolsVersion by remember { mutableStateOf(0) }
    val toolsShown = remember(toolsVersion) { toolStore.shown() }
    // Which lines the side sheet offers, read the same way and re-read when he changes it.
    val sheetStore = remember { SheetItemStore(context) }
    // Which actions the row above a selection offers, read and re-read the same way.
    val selectionStore = remember { SelectionActionStore(context) }
    var selectionVersion by remember { mutableStateOf(0) }
    val selectionShown = remember(selectionVersion) { selectionStore.shown() }
    var sheetVersion by remember { mutableStateOf(0) }
    val sheetShown = remember(sheetVersion) { sheetStore.shown() }
    val shows: (SheetItem) -> Boolean = { item ->
        sheetShown.any { it.id == item.id }
    }
    val engine = remember(provider) { FileOperationEngine(provider) }
    val bridge = remember(provider) { ProviderArchiveBridge(provider) }
    // The folders the device already has are offered as favourites until he
    // removes one, and a removal is remembered.
    val autoFavourites = remember { AutoFavouriteStore(context) }
    // The two folder choices around archives, read by the view model when used.
    val archiveOptionsStore = remember { ArchiveOptionsStore(context) }
    val detailSettingsStore = remember { DetailSettingsStore(context) }
    var archiveOptionsVersion by remember { mutableStateOf(0) }
    val archiveOptions = remember(archiveOptionsVersion) { archiveOptionsStore.read() }
    // The bin keeps its index and files for the whole app, so it is handed this
    // browser's provider rather than built for it.
    remember(provider, bin) { bin?.attach(provider) }
    // The bin's settings are read from the store, so a change has to ask for a
    // redraw or the switch would look stuck.
    var binPolicyVersion by remember { mutableStateOf(0) }
    // The bin introduces itself the first time he opens it while it is off.
    var binIntroSeen by remember(bin) { mutableStateOf(bin?.introSeen() ?: true) }
    val binPolicy = remember(binPolicyVersion, bin) { bin?.policy() ?: BinPolicy() }
    // The types Settings leaves on, re-read when that section changes.
    var archiveTypesVersion by remember { mutableStateOf(0) }
    val archiveTypeStore = remember { ArchiveTypeStore(context) }
    val archiveTypes = remember(archiveTypesVersion) { archiveTypeStore.enabled() }
    val shareSource = provider as? ShareUriSource

    // The last reading of each folder, kept so a server folder opens with what it
    // held last time, labelled with when that was.
    val listingCache = remember(provider) { PreferencesListingCache(context) }

    // A copy of the parts he ticks, written wherever the system dialog points.
    var backupMessage by remember { mutableStateOf<String?>(null) }
    // The parts he ticked in Settings, kept here so the save dialog knows what to write.
    var backupChosen by remember { mutableStateOf(AppBackup.Part.entries.toSet()) }
    // A file that has been read and is waiting for him to choose what to bring back.
    var restoreReady by remember { mutableStateOf<String?>(null) }
    /** The pictures inside a zip backup, waiting for the restore to put them back. */
    var restorePictures by remember { mutableStateOf<Map<String, ByteArray>>(emptyMap()) }
    var restoreChosen by remember { mutableStateOf<Set<AppBackup.Part>>(emptySet()) }
    val backupScope = rememberCoroutineScope()
    val backupOpener = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            val bytes = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes()
                    }
                }
            }.getOrNull()
            // A backup that holds icons is a zip, so the bytes are kept: the pictures inside
            // are what the icons will point at once they are back.
            val read = bytes?.let { AppBackup.jsonOf(it) }
            if (read == null) {
                backupMessage = context.getString(R.string.backup_file_unreadable)
                return@launch
            }
            val held = AppBackup.held(read)
            if (held !is AppBackup.Held.Parts) {
                backupMessage = held.describe(context)
                return@launch
            }
            restoreChosen = held.parts.toSet()
            restorePictures = bytes?.let { AppBackup.picturesIn(it) }.orEmpty()
            restoreReady = read
        }
    }
    val backupSaver = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            val chosen = backupChosen
            val written = runCatching {
                // A zip, so the pictures chosen for icons travel with the json that names them.
                val bytes = AppBackup.writeZip(
                    context = context,
                    chosen = chosen,
                    groups = indexStore?.groups() ?: emptyList(),
                )
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(bytes)
                    } ?: error("The phone would not open the file it was given.")
                }
                AppBackup.partsIn(AppBackup.jsonOf(bytes))
            }
            backupMessage = written.fold(
                onSuccess = { saved ->
                    context.getString(
                        R.string.backup_saved,
                        saved.joinToString(context.getString(R.string.backup_list_separator)) {
                            context.getString(it.labelRes())
                        },
                    )
                },
                onFailure = { error ->
                    // The reason comes from the system, in whatever language it speaks;
                    // only the sentence around it is ours to translate.
                    context.getString(
                        R.string.backup_save_failed,
                        error.message ?: context.getString(R.string.backup_unknown_reason),
                    )
                },
            )
        }
    }

    val watchedFiles = remember { WatchedFileStore(context) }

    // The secret folders are the app's own storage, so one bridge serves every browser of
    // the same place: hiding in one pane and revealing in the other is the same folder.
    val secrets = remember(provider.providerId) {
        ProviderSecretBridge(context = context, provider = provider)
    }

    // How often each file has been opened, which is what the search ranks with. One store per
    // place: the same id in two places is two different files.
    val opens = remember(provider.providerId) { OpenCountsStore(context) }

    // The saved searches are his, not the place's: the same "type:pdf in:Work" is what he
    // means everywhere, so one store serves every place.
    val savedSearches = remember { SavedSearchesStore(context) }

    val viewModel: BrowserViewModel = viewModel(
        // Two panes are two browsers on the same place, so they need two view models:
        // the key is what keeps one pane's folder out of the other's.
        key = root.id + "|" + provider.providerId + (paneKey?.let { "|" + it } ?: ""),
        factory = BrowserViewModel.Factory {
            BrowserViewModel(
                provider = provider,
                engine = engine,
                archiveBridge = bridge,
                binBridge = bin,
                indexBridge = index,
                secretBridge = secrets,
                recentDeletes = ProviderRecentDeletes(context, provider),
                opens = opens,
                savedSearchBridge = savedSearches,
                deviceFolders = shortcuts,
                autoFavourites = autoFavourites,
                archiveOptions = archiveOptionsStore,
                // Null in the simple edition, which has no extras folder and says so when a
                // RAR is opened rather than pretending the file is damaged.
                rarBridge = com.engemaa.fileflow.app.extras.RarExtras.bridge(),
                detailSettings = detailSettingsStore,
                shareUriSource = shareSource,
                favouritesRepository = favourites,
                manualOrderRepository = manualOrder,
                iconRepository = icons,
                tagRepository = tags,
                collectionRepository = collections,
                historyRepository = history,
                watchedFiles = watchedFiles,
                historySettings = historySettings,
                sortRepository = sort,
                lastFolderRepository = lastFolder,
                viewModeRepository = viewMode,
                hiddenFilesRepository = hiddenFiles,
                journal = journal,
                listingCache = listingCache,
                // The sentences for what went wrong, in the language he is reading: every
                // failure the browser shows is worded by the app, not by the core.
                errorWords = com.engemaa.fileflow.app.data.StorageErrorWords(context),
                rootFolderId = root.id,
                rootFolderName = root.displayName,
                // The device's own storage is named by the app, in English, in the module
                // that finds it: the screen says its own word for it instead.
                rootNameIsTheAppsOwn = root.providerId ==
                    com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider.PROVIDER_ID,
                startFolderId = startFolderId,
            )
        },
    )

    val state by viewModel.state.collectAsStateWithLifecycle()
    // Carrying files between the phone and a server: the one direction the
    // browser cannot do on its own, because a phone folder and a server are two
    // different places. Everything else about it matches a copy in place.
    val uploadScope = rememberCoroutineScope()
    val uploadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val folderId = state.folderId
        if (uri == null) return@rememberLauncherForActivityResult
        if (folderId == null) {
            viewModel.showMessage(context.getString(R.string.app_no_folder_here))
            return@rememberLauncherForActivityResult
        }
        // Asking the other app about the file can be slow, so it is not
        // asked on the screen's thread.
        uploadScope.launch {
            val picked = withContext(Dispatchers.IO) { PickedDocument(context, uri) }
            viewModel.carryAcross(
                files = listOf(picked.entry),
                other = picked,
                intoFolderId = folderId,
                label = context.getString(R.string.app_upload),
                where = root.displayName,
                fromThisPlace = false,
            )
        }
    }
    val savePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val folder = SafStorageProvider(context, uri)
        val chosen = state.selectedFiles.ifEmpty { state.items.filterNot { it.isDirectory } }
        viewModel.carryAcross(
            files = chosen,
            other = folder,
            intoFolderId = folder.rootDocumentId,
            label = context.getString(R.string.app_save_to_phone),
            where = context.getString(R.string.app_the_folder_you_picked),
            fromThisPlace = true,
        )
    }
    val actions = rememberBrowserActions(viewModel)
    // A text file open in the editor, or null. It is held here rather than in a screen
    // because the provider that reads and writes it lives here.
    var editingText by remember { mutableStateOf<TextDocument?>(null) }

    LaunchedEffect(viewModel, provider) {
        viewModel.events.collect { event ->
            when (event) {
                // A text file is opened in the app, not handed to another app: Catfe reads
                // and writes text itself, which is what he asked for. What counts as text is
                // read from the file's first bytes rather than from its ending, so a .py
                // opens and a .txt full of binary does not.
                is BrowserEvent.OpenFile -> if (
                    !event.file.isDirectory && TextDocuments.opensAsText(provider, event.file)
                ) {
                    editingText = runCatching {
                        TextDocuments.fromStorage(provider, event.file)
                    }.getOrNull()
                } else {
                    openFile(context, shareSource, event.file)
                }
                is BrowserEvent.ShareFiles -> shareFiles(context, event.uris)
                is BrowserEvent.CopyPath -> copyPath(context, event.path)
                is BrowserEvent.CopyText -> copyText(context, event.text, "Fingerprint")
            }
        }
    }

    // A long operation is kept alive while he is in another app, and only a long one: the
    // wait here is what keeps a two-second copy from flashing a notification at him.
    // Finishing an interrupted operation: the notice asked for it, the engine here runs it.
    LaunchedEffect(repeatRequest) {
        val request = repeatRequest ?: return@LaunchedEffect
        viewModel.finishInterrupted(request)
        onRepeatHandled()
    }

    // Typing where a folder is, instead of walking to it.

    // The line the notification shows: what is running and how far it has got, in the
    // language that is on. Built here because a Context is what writes it.
    val progressLine = com.engemaa.fileflow.feature.browser.ProgressWords.line(
        context = context,
        labelRes = state.operationLabel,
        arg = state.operationLabelArg,
        progress = state.progress,
        fraction = state.progressFraction,
    )

    var longOperationShown by remember { mutableStateOf(false) }
    val notificationAsk = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        // Whether he allows it or not, the work goes on: the notification is how the system
        // lets it, and a refusal only means he will not see it.
        if (granted && longOperationShown) {
            LongOperationService.show(context, state.operationLabel, state.operationLabelArg, progressLine)
        }
    }
    LaunchedEffect(state.isBusy) {
        if (!state.isBusy) {
            if (longOperationShown) {
                LongOperationService.stop(context)
                longOperationShown = false
            }
            return@LaunchedEffect
        }
        delay(LongOperationPolicy.PROMOTE_AFTER_MILLIS)
        if (!state.isBusy) return@LaunchedEffect
        // Asked for the first time it is actually needed, never at launch.
        if (!AutomationNotifications.allowed(context) && !askedForNotifications(context)) {
            rememberAskedForNotifications(context)
            notificationAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
        LongOperationService.show(context, state.operationLabel, state.operationLabelArg, progressLine)
        longOperationShown = true
    }
    LaunchedEffect(state.progress, state.operationLabel) {
        if (longOperationShown) {
            LongOperationService.show(context, state.operationLabel, state.operationLabelArg, progressLine)
        }
    }

    // Saveable, not just remembered: if Android rebuilds the screen while the
    // picture picker is open, the dialog has to come back so the picker is
    // registered again and the picture the user chose is handed over instead of
    // being dropped on the floor.
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    // Every tag, in a page of its own, from the side menu. He asked for it as an addition
    // with everything else left as it is.
    var tagsOpen by rememberSaveable { mutableStateOf(false) }
    val tagPlaces = remember(tagsOpen) { com.engemaa.fileflow.app.data.TagStore(context).places() }
    // The index groups have two ways in: a quick sheet from the side sheet, the way
    // Tools opens, and the full page from Settings. Both edit the same groups.
    var indexGroupsOpen by rememberSaveable { mutableStateOf(false) }
    var indexGroupsSheetOpen by rememberSaveable { mutableStateOf(false) }
    // Automations: a glance from the side sheet, the builder in Settings.
    var automationSheetOpen by rememberSaveable { mutableStateOf(false) }
    var settingsSection by rememberSaveable { mutableStateOf<String?>(null) }
    // A section asked for from outside: what "Disconnect" opens, so the server list is where
    // he lands rather than a page he has to find.
    LaunchedEffect(startSettingsSection) {
        if (startSettingsSection != null) {
            settingsSection = startSettingsSection
            settingsOpen = true
            onSettingsSectionOpened()
        }
    }
    // A launcher shortcut lands here: the place it named opens once, and the request is
    // cleared, so coming back to the app later does not open it again.
    var searchOnStart by remember { mutableStateOf(false) }
    // The server picker, and the servers it has already opened. A connection is opened
    // once and kept, because a copy that is still running needs it: closing it as soon as
    // the picker closed would cut the transfer in half.
    var choosingServer by remember { mutableStateOf(false) }
    // The other side of a two-pane screen copies into wherever this one is now, so this
    // screen has to say where that is.
    LaunchedEffect(state.folderId, state.crumbs) {
        val id = state.folderId ?: return@LaunchedEffect
        onFolderChanged(id, state.crumbs.lastOrNull()?.name.orEmpty())
    }
    // Each opened server is kept with the connection it was opened for. If
    // that connection is edited - another host, another user, another way
    // in - the kept one is for the old server and must not be used again
    // under the new name.
    val carriedServers = remember {
        mutableStateMapOf<String, Pair<SftpConnection, SftpStorageProvider>>()
    }
    // Servers replaced while a copy may still be using them: closed when
    // this screen goes, not under the copy.
    val retiredServers = remember { mutableListOf<SftpStorageProvider>() }
    val busyNow = rememberUpdatedState(state.isBusy)
    DisposableEffect(Unit) {
        onDispose {
            // A copy still running keeps its server: closing it here would
            // cut the transfer. The connection closes itself when it has
            // been idle a while, and the copy's own end is what matters.
            if (!busyNow.value) {
                carriedServers.values.forEach { runCatching { it.second.close() } }
                retiredServers.forEach { runCatching { it.close() } }
            }
            carriedServers.clear()
            retiredServers.clear()
        }
    }
    LaunchedEffect(openPanel) {
        when (openPanel) {
            null -> return@LaunchedEffect
            ShortcutTarget.SEARCH -> searchOnStart = true
            ShortcutTarget.INDEX_GROUPS -> indexGroupsSheetOpen = true
            ShortcutTarget.AUTOMATIONS -> automationSheetOpen = true
            ShortcutTarget.COLLECTIONS -> viewModel.openCollections()
            ShortcutTarget.BIN -> viewModel.openBin()
            ShortcutTarget.SETTINGS -> settingsOpen = true
        }
        onPanelOpened()
    }

    // The one runner a build goes through, so it keeps going while he browses instead of
    // stopping when the screen that started it closes.
    val builds = indexStore?.let { store ->
        remember(store, provider.providerId, root.id) {
            IndexBuilds.of(
                context = context,
                store = store,
                provider = provider,
                rootFolderId = root.id,
                rootFolderName = root.displayName,
            )
        }
    }
    // A build that lands is written into the history here, once for every route: the sheet,
    // the page in Settings, the app opening, the folder opening and the clock all end in the
    // same runner.
    LaunchedEffect(Unit) {
        IndexBuilds.recorder = { group ->
            viewModel.recordIndex(LoggedOperationKind.INDEX_BUILD, group.name)
        }
    }
    val noBuild = remember { MutableStateFlow<IndexBuildProgress?>(null) }
    val buildProgress by (builds?.progress ?: noBuild).collectAsState()

    // An automatic group that is due is rebuilt when the app opens, so "every day"
    // means something without a background scheduler. Manual groups are never
    // touched here: that is what manual means.
    LaunchedEffect(root.id, provider.providerId) {
        val store = indexStore ?: return@LaunchedEffect
        val runner = builds ?: return@LaunchedEffect
        val due = IndexRebuildRules.dueOnOpen(store.groups(), System.currentTimeMillis())
        if (due.isEmpty()) return@LaunchedEffect
        due.forEach { group -> runner.start(group) }
        viewModel.refreshIndexes()
    }

    // A group set to "every time the folder opens" is built when that folder is opened,
    // and only then: opening a different folder is not the moment he asked for.
    val openFolderId = state.folderId
    LaunchedEffect(openFolderId, provider.providerId) {
        val store = indexStore ?: return@LaunchedEffect
        val runner = builds ?: return@LaunchedEffect
        val folder = openFolderId ?: return@LaunchedEffect
        val due = IndexRebuildRules.dueOnFolderOpen(store.groups(), folder, System.currentTimeMillis())
        if (due.isEmpty()) return@LaunchedEffect
        due.forEach { group -> runner.start(group) }
        viewModel.refreshIndexes()
    }

    val editing = editingText
    if (editing != null) {
        TextEditor(document = editing, onClose = { editingText = null })
        return
    }

    if (tagsOpen) {
        com.engemaa.fileflow.app.screens.TagsScreen(
            assignment = state.tags,
            places = tagPlaces,
            collections = state.collections,
            onClose = { tagsOpen = false },
        )
        return
    }

    if (settingsOpen && onThemeChange != null) {
        SettingsScreen(
            // The screen wears what the editor is showing, saved or not.
            savedTheme = theme,
            // The themes he named, kept in the theme's own preferences file so a backup of
            // the theme carries them too.
            savedThemes = savedThemes,
            onKeepTheme = { name, settings ->
                savedThemesStore.keep(name, settings)
                savedThemes = savedThemesStore.all()
            },
            onForgetTheme = { name ->
                savedThemesStore.forget(name)
                savedThemes = savedThemesStore.all()
            },
            sort = state.sort,
            onSortChange = { chosen -> viewModel.setFolderOrder(chosen.folders) },
            language = language,
            onLanguageChange = onLanguageChange,
            toolsShown = toolsShown,
            onToolShown = { tool, shown ->
                toolStore.setShown(tool, shown)
                toolsVersion++
            },
            sheetShown = sheetShown,
            onSheetItemShown = { item, shown ->
                sheetStore.setShown(item, shown)
                sheetVersion++
            },
            selectionShown = selectionShown,
            onSelectionActionShown = { action, shown ->
                selectionStore.setShown(action, shown)
                selectionVersion++
            },
            theme = previewTheme ?: theme,
            onThemeChange = onThemeChange,
            onPreviewTheme = { shown -> onThemePreview?.invoke(shown) },
            openAutomationRun = openAutomationRun,
            onAutomationRunOpened = onAutomationRunOpened,
            overrides = state.iconOverrides,
            onExtensionIcon = { extension, choice -> actions.setKindIcon(extension, choice) },
            bin = binPolicy,
            secretFolders = state.secretFolders,
            onRevealSecret = { id ->
                actions.revealSecret(id)
                actions.refreshSecrets()
            },
            onForgetSecret = { id ->
                actions.forgetSecret(id)
                actions.refreshSecrets()
            },
            historyKeep = state.historyKeep,
            historyRecording = state.historyRecording,
            onHistoryKeep = actions.setHistoryKeep,
            onHistoryRecording = actions.setHistoryRecording,
            archiveTypes = archiveTypes,
            onArchiveTypeChange = { type, enabled ->
                archiveTypeStore.setEnabled(type, enabled)
                archiveTypesVersion++
            },
            archiveOptions = archiveOptions,
            detailSettings = state.detailSettings,
            automationRules = automationRules,
            onAutomationRules = onAutomationRules,
            automationStartFolder = root.id,
            sftpConnections = sftpConnections,
            onBrowseSftp = onBrowseSftp,
            automationCopyMemory = automationCopyMemory,
            automationBinKeeper = { bin?.keeper() },
            onAutomationHistory = { entries -> entries.forEach { history?.record(it) } },
            onDetailField = { field, on -> actions.setDetailField(field, on) },
            onDetailContents = { contents -> actions.setFolderContents(contents) },
            onArchiveOptionsChange = { options ->
                archiveOptionsStore.write(options)
                archiveOptionsVersion++
            },
            onBinChange = { policy ->
                bin?.savePolicy(policy)
                binPolicyVersion++
            },
            openSection = settingsSection,
            onAutomationRan = { ruleId, changed, refused ->
                automationLastRun?.saveLastRun(
                    ruleId,
                    LastRun(System.currentTimeMillis(), changed, refused),
                )
            },
            onOpenIndexGroups = {
                settingsOpen = false
                indexGroupsOpen = true
            },
            onBackup = { chosen ->
                backupMessage = null
                backupChosen = chosen
                backupSaver.launch("catfe-backup.zip")
            },
            onRestore = {
                backupMessage = null
                backupOpener.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            backupMessage = backupMessage,
            onBack = { settingsOpen = false },
        )
        return
    }

    restoreReady?.let { json ->
        val held = AppBackup.partsIn(json)
        // The names are read here rather than inside the join below: a lambda handed to
        // joinToString is not a composable, so stringResource cannot be called in it.
        val heldNames = held.map { stringResource(it.labelRes()) }
        AlertDialog(
            onDismissRequest = { restoreReady = null },
            title = { Text(stringResource(R.string.restore_title)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.restore_holds,
                            heldNames.joinToString(
                                stringResource(R.string.backup_list_separator),
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    held.forEach { part ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    restoreChosen = if (part in restoreChosen) {
                                        restoreChosen - part
                                    } else {
                                        restoreChosen + part
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = part in restoreChosen,
                                onCheckedChange = { on ->
                                    restoreChosen = if (on) {
                                        restoreChosen + part
                                    } else {
                                        restoreChosen - part
                                    }
                                },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    stringResource(part.labelRes()),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                if (part in restoreChosen) {
                                    Text(
                                        text = if (part == AppBackup.Part.THEMES) {
                                            stringResource(R.string.backup_themes_merge)
                                        } else {
                                            stringResource(
                                                R.string.backup_replaces,
                                                stringResource(part.labelRes()),
                                                stringResource(part.holdsRes()),
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = restoreChosen
                        val result = AppBackup.restore(
                            context = context,
                            json = json,
                            chosen = chosen,
                            store = indexStore,
                            pictures = restorePictures,
                        )
                        backupMessage = result.describe(context)
                        restoreReady = null
                    },
                    enabled = restoreChosen.isNotEmpty(),
                ) { Text(stringResource(R.string.restore_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { restoreReady = null }) {
                    Text(stringResource(R.string.restore_keep))
                }
            },
        )
    }

    if (automationSheetOpen) {
        AutomationSheet(
            rules = automationRules,
            lastRun = { ruleId -> automationLastRun?.lastRun(ruleId) },
            onEnabled = { rule, on ->
                onAutomationRules(automationRules.map { if (it.id == rule.id) it.copy(enabled = on) else it })
            },
            onOpenRule = { rule ->
                automationSheetOpen = false
                settingsSection = "AUTOMATIONS"
                settingsOpen = true
            },
            onOpenSettings = {
                automationSheetOpen = false
                settingsSection = "AUTOMATIONS"
                settingsOpen = true
            },
            onDismiss = { automationSheetOpen = false },
        )
    }

    if (indexGroupsSheetOpen && indexStore != null) {
        IndexGroupsSheet(
            store = indexStore,
            provider = provider,
            rootFolderId = root.id,
            rootFolderName = root.displayName,
            currentFolderId = state.folderId,
            currentFolderPath = state.crumbs.joinToString(" / ") { it.name },
            onBuilt = { viewModel.refreshIndexes() },
            onRecorded = { kind, name -> viewModel.recordIndex(kind, name) },
            onOpenFullPage = { indexGroupsOpen = true },
            onDismiss = { indexGroupsSheetOpen = false },
        )
    }

    if (indexGroupsOpen && indexStore != null) {
        IndexGroupsScreen(
            store = indexStore,
            provider = provider,
            rootFolderId = root.id,
            rootFolderName = root.displayName,
            currentFolderId = state.folderId,
            currentFolderPath = state.crumbs.joinToString(" / ") { it.name },
            // A group that was just built or changed is what the search chips
            // read, so the browser is told rather than left showing the old list.
            onBuilt = { viewModel.refreshIndexes() },
            onRecorded = { kind, name -> viewModel.recordIndex(kind, name) },
            onBack = { indexGroupsOpen = false },
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {

    BrowserScreen(
        archiveTypes = archiveTypes,
        archiveDefaults = archiveOptions.defaults,
        archiveLimitBehaviour = archiveOptions.limitBehaviour,
        toolsShown = toolsShown,
        selectionShown = selectionShown.map { it.id }.toSet(),
        tagPageShown = shows(SheetItem.TAGS),
        state = state,
        actions = actions,
        footer = footer?.let { bar -> { bar(state.isBusy) } },
        // The delete queue lives inside the bin, and the bin is the only place that can
        // take an approved file, so it is built here where the bin bridge is.
        binQueue = bin?.let { bridge ->
            { DeleteQueueHost(keeper = { bridge.keeper() }) }
        },
        // Counted when the place opens and when the bin closes, which is when the queue
        // changes, so the line is not read on every recomposition.
        queueWaiting = remember(state.binOpen) {
            com.engemaa.fileflow.core.automation.DeleteQueue
                .asking(com.engemaa.fileflow.app.data.DeleteQueueStore(context).read())
                .size
        },
        searchOnStart = searchOnStart,
        onSearchStarted = { searchOnStart = false },
        // With a picture behind the app the screen keeps its own background
        // out of the way, so the picture is dimmed once, not twice.
        containerColor = if (theme.backgroundUri == null) {
            MaterialTheme.colorScheme.background
        } else {
            Color.Transparent
        },
        // A chosen surface colour is a wash of that colour over the theme's own
        // background, so the list keeps its contrast in light and dark alike.
        // With a picture behind the app the wash stays see-through, like the
        // panels above it.
        listTint = theme.surfaceTint?.let { chosen ->
            val painted = Color(SurfaceTint.painted(chosen, plainBackground().toArgb()))
            if (theme.backgroundUri == null) painted else painted.copy(alpha = SURFACE_ALPHA)
        },
        // The band above and below the list, the folders' own colour and the Tools sheet:
        // each is a thing he can paint, and each keeps its contrast against what it sits on.
        frameColour = theme.frameSurface?.let { Color(it) },
        folderColour = theme.folderColour?.let { chosen ->
            Color(ThemeText.readable(chosen, plainBackground().toArgb()))
        },
        toolsSurface = theme.toolsSurface?.let { Color(it) },
        // The history tag colours are the theme's too: his to change, and carried with a
        // saved theme and a backup.
        historyColours = com.engemaa.fileflow.feature.browser.pages.HistoryTagColours(
            copy = theme.historyCopy?.let { Color(it) }
                ?: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours().copy,
            delete = theme.historyDelete?.let { Color(it) }
                ?: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours().delete,
            move = theme.historyMove?.let { Color(it) }
                ?: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours().move,
            rename = theme.historyRename?.let { Color(it) }
                ?: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours().rename,
            unpacked = theme.historyUnpacked?.let { Color(it) }
                ?: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours().unpacked,
            packed = theme.historyPacked?.let { Color(it) }
                ?: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours().packed,
            other = theme.historyOther?.let { Color(it) }
                ?: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours().other,
        ),
        menuSurface = theme.menuSurface?.let { Color(it) },
        menuText = theme.menuText?.let { chosen ->
            // Readable against whatever surface the menu ends up on.
            val surface = theme.menuSurface ?: plainBackground().toArgb()
            Color(ThemeText.readable(chosen, surface))
        },
        header = {
            HashSearchBar(
                search = state.hashSearch,
                onOpen = { viewModel.openToolFull(com.engemaa.fileflow.feature.browser.pages.BrowserTool.CHECKSUMS) },
                onDismiss = { viewModel.dismissHashSearch() },
                onCarryOn = { viewModel.carryOnHashSearch() },
            )
            IndexBuildBar(progress = buildProgress)
            AccessOfferBanner(
                offerAllFiles = offerAllFiles,
                folderName = root.displayName,
                onOpenAccessSettings = onOpenAccessSettings,
                onDismissAccessOffer = onDismissAccessOffer,
            )
        },
        sheetExtras = { close ->
            // A click handler is not a composable, so the labels it needs are read here.
            val words = LocalContext.current
            // The device folders used to have a section of their own here. They are
            // favourites now, in the Favourites list, where he can also remove one.
            // The way to a folder by path lives in the search field now: a path typed there
            // is answered with folders. A second control for the same thing was one too many.
            // The folder on screen can be hidden from here: the question that hides it is
            // the browser's, so the sheet only asks for it.
            if (shows(SheetItem.HIDE_FOLDER)) {
                SheetEntry(
                    Icons.Default.Lock,
                    stringResource(com.engemaa.fileflow.feature.browser.R.string.secret_ask),
                ) {
                    close()
                    actions.startHideSecret()
                }
            }
            if (shows(SheetItem.TRACKING)) {
                SheetEntry(
                    Icons.Default.TrackChanges,
                    stringResource(com.engemaa.fileflow.feature.browser.R.string.sheet_item_tracking),
                ) {
                    close()
                    viewModel.openTracking()
                }
            }
            if (shows(SheetItem.BIN)) {
                SheetEntry(Icons.Default.Restore, stringResource(R.string.shortcut_bin)) {
                    close()
                    viewModel.openBin()
                }
            }
            if (rootOptions.size > 1) {
                SheetHeading(stringResource(R.string.sheet_storage))
                rootOptions.forEach { option ->
                    SheetEntry(Icons.Default.Storage, option.displayName) {
                        close()
                        onSelectRoot(option)
                    }
                }
            }
            if (indexStore != null && shows(SheetItem.INDEX_GROUPS)) {
                SheetEntry(Icons.Default.Search, stringResource(R.string.shortcut_index_groups)) {
                    close()
                    indexGroupsSheetOpen = true
                }
            }
            if (phoneTransfer) {
                if (shows(SheetItem.UPLOAD_FROM_PHONE)) {
                    SheetEntry(Icons.Default.Add, stringResource(R.string.sheet_upload_from_phone)) {
                        close()
                        uploadPicker.launch(arrayOf("*/*"))
                    }
                }
                if (DownloadsStorageProvider.available() && shows(SheetItem.SAVE_TO_DOWNLOADS)) {
                    // Downloads is the target he reaches for most often, so it is
                    // the action itself rather than a folder picker every time.
                    SheetEntry(Icons.Default.Download, stringResource(R.string.sheet_save_to_downloads)) {
                        close()
                        val downloads = DownloadsStorageProvider(context)
                        val chosen = state.selectedFiles.ifEmpty {
                            state.items.filterNot { it.isDirectory }
                        }
                        viewModel.carryAcross(
                            files = chosen,
                            other = downloads,
                            intoFolderId = downloads.folderId,
                            label = words.getString(R.string.sheet_save_to_downloads),
                            where = "Downloads",
                            fromThisPlace = true,
                        )
                    }
                }
                if (shows(SheetItem.SAVE_TO_PHONE_FOLDER)) {
                    SheetEntry(Icons.Default.FolderShared, stringResource(R.string.sheet_save_to_phone_folder)) {
                        close()
                        savePicker.launch(null)
                    }
                }
            }
            if (shows(SheetItem.HIDDEN_FILES)) {
                SheetEntry(
                    Icons.Default.Visibility,
                    stringResource(
                        if (state.showHidden) R.string.sheet_hide_hidden else R.string.sheet_show_hidden,
                    ),
                ) {
                    close()
                    viewModel.setShowHidden(!state.showHidden)
                }
            }
            if (carryTarget != null) {
                SheetEntry(
                    Icons.Default.ContentCopy,
                    stringResource(R.string.sheet_copy_to, carryTarget.name),
                ) {
                    close()
                    val files = state.selectedFiles.ifEmpty {
                        state.items.filterNot { it.isDirectory }
                    }
                    viewModel.carryAcross(
                        files = files,
                        other = carryTarget.provider,
                        intoFolderId = carryTarget.folderId,
                        label = words.getString(R.string.sheet_copy_to, carryTarget.name),
                        where = carryTarget.name,
                        fromThisPlace = true,
                    )
                }
            }
            if (sftpTargets != null && sftpProvider != null && shows(SheetItem.COPY_TO_SERVER)) {
                SheetEntry(Icons.Default.CloudUpload, stringResource(R.string.sheet_copy_to_server)) {
                    close()
                    choosingServer = true
                }
            }
            if (shows(SheetItem.AUTOMATIONS)) {
                SheetEntry(Icons.Default.PlayCircle, stringResource(R.string.shortcut_automations)) {
                    close()
                    automationSheetOpen = true
                }
            }
            if (shows(SheetItem.TAGS)) {
                SheetEntry(Icons.Default.Label, stringResource(R.string.shortcut_tags)) {
                    close()
                    tagsOpen = true
                }
            }
            SheetHeading(stringResource(R.string.settings))
            if (onThemeChange != null) {
                SheetEntry(Icons.Default.Settings, stringResource(R.string.shortcut_settings)) {
                    close()
                    settingsOpen = true
                }
            }
            if (onSwitchAccess != null && switchAccessLabel != null) {
                SheetEntry(Icons.Default.FolderShared, switchAccessLabel) {
                    close()
                    onSwitchAccess()
                }
            }
            if (onRequestAllFiles != null) {
                SheetEntry(Icons.Default.LockOpen, stringResource(R.string.sheet_allow_all_files)) {
                    close()
                    onRequestAllFiles()
                }
            }
        },
    )

    if (choosingServer && sftpTargets != null && sftpProvider != null) {
        ServerPickerDialog(
            connections = sftpTargets.invoke(),
            onPick = { connection ->
                choosingServer = false
                // The files he picked, or everything showing when nothing is picked:
                // the same rule the other ways of carrying files follow.
                val files = state.selectedFiles.ifEmpty {
                    state.items.filterNot { it.isDirectory }
                }
                uploadScope.launch {
                    val kept = carriedServers[connection.id]
                    val other = if (
                        kept != null &&
                        kept.first.host == connection.host &&
                        kept.first.port == connection.port &&
                        kept.first.user == connection.user &&
                        kept.first.auth == connection.auth
                    ) {
                        kept.second
                    } else {
                        // Opening a server reads its kept secret, and asking
                        // where its start folder is can mean signing in:
                        // neither belongs on the screen's thread.
                        val fresh = withContext(Dispatchers.IO) {
                            sftpProvider.invoke(connection)
                        }
                        if (fresh != null) {
                            kept?.let { retiredServers.add(it.second) }
                            carriedServers[connection.id] = connection to fresh
                        }
                        fresh
                    }
                    if (other != null) {
                        // Into the folder that server opens on, when it has
                        // one and it is still there; its top folder otherwise.
                        val into = withContext(Dispatchers.IO) {
                            runCatching { other.startIdFor(connection.startPath) }
                                .getOrNull()
                        } ?: SftpPaths.ROOT
                        viewModel.carryAcross(
                            files = files,
                            other = other,
                            intoFolderId = into,
                            label = context.getString(
                                R.string.sheet_copy_to,
                                connection.name,
                            ),
                            where = connection.name,
                            fromThisPlace = true,
                        )
                    }
                }
            },
            onDismiss = { choosingServer = false },
        )
    }

    // The bin's first meeting: a light and an arrow over the bin itself, once.
    // After that the bin says plainly that it is off, as a line, and this never
    // comes back.
    if (state.binOpen && !binPolicy.enabled && !binIntroSeen) {
        BinIntroOverlay(
            onTurnOn = {
                bin?.savePolicy(binPolicy.copy(enabled = true))
                bin?.markIntroSeen()
                binIntroSeen = true
                binPolicyVersion++
            },
            onDismiss = {
                bin?.markIntroSeen()
                binIntroSeen = true
            },
        )
    }
    }
}

/**
 * The one-time offer of All files access.
 *
 * It is a banner above the controls and nothing else: once it is dismissed, or
 * once the permission is granted, the screen says nothing about access at all.
 * The places the user can jump to and the settings that are not about this
 * folder live in the side sheet.
 */
@Composable
private fun AccessOfferBanner(
    offerAllFiles: Boolean,
    folderName: String,
    onOpenAccessSettings: () -> Unit,
    onDismissAccessOffer: () -> Unit,
) {
    if (!offerAllFiles) return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.access_offer_sees_only, folderName),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.access_offer_all_files),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismissAccessOffer) {
                    Text(stringResource(R.string.access_offer_not_now))
                }
                TextButton(onClick = onOpenAccessSettings) {
                    Text(stringResource(R.string.access_offer_open_settings))
                }
            }
        }
    }
}

/** The theme background with no alpha, for mixing a surface colour into. */
@Composable
private fun plainBackground(): Color {
    val background = MaterialTheme.colorScheme.background
    return Color(background.red, background.green, background.blue)
}

/** Puts a path on the clipboard and says so, because a clipboard is invisible. */
/**
 * Whether the app has already asked to show notifications.
 *
 * It asks the first time a long operation needs one, and only then: a permission question at
 * launch, before there is anything to show, is a question with no reason behind it.
 */
private fun askedForNotifications(context: Context): Boolean =
    context.applicationContext
        .getSharedPreferences("catfe_notification_ask", Context.MODE_PRIVATE)
        .getBoolean("asked", false)

private fun rememberAskedForNotifications(context: Context) {
    context.applicationContext
        .getSharedPreferences("catfe_notification_ask", Context.MODE_PRIVATE)
        .edit()
        .putBoolean("asked", true)
        .apply()
}

private fun copyPath(context: Context, path: String) = copyText(context, path, "Path")

/** Puts a piece of text on the clipboard and says what it was, so a tap is not silent. */
private fun copyText(context: Context, text: String, label: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText(label, text))
    android.widget.Toast.makeText(context, label + " copied", android.widget.Toast.LENGTH_SHORT).show()
}

/** Hands the file to whichever app can open it. */
private fun openFile(context: Context, shareSource: ShareUriSource?, file: StorageFile) {
    val uri = shareSource?.shareUriFor(file.id) ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(uri), file.mimeType ?: "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (noApp: Exception) {
        // Nothing on the device claims that type; the list stays usable.
    }
}

/** Opens the Android share sheet for the selected files. */
private fun shareFiles(context: Context, uriStrings: List<String>) {
    if (uriStrings.isEmpty()) return
    val uris = ArrayList(uriStrings.map { Uri.parse(it) })
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Share with"))
}

