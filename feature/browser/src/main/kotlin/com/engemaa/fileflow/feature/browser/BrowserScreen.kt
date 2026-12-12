package com.engemaa.fileflow.feature.browser

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.StorageFile

private sealed interface BrowserDialog {
    data object NewFolder : BrowserDialog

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
) {
    val snackbarHostState = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<BrowserDialog?>(null) }
    var actionsFor by remember { mutableStateOf<StorageFile?>(null) }

    BackHandler(enabled = state.selectionMode || state.crumbs.size > 1) {
        if (state.selectionMode) {
            actions.clearSelection()
        } else {
            actions.navigateUp()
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (state.selectionMode) {
                SelectionBar(state = state, actions = actions)
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = state.currentName.ifEmpty { "FileFlow" },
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
                ExtendedFloatingActionButton(
                    onClick = { dialog = BrowserDialog.NewFolder },
                    icon = { Icon(Icons.Default.CreateNewFolder, contentDescription = null) },
                    text = { Text("New folder") },
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            if (state.searchActive) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = actions.updateSearchQuery,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        placeholder = { Text("Search in " + state.currentName) },
                    )
                    IconButton(onClick = actions.closeSearch) {
                        Icon(Icons.Default.Close, contentDescription = "Close search")
                    }
                }
            } else {
                Breadcrumbs(crumbs = state.crumbs, onCrumbClick = actions.openCrumb)
            }

            if (header != null) {
                header()
            }

            // One compact bar above the list: search, favourites, sort. It
            // scrolls sideways rather than wrapping or dropping controls.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(onClick = actions.openSearch) {
                    Icon(Icons.Default.Search, contentDescription = "Search")
                }
                state.favourites.forEach { favourite ->
                    TextButton(onClick = { actions.openFolderById(favourite.id, favourite.name) }) {
                        Text(favourite.name)
                    }
                }
                SortMenu(
                    sort = state.sort,
                    onFieldSelected = actions.setSortField,
                    onToggleDirection = actions.toggleSortDirection,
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
                    .weight(1f),
            ) {
                when {
                    state.searchActive && state.searchQuery.isNotBlank() -> SearchResults(
                        hits = state.searchHits,
                        summary = state.searchOutcome?.summary() ?: "Scanning",
                        searching = state.searching,
                        onOpen = actions.openSearchHit,
                    )

                    state.isLoading -> CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                    )

                    state.errorMessage != null && state.items.isEmpty() -> MessageState(
                        title = "This folder cannot be opened",
                        detail = state.errorMessage,
                        actionLabel = "Try again",
                        onAction = actions.refresh,
                    )

                    state.items.isEmpty() -> MessageState(
                        title = "This folder is empty",
                        detail = "Create a folder or copy files here from another folder.",
                        actionLabel = null,
                        onAction = {},
                    )

                    state.viewMode == ViewMode.LIST -> FileList(
                        items = state.visibleItems,
                        selection = state.selection,
                        onOpen = actions.openItem,
                        onMore = { actionsFor = it },
                        manualMode = state.sort.field == SortField.MANUAL,
                        onMove = actions.moveItem,
                    )

                    else -> FileGrid(
                        items = state.visibleItems,
                        selection = state.selection,
                        onOpen = actions.openItem,
                        onMore = { actionsFor = it },
                    )
                }
            }
        }
    }

    state.properties?.let { properties ->
        PropertiesDialog(properties = properties, onDismiss = actions.dismissProperties)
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
    actionLabel: String?,
    onAction: () -> Unit,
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
        if (actionLabel != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
