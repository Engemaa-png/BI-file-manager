package com.engemaa.fileflow.feature.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import com.engemaa.fileflow.core.model.ThemeAccents
import com.engemaa.fileflow.core.model.ThemeText
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.dialogs.AddToCollectionDialog
import com.engemaa.fileflow.feature.browser.dialogs.ArchiveConflictDialog
import com.engemaa.fileflow.feature.browser.dialogs.ArchivePasswordDialog
import com.engemaa.fileflow.feature.browser.dialogs.AddFilesPickerDialog
import com.engemaa.fileflow.feature.browser.dialogs.ArchiveTypeDialog
import com.engemaa.fileflow.feature.browser.pages.ArchiveConflictAskDialog
import com.engemaa.fileflow.feature.browser.pages.ArchiveFolderPickDialog
import com.engemaa.fileflow.feature.browser.dialogs.BatchRenameDialog
import com.engemaa.fileflow.feature.browser.dialogs.ClashDialog
import com.engemaa.fileflow.feature.browser.dialogs.CollectionsDialog
import com.engemaa.fileflow.feature.browser.dialogs.DeleteDialog
import com.engemaa.fileflow.feature.browser.dialogs.DiffDialog
import com.engemaa.fileflow.feature.browser.dialogs.FileActionsSheet
import com.engemaa.fileflow.feature.browser.dialogs.IconPickerDialog
import com.engemaa.fileflow.feature.browser.dialogs.NameDialog
import com.engemaa.fileflow.feature.browser.dialogs.PasteDialog
import com.engemaa.fileflow.feature.browser.dialogs.PropertiesDialog
import com.engemaa.fileflow.feature.browser.dialogs.TagContentsPanel
import com.engemaa.fileflow.feature.browser.dialogs.TagDialog
import com.engemaa.fileflow.feature.browser.dialogs.AllTagsDialog
import com.engemaa.fileflow.feature.browser.dialogs.TagFilterRow
import com.engemaa.fileflow.feature.browser.dialogs.ToolsDialog
import com.engemaa.fileflow.feature.browser.dialogs.HideFolderDialog
import com.engemaa.fileflow.feature.browser.dialogs.PreviewDialog
import com.engemaa.fileflow.feature.browser.dialogs.UnlockSecretDialog
import com.engemaa.fileflow.feature.browser.dialogs.SelectionListDialog
import com.engemaa.fileflow.feature.browser.dialogs.SelectionTagDialog
import com.engemaa.fileflow.feature.browser.list.FileGrid
import com.engemaa.fileflow.feature.browser.list.FileIcons
import com.engemaa.fileflow.feature.browser.list.FileList
import com.engemaa.fileflow.feature.browser.search.PathEntry
import com.engemaa.fileflow.feature.browser.search.PathSuggestions
import com.engemaa.fileflow.feature.browser.search.SearchResults
import com.engemaa.fileflow.feature.browser.search.SearchWords
import com.engemaa.fileflow.feature.browser.pages.BinScreen
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.feature.browser.ports.SelectionAction
import com.engemaa.fileflow.feature.browser.pages.HistoryScreen
import com.engemaa.fileflow.feature.browser.pages.SecretScreen
import com.engemaa.fileflow.feature.browser.pages.ToolFullScreen
import com.engemaa.fileflow.feature.browser.ports.CollectionExitBar
import com.engemaa.fileflow.feature.browser.ports.ListingAge
import com.engemaa.fileflow.feature.browser.ports.StorageWords
import com.engemaa.fileflow.feature.browser.ports.WatchState

private sealed interface BrowserDialog {
    data object NewFolder : BrowserDialog

    data object NewFile : BrowserDialog

    data class Rename(val file: StorageFile) : BrowserDialog

    data class ConfirmDelete(val files: List<StorageFile>) : BrowserDialog
}

