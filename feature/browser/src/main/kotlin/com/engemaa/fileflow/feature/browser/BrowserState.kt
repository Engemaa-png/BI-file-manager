package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.feature.browser.ports.ArchiveExtractSetup

import com.engemaa.fileflow.core.index.RevalidationVerdict
import com.engemaa.fileflow.core.model.SearchNote
import com.engemaa.fileflow.core.model.SearchSummary
import com.engemaa.fileflow.core.model.FileProperties
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexSearchRules
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.operations.SearchOutcome
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.DiffKind
import com.engemaa.fileflow.core.model.DiffLine
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.ClashComparison
import com.engemaa.fileflow.core.model.JournalEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.PreviewKind
import com.engemaa.fileflow.core.model.PreviewRules
import com.engemaa.fileflow.core.secret.SecretFolder
import com.engemaa.fileflow.feature.browser.search.SavedSearch
import com.engemaa.fileflow.feature.browser.search.SearchQuery
import com.engemaa.fileflow.core.model.FileSorter
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.IconRules
import com.engemaa.fileflow.core.model.TagAssignment
import com.engemaa.fileflow.core.model.TagRules
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.model.SortSpec
import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.TransferProgress
import com.engemaa.fileflow.core.model.formatSize
import androidx.annotation.StringRes
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.bin.BinSummary
import com.engemaa.fileflow.feature.browser.dialogs.ArchiveConflictRequest
import com.engemaa.fileflow.feature.browser.dialogs.PreviewState
import com.engemaa.fileflow.feature.browser.search.SearchScope
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.feature.browser.ports.DetailSettings
import com.engemaa.fileflow.feature.browser.ports.Favourite
import com.engemaa.fileflow.feature.browser.ports.PlannedFile
import com.engemaa.fileflow.feature.browser.ports.WatchState

enum class ViewMode { LIST, GRID }

enum class ClipboardMode { COPY, MOVE }

/** Files copied or cut, waiting to be pasted somewhere else. */
data class Clipboard(val files: List<StorageFile>, val mode: ClipboardMode)

/** One step of the path shown above the list. */
/**
 * Why a place did not open the folder it was saved to open.
 *
 * The reason is a fact, not a sentence: the screen words it, because only the screen knows
 * which language is on. A silent fall back to the top folder is what made a working server
 * look broken.
 */
enum class StartNotice(@StringRes val messageRes: Int) {
    /** The saved folder is gone from the server. */
    FOLDER_MISSING(R.string.start_folder_missing),

    /** The saved path is outside the account's home, where the browser cannot reach. */
    OUTSIDE_HOME(R.string.start_folder_outside_home),

    /** The server would not say where the account starts, so the top of the server is open. */
    HOME_GUESSED(R.string.start_home_guessed),
}

/** A folder a typed path could mean: where it is, what it is called and how to open it. */
data class PathSuggestion(
    val id: String,
    val name: String,
    /** The trail to it, for the line under the name. Folders, not names: the screen words them. */
    val trail: List<Crumb>,
)

/** One watched file and what became of it, for the screen to word. */
data class WatchNotice(val name: String, val state: WatchState)

data class Crumb(val id: String, val name: String)

/**
 * What the tools sheet is showing.
 *
 * [running] names the tool that is working; [lines] is its plain result text;
 * [emptyFolders] is kept separately because those can be deleted from the
 * sheet instead of only being read.
 */
/** How far the empty-folder scan looks: the folders he can see, or everything under them. */
enum class EmptyFolderScope { THIS_FOLDER, EVERYTHING }

/** One folder in the space scan: what it is called, how much it holds, how many files. */
data class FolderSpace(
    val name: String,
    val bytes: Long,
    val files: Int,
    /** The folder itself, so a row can be opened, ticked and deleted. */
    val id: String? = null,
    val parentId: String? = null,
    val providerId: String = "",
    /** The way down to it, when the full scan found it below the folder he is in. */
    val trail: List<String> = emptyList(),
)

/**
 * One file in the largest-files scan: what it is called, how big it is, and where it is.
 *
 * The id is here because a row is something he can act on now, not only read: the file he
 * picked has to be the file that gets deleted.
 */
data class LargestFileView(
    val id: String,
    val name: String,
    val bytes: Long,
    /** The folders between the scan's root and the file, outermost first. */
    val trail: List<String> = emptyList(),
    /** The folder it actually sits in, so a delete puts it back where it came from. */
    val parentId: String? = null,
    /** The storage it was found on, so acting on the row reaches the same provider. */
    val providerId: String = "",
)

