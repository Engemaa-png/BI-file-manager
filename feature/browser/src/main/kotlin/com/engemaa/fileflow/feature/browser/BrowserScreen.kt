package com.engemaa.fileflow.feature.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.StorageFile

private sealed interface BrowserDialog {
    data object NewFolder : BrowserDialog

    data object NewFile : BrowserDialog

    data class Rename(val file: StorageFile) : BrowserDialog

    data class ConfirmDelete(val files: List<StorageFile>) : BrowserDialog
}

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
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<BrowserDialog?>(null) }
    var actionsFor by remember { mutableStateOf<StorageFile?>(null) }
    var barExpanded by remember { mutableStateOf(false) }
    var createMenuOpen by remember { mutableStateOf(false) }

    BackHandler(
        enabled = state.selectionMode || state.searchQuery.isNotEmpty() || state.crumbs.size > 1,
    ) {
        when {
            state.selectionMode -> actions.clearSelection()
            // Back ends a search before it leaves the folder.
            state.searchQuery.isNotEmpty() -> {
                barExpanded = false
                actions.closeSearch()
            }

            else -> actions.navigateUp()
        }
    }

    LaunchedEffect(state.message) {
        val message = state.message
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            actions.dismissMessage()
        }
    }

    LaunchedEffect(state.errorMessage) {
        val error = state.errorMessage
        if (error != null) {
            snackbarHostState.showSnackbar(error)
            actions.dismissError()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = containerColor,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (state.selectionMode) {
                SelectionBar(state = state, actions = actions)
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = state.currentName.ifEmpty { "Catfe" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { actions.navigateUp() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Up one folder",
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                actions.setViewMode(
                                    if (state.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST,
                                )
                            },
                        ) {
                            if (state.viewMode == ViewMode.LIST) {
                                Icon(Icons.Default.GridView, contentDescription = "Switch to grid")
                            } else {
                                Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = "Switch to list")
                            }
                        }
                        IconButton(onClick = actions.enterSelectionMode) {
                            Icon(Icons.Default.SelectAll, contentDescription = "Select files")
                        }
                        IconButton(onClick = actions.openHistory) {
                            Icon(Icons.Default.History, contentDescription = "History")
                        }
                        IconButton(onClick = actions.openCollections) {
                            Icon(
                                Icons.Default.CollectionsBookmark,
                                contentDescription = "Collections",
                            )
                        }
                        IconButton(onClick = actions.openTools) {
                            Icon(Icons.Default.Handyman, contentDescription = "Tools")
                        }
                        IconButton(onClick = actions.refresh) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                        }
                        if (state.clipboard != null) {
                            IconButton(onClick = actions.paste) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Paste here")
                            }
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!state.selectionMode && state.capabilities.canCreateDirectory) {
                Box {
                    ExtendedFloatingActionButton(
                        onClick = { createMenuOpen = true },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        text = { Text("New") },
                    )
                    DropdownMenu(
                        expanded = createMenuOpen,
                        onDismissRequest = { createMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("New folder") },
                            leadingIcon = {
                                Icon(Icons.Default.CreateNewFolder, contentDescription = null)
                            },
                            onClick = {
                                createMenuOpen = false
                                dialog = BrowserDialog.NewFolder
                            },
                        )
                        if (state.capabilities.canWrite) {
                            DropdownMenuItem(
                                text = { Text("New file") },
                                leadingIcon = {
                                    Icon(Icons.Default.NoteAdd, contentDescription = null)
                                },
                                onClick = {
                                    createMenuOpen = false
                                    dialog = BrowserDialog.NewFile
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
            Breadcrumbs(crumbs = state.crumbs, onCrumbClick = actions.openCrumb)

            if (header != null) {
                header()
            }

            ControlBar(
                expanded = barExpanded,
                onExpandedChange = { expanded ->
                    barExpanded = expanded
                    // Collapsing puts the list back, so the search it was
                    // holding goes with it.
                    if (!expanded) actions.closeSearch()
                },
                query = state.searchQuery,
                onQueryChange = actions.updateSearchQuery,
                folderName = state.currentName,
                favourites = state.favourites,
                onOpenFavourite = { favourite ->
                    actions.openFolderById(favourite.id, favourite.name)
                },
                sort = state.sort,
                onFieldSelected = actions.setSortField,
                onToggleDirection = actions.toggleSortDirection,
            )

            if (state.allTags.isNotEmpty()) {
                TagFilterRow(
                    tags = state.allTags,
                    active = state.tagFilter,
                    onSelect = actions.setTagFilter,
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
                            text = state.progressLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = actions.cancelOperation) {
                            Text("Cancel")
                        }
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
                    state.searchQuery.isNotBlank() -> SearchResults(
                        hits = state.searchHits,
                        summary = state.searchOutcome?.summary() ?: "Scanning",
                        searching = state.searching,
                        onOpen = actions.openSearchHit,
                        iconFor = state::iconFor,
                        kind = state.searchKind,
                        onKindSelected = actions.setSearchKind,
                    )

                    state.isLoading -> CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                    )

                    state.errorMessage != null && state.items.isEmpty() -> MessageState(
                        title = "This folder cannot be opened",
                        detail = state.errorMessage,
                        actions = listOf(MessageAction("Try again", actions.refresh)),
                    )

                    state.items.isEmpty() -> MessageState(
                        title = "This folder is empty",
                        detail = "Make something here, or paste what you copied.",
                        actions = buildList {
                            if (state.capabilities.canCreateDirectory) {
                                add(MessageAction("New folder") { dialog = BrowserDialog.NewFolder })
                            }
                            if (state.capabilities.canWrite) {
                                add(MessageAction("New file") { dialog = BrowserDialog.NewFile })
                            }
                        },
                    )

                    state.viewMode == ViewMode.LIST -> FileList(
                        items = state.visibleItems,
                        selection = state.selection,
                        onOpen = actions.openItem,
                        onMore = { actionsFor = it },
                        manualMode = state.sort.field == SortField.MANUAL,
                        onMove = actions.moveItem,
                        iconFor = state::iconFor,
                    )

                    else -> FileGrid(
                        items = state.visibleItems,
                        selection = state.selection,
                        onOpen = actions.openItem,
                        onMore = { actionsFor = it },
                        iconFor = state::iconFor,
                        manualMode = state.sort.field == SortField.MANUAL,
                        onMove = actions.moveItem,
                    )
                }
            }
        }
    }

    state.properties?.let { properties ->
        PropertiesDialog(properties = properties, onDismiss = actions.dismissProperties)
    }

    state.diff?.let { diff ->
        DiffDialog(
            firstName = diff.firstName,
            secondName = diff.secondName,
            lines = diff.lines,
            onDismiss = actions.dismissDiff,
        )
    }

    if (state.batchRenameOpen) {
        BatchRenameDialog(
            files = state.selectedFiles,
            onApply = actions.applyBatchRename,
            onDismiss = actions.closeBatchRename,
        )
    }

    if (state.historyOpen) {
        HistoryDialog(
            history = state.history,
            onUndo = actions.undoOperation,
            onClear = actions.clearHistory,
            onDismiss = actions.closeHistory,
        )
    }

    state.preview?.let { preview ->
        PreviewDialog(state = preview, onDismiss = actions.dismissPreview)
    }

    if (state.collectionsOpen) {
        CollectionsDialog(
            collections = state.collections,
            onOpen = actions.viewCollection,
            onCreate = actions.createCollection,
            onDelete = actions.deleteCollection,
            onDismiss = actions.closeCollections,
        )
    }

    state.openCollection?.let { collection ->
        CollectionContentsDialog(
            collection = collection,
            staleKeys = state.missingEntries,
            onOpenEntry = actions.openCollectionEntry,
            onRemoveEntry = actions.removeFromCollection,
            onRemoveMissing = actions.removeMissingEntries,
            onDismiss = actions.closeCollection,
        )
    }

    state.addToCollectionTarget?.let { target ->
        AddToCollectionDialog(
            fileName = target.name,
            collections = state.collections,
            onPick = actions.addToCollection,
            onDismiss = actions.cancelAddToCollection,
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

    state.tools?.let { tools ->
        ToolsDialog(
            state = tools,
            onChecksums = actions.runChecksums,
            onEmptyFolders = actions.runEmptyFolderScan,
            onLargestFiles = actions.runLargestFileScan,
            onDuplicates = actions.runDuplicateScan,
            onSpace = actions.runStorageScan,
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

    actionsFor?.let { file ->
        FileActionsDialog(
            file = file,
            canExtract = FileIcons.isArchive(file),
            isFavourite = state.favourites.any { it.id == file.id },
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
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionBar(state: BrowserUiState, actions: BrowserActions) {
    TopAppBar(
        title = { Text(state.selection.size.toString() + " selected") },
        navigationIcon = {
            IconButton(onClick = actions.clearSelection) {
                Icon(Icons.Default.Close, contentDescription = "Clear selection")
            }
        },
        actions = {
            IconButton(onClick = { actions.copy(state.selectedFiles) }) {
                Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
            }
            IconButton(onClick = { actions.cut(state.selectedFiles) }) {
                Icon(Icons.Default.ContentCut, contentDescription = "Cut")
            }
            IconButton(onClick = { actions.compareSelection() }) {
                Icon(Icons.Default.CompareArrows, contentDescription = "Compare two text files")
            }
            IconButton(onClick = { actions.openBatchRename() }) {
                Icon(Icons.Default.DriveFileRenameOutline, contentDescription = "Rename by pattern")
            }
            IconButton(onClick = { actions.zipSelection() }) {
                Icon(Icons.Default.FolderZip, contentDescription = "Create ZIP")
            }
            IconButton(onClick = { actions.share(state.selectedFiles) }) {
                Icon(Icons.Default.Share, contentDescription = "Share")
            }
            IconButton(onClick = { actions.delete(state.selectedFiles) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
            IconButton(onClick = actions.selectAll) {
                Icon(Icons.Default.Check, contentDescription = "Select all")
            }
        },
    )
}

@Composable
private fun MessageState(
    title: String,
    detail: String,
    actions: List<MessageAction>,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEach { action ->
                TextButton(onClick = action.onClick) { Text(action.label) }
            }
        }
    }
}

/** One thing the empty or failed state offers to do. */
internal data class MessageAction(val label: String, val onClick: () -> Unit)
