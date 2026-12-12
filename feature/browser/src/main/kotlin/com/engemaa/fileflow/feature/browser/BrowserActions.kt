package com.engemaa.fileflow.feature.browser

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.engemaa.fileflow.core.model.FileIconKey
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.model.StorageFile

/**
 * Everything the screen can ask for, in one object, so the screen itself stays
 * a pure function of state and has no reference to the view model.
 */
class BrowserActions(
    val openItem: (StorageFile) -> Unit,
    val enterSelectionMode: () -> Unit,
    val selectAll: () -> Unit,
    val clearSelection: () -> Unit,
    val setViewMode: (ViewMode) -> Unit,
    val setSortField: (SortField) -> Unit,
    val toggleSortDirection: () -> Unit,
    val refresh: () -> Unit,
    val navigateUp: () -> Boolean,
    val openCrumb: (Crumb) -> Unit,
    val createFolder: (String) -> Unit,
    val createFile: (String) -> Unit,
    val rename: (StorageFile, String) -> Unit,
    val delete: (List<StorageFile>) -> Unit,
    val copy: (List<StorageFile>) -> Unit,
    val cut: (List<StorageFile>) -> Unit,
    val paste: () -> Unit,
    val share: (List<StorageFile>) -> Unit,
    val zipSelection: () -> Unit,
    val extract: (StorageFile) -> Unit,
    val showProperties: (StorageFile) -> Unit,
    val dismissProperties: () -> Unit,
    val cancelOperation: () -> Unit,
    val toggleFavourite: (StorageFile) -> Unit,
    val moveItem: (Int, Int) -> Unit,
    val openFolderById: (String, String) -> Unit,
    val closeSearch: () -> Unit,
    val updateSearchQuery: (String) -> Unit,
    val openSearchHit: (SearchHit) -> Unit,
    val openIconPicker: (StorageFile) -> Unit,
    val closeIconPicker: () -> Unit,
    val setItemIcon: (FileIconKey?) -> Unit,
    val setExtensionIcon: (FileIconKey?) -> Unit,
    val openTools: () -> Unit,
    val closeTools: () -> Unit,
    val runChecksums: () -> Unit,
    val runEmptyFolderScan: () -> Unit,
    val runLargestFileScan: () -> Unit,
    val deleteEmptyFolders: () -> Unit,
    val dismissMessage: () -> Unit,
    val dismissError: () -> Unit,
)

@Composable
fun rememberBrowserActions(viewModel: BrowserViewModel): BrowserActions = remember(viewModel) {
    BrowserActions(
        openItem = viewModel::onFileClicked,
        enterSelectionMode = viewModel::enterSelectionMode,
        selectAll = viewModel::selectAll,
        clearSelection = viewModel::clearSelection,
        setViewMode = viewModel::setViewMode,
        setSortField = viewModel::setSortField,
        toggleSortDirection = viewModel::toggleSortDirection,
        refresh = viewModel::refresh,
        navigateUp = viewModel::navigateUp,
        openCrumb = viewModel::openCrumb,
        createFolder = viewModel::createFolder,
        createFile = viewModel::createFile,
        rename = viewModel::rename,
        delete = viewModel::delete,
        copy = viewModel::copyFiles,
        cut = viewModel::cutFiles,
        paste = viewModel::paste,
        share = viewModel::share,
        zipSelection = { viewModel.zipSelection() },
        extract = viewModel::extractArchive,
        showProperties = viewModel::showProperties,
        dismissProperties = viewModel::dismissProperties,
        cancelOperation = viewModel::cancelOperation,
        toggleFavourite = viewModel::toggleFavourite,
        moveItem = viewModel::moveItem,
        openFolderById = viewModel::openFolderById,
        closeSearch = viewModel::closeSearch,
        updateSearchQuery = viewModel::updateSearchQuery,
        openSearchHit = viewModel::openSearchHit,
        openIconPicker = viewModel::openIconPicker,
        closeIconPicker = viewModel::closeIconPicker,
        setItemIcon = viewModel::setItemIcon,
        setExtensionIcon = viewModel::setExtensionIcon,
        openTools = viewModel::openTools,
        closeTools = viewModel::closeTools,
        runChecksums = viewModel::runChecksums,
        runEmptyFolderScan = viewModel::runEmptyFolderScan,
        runLargestFileScan = viewModel::runLargestFileScan,
        deleteEmptyFolders = viewModel::deleteEmptyFolders,
        dismissMessage = viewModel::dismissMessage,
        dismissError = viewModel::dismissError,
    )
}