/** One set of identical files: the name they share, how many copies, and how big each is. */
data class DuplicateGroupView(val name: String, val copies: Int, val bytes: Long)

data class ToolsState(
    val running: String? = null,
    val lines: List<String> = emptyList(),
    val emptyFolders: List<com.engemaa.fileflow.core.operations.EmptyFolder> = emptyList(),
    val error: String? = null,
    /** Folders by size, ready for the treemap. Empty when there is nothing to draw. */
    val treemap: List<Pair<String, Long>> = emptyList(),
    /**
     * What the space scan found, as facts.
     *
     * Counts and sizes rather than finished sentences: the screen words them, because only it
     * knows which language is on, and "1 files" is what a sentence built here looks like.
     */
    val space: List<FolderSpace> = emptyList(),
    val spaceTotalBytes: Long? = null,
    val spaceStoppedEarly: Boolean = false,
    /** Whether the numbers on screen came from the full scan rather than this folder. */
    val spaceDeep: Boolean = false,
    /** The folder the numbers are about, when he has drilled into one; null at the top. */
    val spaceRoot: StorageFile? = null,
    /** The folders he ticked to delete or compress, by id. */
    val spaceChosen: Set<String> = emptySet(),
    /** What the duplicate scan found, as facts. */
    val duplicates: List<DuplicateGroupView> = emptyList(),
    val duplicateWastedBytes: Long? = null,
    /** What the empty-folder scan found, as facts. A null count means it has not run. */
    val emptyFolderCount: Int? = null,
    /**
     * Where that scan started, as the trail of folders it was run on.
     *
     * Kept because the scan can finish after he has walked somewhere else, and each row's
     * trail is read from where the scan began, not from where he is now.
     */
    val emptyFolderRoot: List<Crumb> = emptyList(),
    val emptyFoldersStoppedEarly: Boolean = false,
    /** What the largest-files scan found, as facts. Null entries seen means it has not run. */
    val largest: List<LargestFileView> = emptyList(),
    val largestEntriesSeen: Int? = null,
    val largestStoppedEarly: Boolean = false,
    /** Whether that scan walked everything under the folder, or only looked in it. */
    val largestDeep: Boolean = false,
    /** The largest files he ticked, by id. Only these are deleted. */
    val largestChosen: Set<String> = emptySet(),
    /** What the empty-files half of the empty-folder tool found. Null count means not run. */
    val emptyFiles: List<com.engemaa.fileflow.core.operations.EmptyFile> = emptyList(),
    val emptyFileCount: Int? = null,
    val emptyFileChosen: Set<String> = emptySet(),
    val emptyFilesStoppedEarly: Boolean = false,
    /** Whether the empty-folder scan looks only at the folders he can see. */
    val scope: EmptyFolderScope = EmptyFolderScope.EVERYTHING,
    /** The size he typed for the largest-files tool, in bytes. Zero means every size. */
    val minBytes: Long = 0L,
    /** The one file whose fingerprint he asked for, and the fingerprint when it is ready. */
    val checksumFile: StorageFile? = null,
    val checksum: String? = null,
    /** The same file's SHA-1, which he asked to see beside the SHA-256. */
    val checksumSha1: String? = null,
    /** The files ticked in the compare tool's picker, by id, in the order they were picked. */
    val comparePicked: Set<String> = emptySet(),
    /** What he typed into the search by fingerprint. */
    val hashQuery: String = "",
    /** The files in this folder whose fingerprint starts with what he typed. */
    val hashMatches: List<StorageFile> = emptyList(),
    /** How many files were hashed to answer it, and whether it has been asked at all. */
    val hashScanned: Int? = null,
    /**
     * Whether he should be asked to search the whole device.
     *
     * He asked for the search to look nearby first, and to ask before hashing the whole
     * phone: it is slow, and the answer he wants is usually a few folders away.
     */
    val hashOfferWhole: Boolean = false,
    /** Whether the wide search was the one that answered, so the line can say so. */
    val hashWhole: Boolean = false,
    /** The empty folders he ticked, by id. Only these are deleted. */
    val emptyChosen: Set<String> = emptySet(),
    /** The tool opened full screen, or null while the sheet is what is showing. */
    val fullTool: BrowserTool? = null,
)

/**
 * Picking files for a collection from inside the app.
 *
 * A collection needed files to be found in the list first, which meant walking to the
 * folder, picking, and coming back. This is a walk of its own, opened from the collection,
 * that ends by putting what was ticked into it.
 */
data class AddFilesPicker(
    val collectionId: String,
    val folderId: String,
    val crumbs: List<Crumb>,
    val items: List<StorageFile> = emptyList(),
    val picked: Set<String> = emptySet(),
) {
    val pickedFiles: List<StorageFile> get() = items.filter { it.id in picked }
}