/**
 * The browser screen, top to bottom: the controls, the path you are in, and the
 * files.
 *
 * The list is the point of the screen, so it gets everything under those two
 * slim bands and nothing wastes a margin around it. The destinations that are
 * not about this folder (collections, favourites, history, tools, the theme and
 * the storage roots) live in a side sheet behind the three-dot control, which
 * covers part of the list instead of pushing it aside.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    state: BrowserUiState,
    actions: BrowserActions,
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    /**
     * What the screen paints behind its content. Clear when a picture sits
     * behind the whole app: a second opaque layer there would hide it.
     */
    containerColor: Color = MaterialTheme.colorScheme.background,
    /** A colour for the surface under the list, or null to leave it to the theme. */
    listTint: Color? = null,
    /** The colours history tags its rows with, which the theme owns. */
    historyColours: com.engemaa.fileflow.feature.browser.pages.HistoryTagColours =
        com.engemaa.fileflow.feature.browser.pages.HistoryTagColours(),
    /** Extra destinations for the side sheet, supplied by whoever owns them. */
    sheetExtras: (@Composable ColumnScope.(close: () -> Unit) -> Unit)? = null,
    /**
     * A bar at the bottom of the list, for a place that is not the phone and needs a way out.
     *
     * It sits where a collection's way out sits, for the same reason: the bottom of the
     * screen he is looking at is where he looks for it.
     */
    footer: (@Composable () -> Unit)? = null,
    /** The delete queue, drawn inside the bin above the files it already holds. */
    binQueue: (@Composable () -> Unit)? = null,
    /** How many files a rule wants deleted and is waiting for him to answer. */
    queueWaiting: Int = 0,
    /** The file menu's own surface colour, or null for the theme's. */
    menuSurface: Color? = null,
    /** The file menu's own text colour, or null for the theme's. */
    menuText: Color? = null,
    /** The colour of the band above the list and the band below it, or null for the theme's. */
    frameColour: Color? = null,
    /** The colour of a folder's icon, or null to follow the accent. */
    folderColour: Color? = null,
    /** The Tools sheet's own surface colour, or null for the theme's. */
    toolsSurface: Color? = null,
    /** The tools Settings leaves on, in the order they are offered. */
    toolsShown: List<BrowserTool> = BrowserTool.entries,
    /** Which actions the selection row offers; copy, cut and delete are always in it. */
    selectionShown: Set<String> = SelectionAction.ALWAYS_IDS,
    /** Whether the button that opens the page of every tag is shown at all. */
    tagPageShown: Boolean = true,
    /** The archive types Settings leaves on, which is what the Create question offers. */
    archiveTypes: List<ArchiveType> = ArchiveType.DEFAULT_ENABLED,
    /** What the archive settings page holds, so the creation screen opens with it. */
    archiveDefaults: com.engemaa.fileflow.core.archive.ArchiveDefaults =
        com.engemaa.fileflow.core.archive.ArchiveDefaults(),
    /** What the archive settings say about passing a size limit. */
    archiveLimitBehaviour: com.engemaa.fileflow.core.archive.LimitBehaviour =
        com.engemaa.fileflow.core.archive.LimitBehaviour.STOP,
    /** Whether the bin is switched on, so its screen can say plainly that it is off. */
    binEnabled: Boolean = true,
    /**
     * Whether the search field opens with the screen, focused and with the keyboard up.
     * A launcher shortcut to search has to land in a field he can type in, not on a
     * button he then has to find.
     */
    searchOnStart: Boolean = false,
    /** Called once the field has been asked to open, so the request is not repeated. */
    onSearchStarted: () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<BrowserDialog?>(null) }
    // Every way of creating asks this first: inside a collection with no folder of its own
    // there is nowhere to put the file, so he is told rather than asked for a name.
    fun askCreate(folder: Boolean) {
        if (!state.canCreateHere) {
            actions.refuseCreate()
            return
        }
        dialog = if (folder) BrowserDialog.NewFolder else BrowserDialog.NewFile
    }

    var actionsFor by remember { mutableStateOf<StorageFile?>(null) }
    var searchOpen by remember { mutableStateOf(searchOnStart) }
    // Asked for once: the field takes the focus and the keyboard comes up with it.
    var focusSearch by remember { mutableStateOf(searchOnStart) }
    LaunchedEffect(searchOnStart) {
        if (searchOnStart) {
            searchOpen = true
            focusSearch = true
            onSearchStarted()
        }
    }
    var createMenuOpen by remember { mutableStateOf(false) }
    // The archive type question, shown only when Settings leaves more than one
    // type on: one type means the app does not ask.
    var archiveChoice by remember { mutableStateOf(false) }
    // The type he chose, while the password for it is being asked.
    var sheetOpen by remember { mutableStateOf(false) }

    BackHandler(
        enabled = sheetOpen ||
            state.secretOpen != null ||
            state.selectionMode ||
            state.searchQuery.isNotEmpty() ||
            state.crumbs.size > 1,
    ) {
        when {
            // Inside a hidden folder, back walks up and then out of it: it never puts the
            // folder back on the device, which is a button on that screen and nothing else.
            state.secretOpen != null ->
                if (state.secretOpen?.path?.isEmpty() == true) actions.closeSecret() else actions.secretUp()
            sheetOpen -> sheetOpen = false
            state.selectionMode -> actions.clearSelection()
            // Back ends a search before it leaves the folder.
            state.searchQuery.isNotEmpty() -> {
                searchOpen = false
                actions.closeSearch()
            }

            else -> actions.navigateUp()
        }
    }

    // A search that came back with the screen keeps its field open.
    LaunchedEffect(state.searchQuery) {
        if (state.searchQuery.isNotEmpty()) searchOpen = true
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    // Which tag he tapped open under the row of tags, if any.
    var openTag by remember { mutableStateOf<String?>(null) }
    // Read once, here: the breadcrumb, the tool page, the folder suggestions and the
    // empty-folder trail all name the top of the place, and a plain lambda cannot call
    // stringResource itself.
    val storageRootWord = stringResource(R.string.chrome_internal_storage)

    LaunchedEffect(state.message, state.messageVerdict, state.startNotice) {
        val message = state.message?.let { said -> written(context, said) }
            ?: state.startNotice?.let { notice -> context.getString(notice.messageRes) }
            ?: state.messageVerdict?.let { verdict -> SearchWords.verdict(context, verdict) }
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            actions.dismissMessage()
        }
    }

    // What became of the files he follows, said once when the place opens. Each notice is
    // its own line, one after another, because two files changing are two things to know.
    LaunchedEffect(state.pathMissing) {
        if (state.pathMissing) {
            snackbarHostState.showSnackbar(context.getString(R.string.path_missing))
            actions.dismissPathMissing()
        }
    }

    // A rule wanted something deleted and it is waiting for him. Said once when the place
    // opens, with a way straight to it: a queue nobody is told about is a queue nobody answers.
    LaunchedEffect(queueWaiting) {
        if (queueWaiting > 0) {
            val said = context.resources.getQuantityString(
                R.plurals.delete_queue_waiting,
                queueWaiting,
                queueWaiting,
            )
            val answer = snackbarHostState.showSnackbar(
                message = said,
                actionLabel = context.getString(R.string.delete_queue_open),
            )
            if (answer == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                actions.openBin()
            }
        }
    }

    LaunchedEffect(state.undoneNotice) {
        if (state.undoneNotice) {
            snackbarHostState.showSnackbar(context.getString(R.string.history_undone))
            actions.dismissUndone()
        }
    }

    LaunchedEffect(state.watchNotices) {
        state.watchNotices.forEach { notice ->
            val text = context.getString(
                when (notice.state) {
                    WatchState.CHANGED -> R.string.watch_changed
                    WatchState.MOVED -> R.string.watch_moved
                    WatchState.UNCHECKED -> R.string.watch_unchecked
                    else -> R.string.watch_not_found
                },
                notice.name,
            )
            snackbarHostState.showSnackbar(text)
        }
        if (state.watchNotices.isNotEmpty()) actions.dismissWatchNotices()
    }

    LaunchedEffect(state.errorMessage, state.errorKind, state.errorLabelRes) {
        val said = StorageWords.text(context, state.errorKind, state.errorMessage)
        // A failure says whose it was: the operation that was running when it went wrong.
        val error = said?.let { text ->
            state.errorLabelRes?.let { label ->
                context.getString(R.string.msg_label_error, context.getString(label), text)
            } ?: text
        }
        if (error != null) {
            snackbarHostState.showSnackbar(error)
            actions.dismissError()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = containerColor,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (!state.selectionMode && state.capabilities.canCreateDirectory) {
                    Box {
                        ExtendedFloatingActionButton(
                            onClick = { createMenuOpen = true },
                            icon = { Icon(Icons.Default.Add, contentDescription = null) },
                            text = { Text(stringResource(R.string.browser_new)) },
                        )
                        DropdownMenu(
                            expanded = createMenuOpen,
                            onDismissRequest = { createMenuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.browser_new_folder)) },
                                leadingIcon = {
                                    Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                                },
                                onClick = {
                                    createMenuOpen = false
                                    askCreate(folder = true)
                                },
                            )
                            if (state.capabilities.canWrite) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.browser_new_file)) },
                                    leadingIcon = {
                                        Icon(Icons.Default.NoteAdd, contentDescription = null)
                                    },
                                    onClick = {
                                        createMenuOpen = false
                                        askCreate(folder = false)
                                    },
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
            ) {
                // The band above the list. It is the frame the list sits in, so it can be
                // coloured on its own: the controls and the path are chrome, not content.
                FrameBand(colour = frameColour) {
                if (header != null) {
                    header()
                }

                TabStrip(
                    tabs = state.tabs,
                    activeId = state.activeTabId,
                    onSwitch = actions.switchTab,
                    onClose = actions.closeTab,
                    onOpen = actions.openTab,
                    deviceStorageRootId = state.deviceStorageRootId,
                )

                BrowserControls(
                    state = state,
                    actions = actions,
                    // Deleting what is selected asks the same question deleting one file
                    // asks. It used to delete at once, which he reported: a warning for one
                    // file and none for twenty is backwards.
                    onDelete = { files -> dialog = BrowserDialog.ConfirmDelete(files) },
                    selectionShown = selectionShown,
                    // The root of internal storage is stored as "Internal storage" whatever
                    // the language; the screen is what names it, and the hint names it the
                    // same way the breadcrumb above it does.
                    placeName = if (state.crumbs.lastOrNull()?.id == state.deviceStorageRootId) {
                        storageRootWord
                    } else {
                        state.currentName
                    },
                    searchOpen = searchOpen,
                    focusSearch = focusSearch,
                    onSearchFocused = { focusSearch = false },
                    onSearchOpenChange = { open ->
                        searchOpen = open
                        // Closing the field drops the search it was holding.
                        if (!open) actions.closeSearch()
                    },
                    onOpenSheet = { sheetOpen = true },
                    // One type left on means no question: the app uses it.
                    onCreateArchive = {
                        if (archiveTypes.size > 1) {
                            archiveChoice = true
                        } else {
                            actions.createArchive(archiveTypes.first())
                        }
                    },
                )

                PathStrip(
                    crumbs = state.crumbs,
                    onCrumbClick = actions.openCrumb,
                    deviceStorageRootId = state.deviceStorageRootId,
                )

                // The tags with something under them here, and a button on the right for
                // every tag there is. He asked for that: a tag he put on files in another
                // folder could not be reached from this one.
                if (state.everyTag.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.allTags.isNotEmpty()) {
                                TagFilterRow(
                                    tags = state.allTags,
                                    active = state.tagFilter,
                                    onSelect = { tag ->
                                        actions.setTagFilter(tag)
                                        // The row says the names; tapping one also drops open
                                        // what is inside it, and tapping it again puts it away.
                                        openTag = when {
                                            tag == null -> null
                                            openTag.equals(tag, ignoreCase = true) -> null
                                            else -> tag
                                        }
                                    },
                                )
                            }
                        }
                        if (tagPageShown) IconButton(onClick = actions.openAllTags) {
                            Icon(
                                imageVector = Icons.Default.Sell,
                                contentDescription = stringResource(R.string.tags_all_button),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                openTag?.let { shown ->
                    TagContentsPanel(
                        tag = shown,
                        names = state.items
                            .filter { file -> shown in state.tagsFor(file) }
                            .map { it.name },
                        onClose = { openTag = null },
                    )
                }

                if (state.isBusy) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val fraction = state.progressFraction
                        if (fraction != null) {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = ProgressWords.line(
                                    context = context,
                                    labelRes = state.operationLabel,
                                    arg = state.operationLabelArg,
                                    progress = state.progress,
                                    fraction = state.progressFraction,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )

                        }
                    }
                }

                // What is on screen came from a kept snapshot, so it says so and
                // says when it was read: an old list that looks fresh is a lie.
                state.listingReadAt?.let { readAt ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = ListingAge.notice(
                                context = androidx.compose.ui.platform.LocalContext.current,
                                readAt = readAt,
                                now = System.currentTimeMillis(),
                                reading = state.isLoading,
                                failed = state.listingReadFailed,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = actions.refresh) { Text(stringResource(R.string.op_read_again)) }
                    }
                }

                // A folder still being read keeps its list on screen and says so
                // above it: the first batch is the answer, the rest is on its way.
                if (state.isLoading && state.items.isNotEmpty()) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Reading the rest of this folder. " +
                                state.items.size + " shown so far.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }

                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(
                            if (listTint == null) {
                                Modifier
                            } else {
                                Modifier.background(listTint)
                            },
                        ),
                ) {
                    when {
                        // A typed path is answered with folders, not with files that match the
                        // words: it is a place to go, not something to look for.
                        state.searchQuery.isNotBlank() &&
                            PathEntry.looksLikeAPath(state.searchQuery) -> PathSuggestions(
                            suggestions = state.pathSuggestions,
                            onOpen = actions.openPathSuggestion,
                            storageRootWord = storageRootWord,
                            deviceStorageRootId = state.deviceStorageRootId,
                        )
                        state.searchQuery.isNotBlank() -> SearchResults(
                            hits = state.searchHits,
                            // The words only: a filter is not a word to say it was found in
                            // the name, and the row would be lying if it did.
                            queryText = state.searchParsed?.text.orEmpty(),
                            tagsFor = { file -> state.tags.tagsFor(file.providerId, file.id) },
                            summary = state.searchSummary,
                            searching = state.searching,
                            scanned = state.searchScanned,
                            onOpen = actions.openSearchHit,
                            iconFor = state::iconFor,
                            kind = state.searchKind,
                            onKindSelected = actions.setSearchKind,
                            scope = state.searchScope,
                            onScopeSelected = actions.setSearchScope,
                            mode = state.searchMode,
                            groups = state.indexGroups,
                            groupId = state.searchGroupId,
                            onModeSelected = actions.setSearchMode,
                            onGroupSelected = actions.setSearchGroup,
                            note = state.searchNote,
                            saved = state.savedSearches,
                            onRunSaved = actions.runSavedSearch,
                            onForgetSaved = actions.forgetSavedSearch,
                            onSaveCurrent = actions.saveCurrentSearch,
                        )

                        // The spinner is only for a folder with nothing to show yet, and it
                        // says what it is doing: an empty screen that says nothing is what
                        // made a long folder look broken.
                        state.isLoading && state.items.isEmpty() -> Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = stringResource(R.string.browser_reading_folder),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                        }

                        state.errorMessage != null && state.items.isEmpty() -> {
                            val tryAgain = stringResource(R.string.browser_try_again)
                            val failure = state.errorMessage?.let { said ->
                                state.errorLabelRes?.let { label ->
                                    context.getString(
                                        R.string.msg_label_error,
                                        context.getString(label),
                                        said,
                                    )
                                } ?: said
                            }
                            MessageState(
                                title = stringResource(R.string.browser_cannot_open),
                                detail = failure.orEmpty(),
                                actions = listOf(MessageAction(tryAgain, actions.refresh)),
                            )
                        }

                        state.items.isEmpty() -> {
                            // Read before the buttons are built: the list is assembled in a
                            // plain lambda, which cannot ask for a string itself.
                            val newFolder = stringResource(R.string.browser_new_folder)
                            val newFile = stringResource(R.string.browser_new_file)
                            MessageState(
                                title = stringResource(R.string.browser_empty_title),
                                detail = stringResource(R.string.browser_empty_detail),
                                actions = buildList {
                                    if (state.capabilities.canCreateDirectory) {
                                        add(MessageAction(newFolder) { askCreate(folder = true) })
                                    }
                                    if (state.capabilities.canWrite) {
                                        add(MessageAction(newFile) { askCreate(folder = false) })
                                    }
                                },
                            )
                        }

                        state.viewMode == ViewMode.LIST -> FileList(
                            items = state.visibleItems,
                            selection = state.selection,
                            onOpen = actions.openItem,
                            onMore = { actionsFor = it },
                            onDoubleTap = actions.doubleTapItem,
                            onReached = actions.listReached,
                            manualMode = state.sort.field == SortField.MANUAL && state.manualHandles,
                            onMove = actions.moveItem,
                            iconFor = state::iconFor,
                            folderCounts = state.folderCounts,
                            details = state.detailSettings,
                            selecting = state.selectionMode,
                            onEnter = actions.enterFolder,
                            folderColour = folderColour,
                            foldersApart = state.sort.folders !=
                                com.engemaa.fileflow.core.model.FolderOrder.MIXED,
                        )

                        else -> FileGrid(
                            items = state.visibleItems,
                            selection = state.selection,
                            onOpen = actions.openItem,
                            onMore = { actionsFor = it },
                            iconFor = state::iconFor,
                            manualMode = state.sort.field == SortField.MANUAL && state.manualHandles,
                            onMove = actions.moveItem,
                            selecting = state.selectionMode,
                            onEnter = actions.enterFolder,
                            folderColour = folderColour,
                        )
                    }
                }

                // The band below the list, coloured with the same frame as the one above it.
                FrameBand(colour = frameColour) {
                    // A collection is a place of its own, and the way out of it belongs at the
                    // bottom of the screen he is looking at: a row in the side sheet is a way out
                    // only for someone who already knows it is there.
                    if (state.inCollectionPlace && state.searchQuery.isBlank()) {
                        CollectionExitBar(onLeave = actions.leaveCollection)
                    }
                    footer?.invoke()
                }
            }
        }

        // The bottom of the frame: the strip the navigation bar sits on, so the frame closes
        // around the screen instead of stopping where the list ends.
        if (frameColour != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    // At least a thin band even where the phone has no navigation bar inset
                    // to give it, so the frame closes at the bottom on every device.
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .heightIn(min = 12.dp)
                    .background(frameColour),
            )
        }

        state.secretOpen?.let { open ->
            SecretScreen(
                name = open.name,
                path = open.path,
                entries = open.entries,
                lastPutBack = open.lastPutBack,
                onOpenFolder = actions.secretOpenFolder,
                onUp = actions.secretUp,
                onClose = actions.closeSecret,
                onPutBack = actions.putSecretBack,
            )
        }

        if (state.binOpen) {
            BinScreen(
                items = state.binItems,
                summary = state.binSummary,
                enabled = binEnabled,
                gone = state.binGone,
                onBack = actions.closeBin,
                onRestore = actions.restoreFromBin,
                onDrop = actions.dropFromBin,
                onEmpty = actions.emptyBin,
                queueSection = binQueue,
            )
        }

        state.archiveConflict?.let { request ->
            ArchiveConflictDialog(
                request = request,
                onResolve = actions.resolveArchiveConflict,
                onCancel = actions.cancelArchiveConflict,
            )
        }

        state.extractionRetry?.let { archive ->
            ArchiveTypeDialog(
                title = "Try another method",
                types = ArchiveType.entries,
                onPick = { type -> actions.extractWith(archive, type) },
                onDismiss = actions.dismissExtractionRetry,
            )
        }

        state.archiveExtractSetup?.let { archive ->
            com.engemaa.fileflow.feature.browser.pages.ArchiveExtractScreen(
                archiveName = archive.name,
                suggestedFolder = archive.name.substringBeforeLast('.'),
                limitBehaviour = archiveLimitBehaviour,
                destination = state.archiveExtractDestination,
                onPickFolder = actions.pickExtractFolder,
                onClearFolder = actions.clearExtractFolder,
                onExtract = { setup -> actions.confirmExtract(archive, setup) },
                onCancel = actions.dismissExtractSetup,
            )
        }

        state.archiveDeleteOffer?.let { offer ->
            val ofArchive = offer.kind == com.engemaa.fileflow.feature.browser.ArchiveDeleteKind.ARCHIVE
            AlertDialog(
                onDismissRequest = actions.keepOriginals,
                title = {
                    Text(
                        stringResource(
                            if (ofArchive) {
                                R.string.archive_delete_archive_title
                            } else {
                                R.string.archive_delete_originals_title
                            },
                        ),
                    )
                },
                text = {
                    Text(
                        if (ofArchive) {
                            stringResource(
                                R.string.archive_delete_archive_note,
                                offer.entries,
                                offer.archiveName,
                            )
                        } else {
                            stringResource(
                                R.string.archive_delete_originals_note,
                                offer.entries,
                                offer.originals.size,
                                offer.archiveName,
                            )
                        },
                    )
                },
                confirmButton = {
                    TextButton(onClick = actions.confirmDeleteOriginals) {
                        Text(
                            stringResource(
                                if (ofArchive) {
                                    R.string.archive_delete_archive_action
                                } else {
                                    R.string.archive_delete_originals_action
                                },
                            ),
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = actions.keepOriginals) {
                        Text(
                            stringResource(
                                if (ofArchive) {
                                    R.string.archive_delete_originals_keep
                                } else {
                                    R.string.archive_delete_originals_keep
                                },
                            ),
                        )
                    }
                },
            )
        }

        state.archiveConflictAsk?.let { ask ->
            ArchiveConflictAskDialog(
                ask = ask,
                onResolve = actions.resolveExtractConflicts,
                onCancel = actions.cancelExtractConflicts,
            )
        }

        state.archiveFolderPick?.let { pick ->
            ArchiveFolderPickDialog(
                pick = pick,
                onEnter = actions.enterExtractFolder,
                onUp = actions.upExtractFolder,
                onChoose = actions.chooseExtractFolder,
                onCancel = actions.cancelExtractFolder,
            )
        }

        state.extractionLimitAsk?.let { ask ->
            AlertDialog(
                onDismissRequest = actions.stopAtLimit,
                title = { Text(stringResource(R.string.archive_extract_max)) },
                text = { Text(stringResource(R.string.msg_extract_past_limit, ask.done)) },
                confirmButton = {
                    TextButton(onClick = actions.continuePastLimit) {
                        Text(stringResource(R.string.archive_extract_continue))
                    }
                },
                dismissButton = {
                    TextButton(onClick = actions.stopAtLimit) {
                        Text(stringResource(R.string.archive_extract_stop))
                    }
                },
            )
        }

        if (archiveChoice) {
            // The type question grew into the creation screen he drew: the name starts as the
            // folder's own name, the format is one of the formats he left switched on, and the
            // password is a checkbox that opens its field on the same screen rather than a
            // second question after this one.
            com.engemaa.fileflow.feature.browser.pages.ArchiveCreateScreen(
                suggestedName = state.crumbs.lastOrNull()?.name.orEmpty(),
                types = archiveTypes,
                defaults = archiveDefaults,
                onCreate = { name, password, settings ->
                    archiveChoice = false
                    actions.createArchiveFromScreen(
                        settings.copy(name = name.ifBlank { settings.name }),
                        password,
                    )
                },
                onCancel = { archiveChoice = false },
            )
        }

        BrowserSideSheet(
            open = sheetOpen,
            onDismiss = { sheetOpen = false },
            state = state,
            actions = actions,
            extras = sheetExtras,
        )
    }
    if (state.trackingOpen) {
        com.engemaa.fileflow.feature.browser.pages.TrackingScreen(
            things = state.tracking,
            onClose = actions.closeTracking,
        )
    }

    state.properties?.let { properties ->
        PropertiesDialog(
            properties = properties,
            onDismiss = actions.dismissProperties,
            watched = properties.fileId in state.watched,
            onToggleWatch = actions.toggleWatch,
        )
    }

    state.diff?.let { diff ->
        // Two files side by side, the way he drew it, rather than one column reporting on
        // what they share and what they do not.
        com.engemaa.fileflow.feature.browser.pages.CompareScreen(
            firstName = diff.firstName,
            secondName = diff.secondName,
            lines = diff.lines,
            onDismiss = actions.dismissDiff,
            firstTotal = diff.firstTotal,
            secondTotal = diff.secondTotal,
            firstCompared = diff.firstCompared,
            secondCompared = diff.secondCompared,
            cutByBytes = diff.cutByBytes,
            byteCap = diff.byteCap,
            filter = diff.filter,
            strictness = diff.strictness,
            onFilter = actions.setDiffFilter,
            onStrictness = actions.setDiffStrictness,
            onCopy = actions.copyDiff,
            linedUp = diff.linedUp,
            onLineUp = actions.setDiffLinedUp,
            onReplace = actions.openDiffReplace,
            onMatch = actions.openDiffMatch,
            others = diff.others,
            onEditLine = if (diff.others.isEmpty()) actions.openDiffLineEdit else null,
            editOpen = diff.editOpen,
            editText = diff.editText,
            editLine = diff.editLine,
            editFileIndex = diff.editFileIndex,
            editAddToAll = diff.editAddToAll,
            onEditText = actions.setDiffEditText,
            onEditAddToAll = actions.setDiffEditAddToAll,
            onEditCancel = actions.closeDiffLineEdit,
            onEditSave = actions.saveDiffLineEdit,
        )
    }

    if (state.renameDocsOpen) {
        com.engemaa.fileflow.feature.browser.dialogs.RenameDocsDialog(
            onDismiss = actions.closeRenameDocs,
        )
    }

    state.diff?.takeIf { it.matchOpen }?.let { diff ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = actions.closeDiffMatch,
            title = { Text(stringResource(R.string.compare_match_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.compare_match_note,
                        diff.firstName,
                        diff.secondName,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { actions.matchDiff(true) }) {
                    Text(stringResource(R.string.compare_match_keep_first, diff.firstName))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = actions.closeDiffMatch) {
                        Text(stringResource(R.string.compare_replace_cancel))
                    }
                    TextButton(onClick = { actions.matchDiff(false) }) {
                        Text(stringResource(R.string.compare_match_keep_first, diff.secondName))
                    }
                }
            },
        )
    }

    state.diff?.takeIf { it.replaceOpen }?.let { diff ->
        com.engemaa.fileflow.feature.browser.dialogs.DiffReplaceDialog(
            firstText = diff.firstText,
            secondText = diff.secondText,
            ignoreCase = diff.strictness ==
                com.engemaa.fileflow.core.model.DiffStrictness.LOOSE,
            onReplace = actions.replaceInDiff,
            onDismiss = actions.closeDiffReplace,
        )
    }

    if (state.batchRenameOpen) {
        BatchRenameDialog(
            files = state.selectedFiles,
            onApply = actions.applyBatchRename,
            onDismiss = actions.closeBatchRename,
            textOf = { file -> state.renameTexts[file.id] },
            onShowDocs = actions.openRenameDocs,
        )
    }

    if (state.historyOpen) {
        // The record is a page now: a dialog had room for one line per operation and
        // nothing else, and this has to carry what each one touched and what it keeps.
        HistoryScreen(
            history = state.history,
            unfinished = state.unfinishedOperations,
            keep = state.historyKeep,
            recording = state.historyRecording,
            onKeep = actions.setHistoryKeep,
            onRecording = actions.setHistoryRecording,
            onUndo = actions.undoOperation,
            onRedo = actions.redoLast,
            redo = state.redoOffer,
            onDismissRedo = actions.dismissRedo,
            onClear = actions.clearHistory,
            onDeleteEntries = actions.deleteHistoryEntries,
            onHideEntries = actions.setHistoryHidden,
            onBack = actions.closeHistory,
            onSave = actions.setHistorySaved,
            colours = historyColours,
        )
    }

    state.preview?.let { preview ->
        // An archive is a place, not a dialog: it opens full screen, named after itself, and
        // its folders are walked without extracting anything.
        if (preview.kind == com.engemaa.fileflow.core.model.PreviewKind.ARCHIVE &&
            preview.entries.isNotEmpty()
        ) {
            com.engemaa.fileflow.feature.browser.pages.ArchiveFolderScreen(
                state = preview,
                onOpenFolder = actions.openArchiveFolder,
                onUp = actions.archiveUp,
                onClose = actions.dismissPreview,
                onExtract = actions.extractPreviewed,
                onOpenFile = actions.openArchiveEntry,
                onCrc = actions.testArchiveCrc,
                onSha = actions.testArchiveSha,
            )
        } else {
            PreviewDialog(
                state = preview,
                onDismiss = actions.dismissPreview,
                onOpenFolder = actions.openArchiveFolder,
                onUp = actions.archiveUp,
                onExtract = actions.extractPreviewed,
            )
        }
    }

    if (state.tagsSheetOpen) {
        AllTagsDialog(
            tags = state.everyTag,
            here = state.allTags.toSet(),
            active = state.tagFilter,
            onSelect = { tag ->
                actions.setTagFilter(tag)
                actions.closeAllTags()
            },
            onDismiss = actions.closeAllTags,
        )
    }

    if (state.selectionTags) {
        SelectionTagDialog(
            tags = state.tags.allTags,
            picked = state.picked.size,
            onApply = actions.tagSelection,
            onDismiss = actions.closeSelectionTags,
        )
    }

    if (state.selectionListOpen) {
        SelectionListDialog(
            picked = state.picked.values.toList(),
            onRemove = actions.removeFromSelection,
            onClear = actions.clearSelection,
            onDismiss = actions.closeSelectionList,
        )
    }

    state.secretUnlockFor?.let { id ->
        val name = state.secretFolders.firstOrNull { it.id == id }?.name.orEmpty()
        UnlockSecretDialog(
            name = name,
            onSubmit = actions.submitSecretPassphrase,
            onDismiss = actions.cancelSecretUnlock,
        )
    }

    state.secretPick?.let { folders ->
        com.engemaa.fileflow.feature.browser.dialogs.HideFolderPickerDialog(
            folders = folders,
            currentName = state.currentName,
            onPick = actions.pickSecretFolder,
            onDismiss = actions.cancelSecretPick,
        )
    }

    if (state.secretAsk) {
        HideFolderDialog(
            // The folder he picked, or the one on screen when he picked that.
            folderName = state.secretTarget?.name ?: state.currentName,
            parentFiles = state.secretParentFiles,
            onHide = actions.confirmHideSecret,
            onDismiss = actions.cancelHideSecret,
        )
    }

    state.addFilesPicker?.let { picker ->
        AddFilesPickerDialog(
            picker = picker,
            onOpenFolder = actions.pickerOpenFolder,
            onUp = actions.pickerUp,
            onToggle = actions.pickerToggle,
            onAdd = actions.pickerAdd,
            onDismiss = actions.pickerCancel,
        )
    }

    if (state.collectionsOpen) {
        CollectionsDialog(
            collections = state.collections,
            onOpen = actions.viewCollection,
            onCreate = actions.createCollection,
            onSetFolder = actions.setCollectionFolder,
            onDelete = actions.deleteCollection,
            onDismiss = actions.closeCollections,
            startFolder = state.folderId,
            onAddFiles = actions.startAddFilesToCollection,
        )
    }

    val addSelection = state.addSelectionToCollection
    if (state.addToCollectionTarget != null || addSelection) {
        val target = state.addToCollectionTarget
        AddToCollectionDialog(
            fileName = if (addSelection) {
                state.selectedFiles.size.toString() + " selected"
            } else {
                target?.name.orEmpty()
            },
            collections = state.collections,
            onPick = actions.addToCollection,
            onDismiss = actions.cancelAddToCollection,
            onCreateAndAdd = actions.createCollectionAndAdd,
        )
    }

    state.tagTarget?.let { target ->
        TagDialog(
            file = target,
            assignment = state.tags,
            onToggleTag = { tag, present -> actions.setTag(tag, present) },
            onDismiss = actions.closeTagSheet,
        )
    }

    state.iconTarget?.let { target ->
        IconPickerDialog(
            file = target,
            overrides = state.iconOverrides,
            onItemIcon = actions.setItemIcon,
            onExtensionIcon = actions.setExtensionIcon,
            onDismiss = actions.closeIconPicker,
        )
    }

    // A tool opened as a page takes the whole screen, the way the history page does: the
    // sheet is where a tool is chosen, the page is where its result is read.
    val fullTool = state.tools?.fullTool

    if (fullTool != null && state.tools != null) {
        ToolFullScreen(
            tool = fullTool,
            state = state.tools,
            hashSearch = state.hashSearch,
            files = state.items.filterNot { it.isDirectory },
            folderPath = state.crumbs.joinToString(" / ") { crumb ->
                if (crumb.id == state.deviceStorageRootId) storageRootWord else crumb.name
            },
            storageRootWord = storageRootWord,
            deviceStorageRootId = state.deviceStorageRootId,
            onPickFile = actions.runChecksumFor,
            onCopyChecksum = actions.copyChecksum,
            onCopyChecksumSha1 = actions.copyChecksumSha1,
            onHashQuery = actions.setHashQuery,
            onHashSearch = actions.searchByHash,
            onHashSearchWhole = actions.searchByHashEverywhere,
            onHashDismissOffer = actions.dismissHashOffer,
            onToggleComparePick = actions.toggleComparePick,
            onRunCompare = actions.openCompareFor,
            onScope = actions.setEmptyFolderScope,
            onMinBytes = actions.setLargestMinBytes,
            onRunLargest = actions.runLargestFileScan,
            onRunLargestFull = actions.runLargestFullScan,
            onRunSpace = actions.runStorageScan,
            onRunSpaceFull = actions.runSpaceFullScan,
            onDrillSpace = actions.drillSpace,
            onClimbSpace = actions.climbSpace,
            onToggleSpace = actions.toggleSpace,
            onChooseAllSpace = actions.chooseAllSpace,
            onDeleteChosenSpace = actions.deleteChosenSpace,
            onCompressChosenSpace = actions.compressChosenSpace,
            onToggleLargest = actions.toggleLargestFile,
            onChooseAllLargest = actions.chooseAllLargest,
            onDeleteChosenLargest = actions.deleteChosenLargest,
            onOpenLargest = actions.openLargestFile,
            onRunEmptyFolders = actions.runEmptyFolderScan,
            onRunEmptyFiles = actions.runEmptyFileScan,
            onToggleFolder = actions.toggleEmptyFolder,
            onToggleEmptyFile = actions.toggleEmptyFile,
            onChooseAll = actions.chooseAllEmptyFolders,
            onChooseAllEmptyFiles = actions.chooseAllEmptyFiles,
            onDeleteChosen = actions.deleteChosenEmptyFolders,
            onDeleteChosenEmptyFiles = actions.deleteChosenEmptyFiles,
            onOpenFolder = actions.openEmptyFolder,
            onBack = actions.closeToolFull,
        )
    }

    state.tools?.let { tools ->
        if (tools.fullTool != null) return@let
        ToolsDialog(
            state = tools,
            tools = toolsShown,
            surface = toolsSurface,
            onOpenFull = actions.openToolFull,
            onRun = { tool ->
                when (tool) {
                    // Compare has nothing to scan: its page is the picker, so it opens and waits.
                    BrowserTool.COMPARE -> Unit
                    BrowserTool.CHECKSUMS -> actions.runChecksums()
                    BrowserTool.EMPTY_FOLDERS -> actions.runEmptyFolderScan()
                    BrowserTool.LARGEST -> actions.runLargestFileScan()
                    BrowserTool.DUPLICATES -> actions.runDuplicateScan()
                    BrowserTool.SPACE -> actions.runStorageScan()
                }
            },
            onDeleteEmptyFolders = actions.deleteEmptyFolders,
            onDismiss = actions.closeTools,
        )
    }

    when (val current = dialog) {
        BrowserDialog.NewFolder -> NameDialog(
            title = "New folder",
            initialValue = "",
            confirmLabel = "Create",
            onConfirm = {
                actions.createFolder(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        BrowserDialog.NewFile -> NameDialog(
            title = "New file",
            initialValue = "",
            confirmLabel = "Create",
            hint = "The file starts empty. Give it an extension such as .txt so apps " +
                "know how to open it.",
            onConfirm = {
                actions.createFile(it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        is BrowserDialog.Rename -> NameDialog(
            title = "Rename",
            initialValue = current.file.name,
            confirmLabel = "Rename",
            onConfirm = {
                actions.rename(current.file, it)
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        is BrowserDialog.ConfirmDelete -> DeleteDialog(
            files = current.files,
            onConfirm = {
                actions.delete(current.files)
                dialog = null
            },
            onDismiss = { dialog = null },
        )

        null -> Unit
    }

    state.archivePasswordAsk?.let { archive ->
        ArchivePasswordDialog(
            archiveName = archive.name,
            onConfirm = { password -> actions.extractWithPassword(archive, password) },
            onDismiss = actions.dismissArchivePassword,
        )
    }

    state.pasteConfirm?.let { request ->
        PasteDialog(
            request = request,
            onConfirm = actions.confirmPaste,
            onDismiss = actions.dismissPaste,
            onCompare = { name ->
                // The file coming in is the one the clipboard holds under that name.
                request.files.firstOrNull { it.name == name }?.let(actions.compareClash)
            },
        )
        // Composed after the question it came from, so the comparison is the one on top:
        // a dialog drawn behind the question that opened it would be a dialog he cannot read.
        state.clash?.let { comparison ->
            ClashDialog(
                comparison = comparison,
                onSkip = actions.skipClash,
                onReplace = actions.replaceClash,
                onKeepBoth = actions.keepBoth,
            )
        }
    }

    actionsFor?.let { file ->
        FileActionsSheet(
            file = file,
            canExtract = FileIcons.isArchive(file),
            // The menu follows what this place says it can do: an action that
            // cannot work here is not offered and then refused.
            canRename = state.capabilities.canRename,
            canDelete = state.capabilities.canDelete,
            isFavourite = state.favourites.any { it.id == file.id },
            tracked = file.id in state.watched,
            onToggleTracking = {
                actions.toggleTracking(file)
                actionsFor = null
            },
            onRename = {
                dialog = BrowserDialog.Rename(file)
                actionsFor = null
            },
            onCopy = {
                actions.copy(listOf(file))
                actionsFor = null
            },
            onCut = {
                actions.cut(listOf(file))
                actionsFor = null
            },
            onShare = {
                actions.share(listOf(file))
                actionsFor = null
            },
            onExtract = {
                actions.extract(file)
                actionsFor = null
            },
            onProperties = {
                actions.showProperties(file)
                actionsFor = null
            },
            onIcon = {
                actions.openIconPicker(file)
                actionsFor = null
            },
            onTags = {
                actions.openTagSheet(file)
                actionsFor = null
            },
            onAddToCollection = {
                actions.startAddToCollection(file)
                actionsFor = null
            },
            onPreview = {
                actions.showPreview(file)
                actionsFor = null
            },
            onCopyPath = {
                actions.copyPath(file)
                actionsFor = null
            },
            onToggleFavourite = {
                actions.toggleFavourite(file)
                actionsFor = null
            },
            onDelete = {
                dialog = BrowserDialog.ConfirmDelete(listOf(file))
                actionsFor = null
            },
            onDismiss = { actionsFor = null },
            containerColour = menuSurface ?: opaqueSurface(),
            textColour = menuText ?: MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** The sheet surface with no alpha, so a background picture cannot read through it. */
@Composable
private fun opaqueSurface(): Color {
    val surface = MaterialTheme.colorScheme.surface
    return Color(surface.red, surface.green, surface.blue)
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun MessageState(
    title: String,
    detail: String,
    actions: List<MessageAction>,
) {
    // Two columns: the outer one centres the message when there is room, and the
    // inner one scrolls when there is not. A failed folder carries the system's
    // own error text, which can run to several lines, and the buttons under it
    // are the only way out of the state: they must never be pushed off the edge.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            // Wraps, so two or three ways out of an empty folder do not run off a
            // narrow screen at a large text size.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                actions.forEach { action ->
                    TextButton(onClick = action.onClick) { Text(action.label) }
                }
            }
        }
    }
}

/** One thing the empty or failed state offers to do. */
internal data class MessageAction(val label: String, val onClick: () -> Unit)

/**
 * One band of the frame the list sits in.
 *
 * A band with no colour of its own is a plain column, which is what every screen that has
 * not touched the theme gets. A coloured one also re-points the chrome's own colours at it:
 * the path is drawn in the accent and the counts in a quieter tone, and a dark accent on a
 * dark band was unreadable the moment the frame could be painted.
 */
@Composable
private fun FrameBand(
    colour: Color?,
    content: @Composable ColumnScope.() -> Unit,
) {
    val band = colour
    if (band == null) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
        return
    }
    val scheme = MaterialTheme.colorScheme
    val ink = Color(ThemeText.readable(scheme.onSurface.toArgb(), band.toArgb()))
    val accent = Color(ThemeText.readable(scheme.primary.toArgb(), band.toArgb()))
    val muted = Color(ThemeAccents.mix(ink.toArgb(), band.toArgb(), 0.35))
    MaterialTheme(
        colorScheme = scheme.copy(
            primary = accent,
            onPrimary = Color(ThemeAccents.readableOn(accent.toArgb())),
            onSurface = ink,
            onBackground = ink,
            onSurfaceVariant = muted,
            background = band,
            surface = band,
        ),
    ) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(band),
                content = content,
            )
        }
    }
}

/**
 * A message in the language that is on.
 *
 * The view model has no Context, so it says which line and with what numbers; this is where
 * the line is written, with the plural form that language actually uses for that count.
 */
private fun written(context: android.content.Context, message: Message): String = when (message) {
    is Message.Words -> context.getString(message.id, *message.args.toTypedArray())
    is Message.Count -> context.resources.getQuantityString(
        message.id,
        message.count,
        message.count,
        *message.args.toTypedArray(),
    )
    is Message.Said -> message.text
    is Message.Run -> message.parts.joinToString(message.separator) { written(context, it) }
    is Message.Around -> context.getString(
        message.id,
        *message.parts.map { written(context, it) }.toTypedArray(),
    )
    is Message.Problem -> PatternWords.problem(context, message.problem)
    is Message.Archive -> ArchiveWords.problem(context, message.problem, message.limit)
}
