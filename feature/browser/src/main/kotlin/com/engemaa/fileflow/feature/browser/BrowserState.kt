package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.core.model.FileProperties
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.operations.SearchOutcome
import com.engemaa.fileflow.core.model.FileSorter
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.SortSpec
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.TransferProgress

enum class ViewMode { LIST, GRID }

enum class ClipboardMode { COPY, MOVE }

/** Files copied or cut, waiting to be pasted somewhere else. */
data class Clipboard(val files: List<StorageFile>, val mode: ClipboardMode)

/** One step of the path shown above the list. */
data class Crumb(val id: String, val name: String)

data class BrowserUiState(
    val folderId: String? = null,
    val crumbs: List<Crumb> = emptyList(),
    val items: List<StorageFile> = emptyList(),
    val sort: SortSpec = SortSpec(),
    val viewMode: ViewMode = ViewMode.LIST,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val progress: TransferProgress? = null,
    val errorMessage: String? = null,
    val message: String? = null,
    val selection: Set<String> = emptySet(),
    val selectionMode: Boolean = false,
    val clipboard: Clipboard? = null,
    val capabilities: ProviderCapabilities = ProviderCapabilities(),
    val properties: FileProperties? = null,
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val searchOutcome: SearchOutcome? = null,
    val searching: Boolean = false,
) {
    /** What the list or grid shows, sorted the way the user asked. */
    val visibleItems: List<StorageFile>
        get() = FileSorter.sort(items, sort)

    val selectedFiles: List<StorageFile>
        get() = items.filter { it.id in selection }

    val hasSelection: Boolean get() = selection.isNotEmpty()

    val currentName: String get() = crumbs.lastOrNull()?.name ?: ""

    val searchHits: List<SearchHit> get() = searchOutcome?.hits ?: emptyList()
}

/** Things the screen has to do that only Android can do. */
sealed interface BrowserEvent {
    data class OpenFile(val file: StorageFile) : BrowserEvent

    data class ShareFiles(val uris: List<String>) : BrowserEvent
}