/** An undo that can still be taken back, and when it was done. */
data class RedoOffer(
    val operation: LoggedOperation,
    val undoneAt: Long,
)

/** What is left of a selection once the storage has been asked about each file. */
data class SettledSelection(
    val live: List<StorageFile>,
    val gone: Int,
)

/** How many folders and how many files sit directly inside a folder. */
data class FolderTally(val folders: Int, val files: Int)

/**
 * A fingerprint search that outlives the screen that started it.
 *
 * He asked for this: a bar that says it is searching, the work kept running in the background,
 * the bar shown on the main screen, and the result still there to open when it lands instead of
 * the search vanishing with the page it was started from.
 */
data class HashSearch(
    val query: String,
    val wholeDevice: Boolean,
    /** How many files have been hashed so far, so the bar can say it is moving. */
    val hashed: Int = 0,
    val running: Boolean = true,
    /** How many files matched. Only meaningful once [running] is false. */
    val found: Int = 0,
    /**
     * Whether the search ran out of its allowance rather than reaching the end.
     *
     * A search that stops at a cap and a search that finished with nothing look the same from
     * the outside, and he read it as the search giving up. The bar says which one it was, and
     * offers the way on.
     */
    val stoppedShort: Boolean = false,
    /** How many files this search is allowed to hash before it stops and offers to carry on. */
    val allowance: Int = 0,
    /** The files it matched, kept so carrying on adds to them instead of starting over. */
    val matches: List<StorageFile> = emptyList(),
)

/** One picked file, and the folder it was in when he picked it. */
data class PickedFile(
    val file: StorageFile,
    val folderPath: String,
)

data class BrowserUiState(
    /**
     * A paste waiting for his yes, with what it would do to each file.
     *
     * It is here rather than in the screen because the files and the destination both live
     * in this state: a copy of them in the screen would be a second answer to the same
     * question, and the two would drift.
     */
    val pasteConfirm: PasteConfirm? = null,
    /** A protected archive waiting for its password. */
    val archivePasswordAsk: StorageFile? = null,
    /** The file inside the archive whose password is being asked for, if any. */
    val entryPasswordAsk: String? = null,

    /** The archive waiting for the answers on the extraction screen. */
    val archiveExtractSetup: StorageFile? = null,

    /** Set when an extraction passed his size limit and he has to choose. */
    val extractionLimitAsk: ExtractionLimitAsk? = null,

    /** Where an extraction is to land, when he chose a folder other than the one he is in. */
    val archiveExtractDestination: ArchiveDestination? = null,

    /** The folder tree open in the picker, or null when the picker is shut. */
    val archiveFolderPick: ArchiveFolderPick? = null,

    /** Names that are already in the destination, waiting for one answer before anything runs. */
    val archiveConflictAsk: ArchiveConflictAsk? = null,

    /** Originals that may be deleted, once the archive he just made read back as it was written. */
    val archiveDeleteOffer: ArchiveDeleteOffer? = null,
    /** The folders he has open at once, in the order he opened them. */
    val tabs: List<BrowserTab> = emptyList(),
    /** Which of them the list below is showing. */
    val activeTabId: String? = null,
    val folderId: String? = null,
    val crumbs: List<Crumb> = emptyList(),
    /**
     * The root folder, when its name is the app's own word for the phone's storage.
     *
     * The storage root is called "Internal storage" by the module that finds it, in English,
     * because that module has no string resources. When this is set, the path and the tabs
     * say the app's own word for the crumb or tab that sits on this folder, instead of the
     * name the provider gave it.
     */
    val deviceStorageRootId: String? = null,
    val items: List<StorageFile> = emptyList(),
    /** Whether the files whose names begin with a dot are on screen. */
    val showHidden: Boolean = false,
    /** How many folders sit directly inside each folder in the list, by id. */
    val folderCounts: Map<String, FolderTally> = emptyMap(),
    /** How many entries the search that is running has looked at so far. */
    val searchScanned: Int = 0,
    /** Which small details appear under a file name in the list. */
    val detailSettings: DetailSettings = DetailSettings(),
    val sort: SortSpec = SortSpec(),
    val manualOrder: List<String> = emptyList(),
    val viewMode: ViewMode = ViewMode.LIST,
    val isLoading: Boolean = false,
    /** When what is on screen was read, if it came from a kept snapshot. */
    val listingReadAt: Long? = null,
    /** Whether the list on screen is that snapshot rather than a fresh reading. */
    val listingFromCache: Boolean = false,
    /** Whether reading the folder again failed while the snapshot stayed on screen. */
    val listingReadFailed: Boolean = false,
    val isBusy: Boolean = false,
    /** What is running, as the line that names it; the screen writes it. */
    @androidx.annotation.StringRes
    val operationLabel: Int? = null,

    /** The one word that line needs, when it has a hole in it: a format's name, for one. */
    val operationLabelArg: String? = null,
    val progress: TransferProgress? = null,
    val errorMessage: String? = null,

    /** What was running when it failed, so the failure can say whose it was. */
    @androidx.annotation.StringRes
    val errorLabelRes: Int? = null,

    /**
     * What kind of failure it was, when the message came from a storage call.
     *
     * The screen words the kind, because only the screen knows the language; [errorMessage]
     * stays as the fallback for a failure that has no better name.
     */
    val errorKind: StorageErrorKind? = null,
    val message: Message? = null,

    /** A message that is a fact about a result, said in the phone's language. */
    val messageVerdict: RevalidationVerdict? = null,

    /** Why a saved starting folder did not open, said in the phone's language. */
    val startNotice: StartNotice? = null,

    /** The files in this place he follows, by id, so the details sheet can offer to stop. */
    val watched: Set<String> = emptySet(),
    /** Everything followed, with its log, for the page that holds them. */
    val tracking: List<com.engemaa.fileflow.feature.browser.ports.WatchedFile> = emptyList(),
    /** Whether that page is open. */
    val trackingOpen: Boolean = false,

    /** What became of them since he picked them, said on screen once the place is open. */
    val watchNotices: List<WatchNotice> = emptyList(),

    /** An undo that just happened, for the screen to say in the language that is on. */
    val undoneNotice: Boolean = false,
    /** The undo he can take back, for five minutes after he undid it. */
    val redoOffer: RedoOffer? = null,

    /** Folders the typed path could mean, offered while he types. */
    val pathSuggestions: List<PathSuggestion> = emptyList(),

    /** A typed path that leads nowhere, for the screen to say in the language that is on. */
    val pathMissing: Boolean = false,
    val selection: Set<String> = emptySet(),
    val selectionMode: Boolean = false,
    /**
     * The files he has picked, each with the folder it was in when he picked it.
     *
     * A selection is not a folder's: he can go into another folder and pick more, so the
     * files themselves have to be kept, not only the rows on screen. That is also what lets
     * the list of what is selected show a path for every item.
     */
    val picked: Map<String, PickedFile> = emptyMap(),
    /** Whether the list of what is selected is open. */
    val selectionListOpen: Boolean = false,
    /** The picker adding files to a collection, when it is open. */
    val addFilesPicker: AddFilesPicker? = null,
    /** The folders he has hidden, newest first. */
    val secretFolders: List<SecretFolder> = emptyList(),
    /**
     * Whether the drag handles are shown in the manual arrangement.
     *
     * He arranges, then wants them out of the way: a row of handles on every line is noise
     * once the order is the way he likes it.
     */
    val manualHandles: Boolean = true,
    /** Whether the question that hides the folder on screen is open. */
    val secretAsk: Boolean = false,
    /**
     * The folders on screen, while he is choosing which one to hide.
     *
     * Null when the choice is not being asked. He asked to hide a folder from inside the
     * folder above it instead of having to walk into the one he wants gone first, so the
     * choice comes before the question that names it.
     */
    val secretPick: List<StorageFile>? = null,
    /** The folder he picked to hide, or null for the folder he is standing in. */
    val secretTarget: StorageFile? = null,
    /** The hidden folder waiting for its passphrase, if he has asked to open one. */
    val secretUnlockFor: String? = null,
    /** The files in the folder around this one, which a double tap can name. */
    val secretParentFiles: List<String> = emptyList(),
    /** Whether the question that tags everything picked is open. */
    val selectionTags: Boolean = false,
    /** The hidden folder he has opened, browsed where it lives. */
    val secretOpen: SecretOpen? = null,
    val clipboard: Clipboard? = null,
    val capabilities: ProviderCapabilities = ProviderCapabilities(),
    val properties: FileProperties? = null,
    val favourites: List<Favourite> = emptyList(),
    /** The folders the device already has, offered in the same list and removable. */
    val autoFavourites: List<StorageFile> = emptyList(),
    val searchQuery: String = "",
    /** What he typed, split into words and the filters around them. */
    val searchParsed: SearchQuery.Parsed? = null,
    val searchOutcome: SearchOutcome? = null,
    val searching: Boolean = false,
    /** The questions he asked to keep, oldest first, shown above the results. */
    val savedSearches: List<SavedSearch> = emptyList(),
    val tools: ToolsState? = null,
    /** The fingerprint search in flight, or the one that last landed and is still to be opened. */
    val hashSearch: HashSearch? = null,
    val iconOverrides: IconOverrides = IconOverrides(),
    /** The item whose icon is being chosen, when the picker is open. */
    val iconTarget: StorageFile? = null,
    val tags: TagAssignment = TagAssignment(),
    /** The tag the list is narrowed to, or null for everything. */
    val tagFilter: String? = null,
    /** The item whose tags are being edited, when that sheet is open. */
    val tagTarget: StorageFile? = null,
    /** The sheet holding every tag in the app, which he asked for a button to reach. */
    val tagsSheetOpen: Boolean = false,
    val collections: List<Collection> = emptyList(),
    val collectionsOpen: Boolean = false,
    /** The collection the list is showing, when the list is a collection, not a folder. */
    val collectionPlaceId: String? = null,
    /** Entries whose file is no longer there, keyed by provider and id. */
    val missingEntries: Set<String> = emptySet(),
    /** The item being added to a collection, when that picker is open. */
    val addToCollectionTarget: StorageFile? = null,
    /** True while the dialog is open to add the whole selection rather than one file. */
    val addSelectionToCollection: Boolean = false,
    val preview: PreviewState? = null,
    val history: List<LoggedOperation> = emptyList(),
    /** Operations the journal knows about that did not simply succeed. */
    val unfinishedOperations: List<JournalEntry> = emptyList(),

    /** The two files behind a name that is taken, while he decides about them. */
    val clash: ClashComparison? = null,
    val historyOpen: Boolean = false,
    /** How many operations the history keeps, and whether it records any. */
    val historyKeep: Int = com.engemaa.fileflow.core.model.OperationLogRules.MAX_ENTRIES,
    val historyRecording: Boolean = true,
    /** The bin's own screen: a place, opened from the side sheet. */
    val binOpen: Boolean = false,
    val binItems: List<BinItem> = emptyList(),
    /** What the bin holds, as facts the screen words in the language that is on. */
    val binSummary: BinSummary = BinSummary(count = 0, heldBytes = 0L, retentionDays = 0),
    /** Notes whose file is gone: those rows say so and offer no restore. */
    val binGone: Set<String> = emptySet(),
    /**
     * An archive the app could not open as its name suggests. Extraction keeps
     * choosing by the extension and only asks which method to try when that fails,
     * so this is what the question is about.
     */
    val extractionRetry: StorageFile? = null,
    val batchRenameOpen: Boolean = false,
    /** What the search results are narrowed to. */
    val searchKind: SearchKind = SearchKind.ALL,
    /** How far the current search reaches. */
    val searchScope: SearchScope = SearchScope.FOLDER,
    /** Which way the search was asked: the indexes first, or one named index. */
    val searchMode: SearchMode = SearchMode.SMART,
    /** The named indexes, as they were when the screen last read them. */
    val indexGroups: List<IndexGroup> = emptyList(),
    /** The index "Scan in" is pointed at, when it is pointed at one. */
    val searchGroupId: String? = null,
    /** How many indexes the last search asked. Zero means it never asked any. */
    val searchGroupsAsked: Int = 0,
    /** Whether the indexes had nothing and the live scan ran instead. */
    val searchFellBack: Boolean = false,
    /** The line under the results saying where they came from and how old they are. */
    val searchNote: SearchNote? = null,
    val diff: DiffState? = null,
    /**
     * The text of the files picked for a rename by pattern, read once when the sheet opens.
     *
     * A pattern may ask for a line of the file, and a preview cannot wait for a read on every
     * keystroke, so the text is read when the sheet opens and the pattern is worked out
     * against it as he types. Null means the file was not read or could not be.
     */
    val renameTexts: Map<String, String?> = emptyMap(),
    /** Whether the page that explains the pattern commands is open. */
    val renameDocsOpen: Boolean = false,
    /** The archive being made, waiting for an answer about two files with one name. */
    val archiveConflict: ArchiveConflictRequest? = null,
) {
    /**
     * What the list or grid shows.
     *
     * Every sort groups folders first and files below, and each group follows
     * the active criterion. In manual mode that criterion is the saved
     * arrangement, so folders keep the order the user gave them and files keep
     * theirs, with the two groups always apart. Items the arrangement does not
     * mention yet come after the arranged ones in their group, in name order.
     */
    val visibleItems: List<StorageFile>
        get() {
            val filtered = tagFilter?.let { tag -> TagRules.withTag(items, tags, tag) } ?: items
            if (sort.field != SortField.MANUAL) return FileSorter.sort(filtered, sort)
            val positions = manualOrder.withIndex().associate { (index, id) -> id to index }
            val withinGroup = compareBy<StorageFile>(
                { positions[it.id] ?: Int.MAX_VALUE },
                { it.name.lowercase() },
            )
            // The same choice he made in Settings applies to a hand-arranged folder, or the
            // list would change its mind the moment he switched to manual.
            if (sort.folders == com.engemaa.fileflow.core.model.FolderOrder.MIXED) {
                return filtered.sortedWith(withinGroup)
            }
            val foldersFirst = Comparator<StorageFile> { a, b ->
                when {
                    a.isDirectory == b.isDirectory -> 0
                    (a.isDirectory == (sort.folders == com.engemaa.fileflow.core.model.FolderOrder.FOLDERS_FIRST)) -> -1
                    else -> 1
                }
            }
            return filtered.sortedWith(foldersFirst.then(withinGroup))
        }

    /** The tags in use, for the filter row. */
    /**
     * The tags worth offering: the ones something on screen actually carries.
     *
     * He asked for this. A tag with nothing under it in this folder narrows the list to
     * nothing, which reads as a broken filter rather than a filter with no matches.
     */
    val allTags: List<String>
        get() {
            val here = items.flatMapTo(mutableSetOf()) { file -> tags.tagsFor(file.providerId, file.id) }
            return tags.allTags.filter { it in here }
        }

    /**
     * Every tag the app knows, wherever it was put.
     *
     * The row above the list holds only the tags with something under them here, so a tag
     * used in another folder could not be reached from this one. He asked for a button with
     * all of them, including the ones this folder has nothing under.
     */
    val everyTag: List<String>
        get() = tags.allTags.sortedBy { it.lowercase() }

    fun tagsFor(file: StorageFile): Set<String> = tags.tagsFor(file.providerId, file.id)

    /** The collection the list is showing, if it is showing one. */
    val collectionPlace: Collection?
        get() = collectionPlaceId?.let { id -> collections.firstOrNull { it.id == id } }

    /** Whether the list is a collection rather than a folder. */
    val inCollectionPlace: Boolean get() = collectionPlaceId != null

    /**
     * Whether the list is the collection's own list, rather than a folder opened inside it.
     *
     * A folder a collection holds opens under the collection in the breadcrumb, and from
     * there it is a folder: its files are the folder's, not pointers, so deleting one
     * deletes the file. Only at the collection's own list do the rows mean the pointers.
     */
    val atCollectionRoot: Boolean get() = collectionPlaceId != null && crumbs.size <= 1

    /**
     * Whether something can be created where the list is standing.
     *
     * A collection is pointers, so a new file has to land in the folder the collection
     * was given; with none, there is nowhere to put it. That is known before he is asked
     * for a name, so he is not made to type one and then be refused.
     */
    val canCreateHere: Boolean
        get() = !atCollectionRoot || collectionPlace?.destinationFolderId != null

    /** Everything he has picked, in the order he picked it, wherever it lives. */
    val selectedFiles: List<StorageFile>
        get() = picked.values.map { it.file }

    val hasSelection: Boolean get() = picked.isNotEmpty()

    /**
     * Whether exactly two files are picked and both can be compared.
     *
     * He asked for the button to be there only when it can do something: two files, not
     * folders, and both of a kind this app can read as text.
     */
    val canCompareSelection: Boolean
        get() {
            val files = selectedFiles
            return files.size == 2 &&
                files.none { it.isDirectory } &&
                files.all { PreviewRules.kindFor(it.name) == PreviewKind.TEXT }
        }

    val currentName: String get() = crumbs.lastOrNull()?.name ?: ""

    val searchHits: List<SearchHit>
        get() = (searchOutcome?.hits ?: emptyList()).filter { searchKind.matches(it.file) }

    /** Whether any index has been built, which is what "Scan in" needs. */
    val indexesAvailable: Boolean get() = indexGroups.any { it.state.exists }

    /** The index "Scan in" is pointed at, if it still exists. */
    val searchGroup: IndexGroup?
        get() = searchGroupId?.let { id -> indexGroups.firstOrNull { it.id == id } }

    /**
     * The count line above the results.
     *
     * A live scan says how much it walked, because that is the limit of what it
     * can promise. An index already knows what it holds, so it only counts the
     * matches.
     */
    val searchSummary: SearchSummary?
        get() {
            val outcome = searchOutcome ?: return null
            val count = outcome.hits.size
            return when {
                // A live scan, whether it was asked for or fell back to.
                searchGroupsAsked == 0 -> outcome.summary()
                searchMode == SearchMode.SMART ->
                    SearchSummary.FromIndexes(count, searchGroupsAsked)

                else -> searchGroup?.let { group -> SearchSummary.FromGroup(count, group.name) }
                    ?: SearchSummary.FromIndexes(count, searchGroupsAsked)
            }
        }

    /** The icon chosen for a file, or null to use the built-in one. */
    fun iconFor(file: StorageFile): FileIconChoice? = IconRules.resolve(file, iconOverrides)

    /** 0..1 while bytes are known, null when the work cannot be measured. */
    val progressFraction: Float?
        get() {
            val current = progress ?: return null
            val total = current.totalBytes ?: return null
            if (total <= 0L) return null
            return (current.bytesCopied.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }

}

/** Things the screen has to do that only Android can do. */
sealed interface BrowserEvent {
    data class OpenFile(val file: StorageFile) : BrowserEvent

    data class ShareFiles(val uris: List<String>) : BrowserEvent

    /** The path of one item, for the app to put on the clipboard. */
    data class CopyPath(val path: String) : BrowserEvent

    /** Any text, for the app to put on the clipboard: a fingerprint, for one. */
    data class CopyText(val text: String) : BrowserEvent
}

/** One file after the first in a comparison of more than two. */
data class DiffPanel(
    val name: String,
    val lines: List<com.engemaa.fileflow.core.model.DiffLine>,
    val text: String,
    val file: StorageFile?,
)

/** Which lines the compare screen shows. */
enum class DiffFilter { ALL, DIFFERENCES, SAME }

/**
 * Two text files being compared, and what the comparison did not cover.
 *
 * The counts are here rather than folded into a sentence so the screen can say it in the
 * language the app is speaking, and so a partial comparison can never be drawn as a whole
 * one: the verdict and the limits come from the same numbers.
 */
data class DiffState(
    val firstName: String,
    val secondName: String,
    val lines: List<DiffLine>,
    val note: String? = null,
    val firstTotal: Int = 0,
    val secondTotal: Int = 0,
    val firstCompared: Int = 0,
    val secondCompared: Int = 0,
    /** The files of which only the start was read, because they are bigger than the cap. */
    val cutByBytes: List<String> = emptyList(),
    /** How much of a cut file was read, in bytes. */
    val byteCap: Int = 0,
    /** How strictly two lines are matched, which he chooses on the screen. */
    val strictness: com.engemaa.fileflow.core.model.DiffStrictness =
        com.engemaa.fileflow.core.model.DiffStrictness.LITERAL,
    /** Which lines the panels show: all of them, the differences, or the matches. */
    val filter: DiffFilter = DiffFilter.ALL,
    /** Whether the rows are lined up so every match faces its pair, the rest below. */
    val linedUp: Boolean = false,
    /** The two files as they were read, so a change of strictness can be worked out again. */
    val firstText: String = "",
    val secondText: String = "",
    /** The two files themselves, so a replace can be written back to them. */
    val firstFile: StorageFile? = null,
    val secondFile: StorageFile? = null,
    /** Whether the smart replace question is open. */
    val replaceOpen: Boolean = false,
    /** Whether the question about making one file the same as the other is open. */
    val matchOpen: Boolean = false,
    /** Whether a line is being edited from inside the comparison. */
    val editOpen: Boolean = false,
    /** Which file's line, and which line of it: 0 is the first file, 1 the second. */
    val editFileIndex: Int = 0,
    val editLine: Int = 0,
    /** What the line says while he is editing it. */
    val editText: String = "",
    /** His add-to-all switch: what he writes here goes into the other file as well. */
    val editAddToAll: Boolean = false,
    /**
     * The files after the first, each with its own panel.
     *
     * Empty when two files are compared, which is the case the whole screen was built for.
     * With three or more, the first file is what the others are measured against and each of
     * them gets a panel of its own, so the screen stays one shape and he scrolls sideways.
     */
    val others: List<DiffPanel> = emptyList(),
) {
    /** True when a part of at least one file was never looked at. */
    val partial: Boolean
        get() = firstCompared < firstTotal || secondCompared < secondTotal || cutByBytes.isNotEmpty()

    val changed: Int get() = lines.count { it.kind != DiffKind.SAME }
}

/** A paste he has not agreed to yet, and what it would do file by file. */
data class PasteConfirm(
    val files: List<StorageFile>,
    val moving: Boolean,
    val steps: List<PlannedFile>,
    /** Names he asked to leave out, because the file already there is the same file. */
    val skipped: Set<String> = emptySet(),
    /** Names whose file already there should be deleted first, so the copy takes the name. */
    val replacements: Set<String> = emptySet(),
)

/**
 * One open folder.
 *
 * A tab remembers the folder and the way down to it, because that is what switching back to
 * it has to restore: the same folder, with the same trail above it.
 */
data class BrowserTab(
    val id: String,
    val folderId: String,
    val title: String,
    val crumbs: List<Crumb>,
)

/**
 * A line the browser says when something finishes.
 *
 * The words live in the module's resources, in the language that is on: the view model has no
 * Context, so it says which line and with what numbers, and the screen writes it. [Said] carries
 * text that was already worded elsewhere - a report's own summary, or a failure the error words
 * already turned into a sentence.
 */
sealed interface Message {
    data class Words(@androidx.annotation.StringRes val id: Int, val args: List<Any> = emptyList()) : Message

    /** A line with a count in it, so the language's own plural form is used. */
    data class Count(
        @androidx.annotation.PluralsRes val id: Int,
        val count: Int,
        val args: List<Any> = emptyList(),
    ) : Message

    data class Said(val text: String) : Message

    /** Several lines said one after another, in the order they are listed. */
    data class Run(val parts: List<Message>, val separator: String = ", ") : Message

    /**
     * One sentence with other lines inside it: [id]'s %1$s, %2$s ... are [parts], in order.
     * It is what lets a language put the number and the name where its own grammar wants them,
     * rather than gluing a count onto the front of a sentence.
     */
    data class Around(@androidx.annotation.StringRes val id: Int, val parts: List<Message>) : Message

    /** A rename pattern's problem, which the screen writes because it has the language. */
    data class Problem(val problem: com.engemaa.fileflow.core.model.PatternProblem) : Message

    /** Why an archive could not be read or written, and the limit the sentence needs. */
    data class Archive(
        val problem: com.engemaa.fileflow.core.archive.ArchiveProblem,
        val limit: Long? = null,
    ) : Message
}

/** The words a message already carries, or null when the screen has to write them. */
val Message?.textOrNull: String?
    get() = (this as? Message.Said)?.text

/**
 * The moment an extraction passed the size limit he set.
 *
 * [done] is how many entries landed, so the question can say what came out rather than only
 * that something did, and [remaining] is what has not been tried yet, so carrying on does not
 * start the archive again from the top.
 */
/**
 * The originals of an archive that has been checked, waiting for him to say they may go.
 *
 * It exists only when the check passed: the archive was read back and holds what went into it,
 * entry for entry. A check that failed or could not run offers nothing, because the archive is
 * the copy he was going to keep and nothing else is proved.
 */
data class ArchiveDeleteOffer(
    val archiveName: String,
    /** How many entries the archive was read back holding, or gave up when it was opened. */
    val entries: Int,
    val originals: List<StorageFile>,
    /** Whether the files offered are the originals of a new archive, or the archive itself. */
    val kind: ArchiveDeleteKind = ArchiveDeleteKind.ORIGINALS,
)

/** Which delete is being offered. The question is the same shape; the words are not. */
enum class ArchiveDeleteKind {
    /** The files that went into a new archive, once it has been read back. */
    ORIGINALS,

    /** The archive itself, once everything in it has been taken out. */
    ARCHIVE,
}

/**
 * The clashes an extraction found, asked as one question before a byte is written.
 *
 * Nothing has been extracted when this exists: the listing happened, the plan was worked out,
 * and every name that clashes is here. Cancelling costs nothing because nothing was written.
 */
data class ArchiveConflictAsk(
    val archive: StorageFile,
    /** The entry paths inside the archive that would land on a name that is already there. */
    val clashing: List<String>,
    /** How many of them share a name with something already in the folder. */
    val setup: ArchiveExtractSetup,
    /** Whether the extraction had to be asked for its method when this started. */
    val askOnFailure: Boolean,
)

/** A folder he chose for an extraction to land in. */
data class ArchiveDestination(
    val folderId: String,
    /** The folder's own name, for the line that says where it will go. */
    val name: String,
    /** The whole way there, so the line is not just "Photos" when there are three of those. */
    val path: String,
)

/**
 * One level of the folder tree he is choosing from.
 *
 * The trail is what he walked through to get here, so going up does not have to ask the
 * provider what the parent of a folder is - which some providers cannot answer at all.
 */
data class ArchiveFolderPick(
    val folderId: String,
    val name: String,
    val trail: List<Pair<String, String>> = emptyList(),
    val folders: List<StorageFile> = emptyList(),
)

data class ExtractionLimitAsk(
    val archive: StorageFile,
    val done: Int,
    val remaining: List<String>,
    val setup: ArchiveExtractSetup,
)
