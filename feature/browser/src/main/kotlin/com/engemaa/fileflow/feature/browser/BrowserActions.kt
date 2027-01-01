package com.engemaa.fileflow.feature.browser

import com.engemaa.fileflow.feature.browser.ports.ArchiveExtractSetup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.index.SearchMode
import com.engemaa.fileflow.core.model.SearchKind
import com.engemaa.fileflow.core.model.SortField
import com.engemaa.fileflow.core.operations.SearchHit
import com.engemaa.fileflow.core.archive.ArchiveType
import com.engemaa.fileflow.core.bin.BinItem
import com.engemaa.fileflow.core.archive.ArchiveConflictChoice
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.ports.Favourite
import com.engemaa.fileflow.core.secret.SecretGesture
import com.engemaa.fileflow.feature.browser.search.SearchScope
import com.engemaa.fileflow.feature.browser.pages.BrowserTool
import com.engemaa.fileflow.feature.browser.ports.DetailField
import com.engemaa.fileflow.feature.browser.ports.FolderContents

/**
 * Everything the screen can ask for, in one object, so the screen itself stays
 * a pure function of state and has no reference to the view model.
 */
class BrowserActions(
    val openItem: (StorageFile) -> Unit,
    val enterSelectionMode: () -> Unit,
    val selectAll: () -> Unit,
    val clearSelection: () -> Unit,
    /** Enters a folder while something is selected, without dropping the selection. */
    val enterFolder: (StorageFile) -> Unit,
    /** Opens the question that puts one tag on everything picked. */
    val openSelectionTags: () -> Unit,
    val closeSelectionTags: () -> Unit,
    /** Puts one tag on everything picked, or takes it off. */
    val tagSelection: (String, Boolean) -> Unit,
    /** Opens the list of everything picked, with the folder each item is in. */
    val openSelectionList: () -> Unit,
    val closeSelectionList: () -> Unit,
    /** Takes one item out of the selection. */
    val removeFromSelection: (String) -> Unit,
    /** Makes a collection and puts what he picked into it. */
    val createCollectionAndAdd: (String) -> Unit,
    /** Opens the picker that adds files to a collection. */
    val startAddFilesToCollection: (String) -> Unit,
    val pickerOpenFolder: (StorageFile) -> Unit,
    val pickerUp: () -> Unit,
    val pickerToggle: (StorageFile) -> Unit,
    val pickerAdd: () -> Unit,
    val pickerCancel: () -> Unit,
    /** A double tap on a file, for a folder that opens that way. */
    val doubleTapItem: (StorageFile) -> Unit,
    /** Opens the sheet holding every tag, wherever it was put. */
    val openAllTags: () -> Unit,
    val closeAllTags: () -> Unit,
    /** The list reached one end, for a folder that opens there. */
    val listReached: (SecretGesture) -> Unit,
    /** He typed the passphrase for the hidden folder he asked to open. */
    val submitSecretPassphrase: (String) -> Boolean,
    val cancelSecretUnlock: () -> Unit,
    /** Opens the question that hides the folder on screen. */
    val startHideSecret: () -> Unit,
    val cancelHideSecret: () -> Unit,
    /** The folder he chose to hide, or null for the one he is standing in. */
    val pickSecretFolder: (StorageFile?) -> Unit,
    val cancelSecretPick: () -> Unit,
    /** Hides it, with the phrase and the gesture he chose. */
    val confirmHideSecret: (String, String, SecretGesture, String?) -> Unit,
    /** Hides the folder on screen as a secret folder. */
    val hideFolderAsSecret: (String, String, SecretGesture, String?) -> Unit,
    /** Opens a hidden folder where it lives, without putting it back on the device. */
    val openSecret: (String) -> Unit,
    /** Walks into a folder inside the one he has open. */
    val secretOpenFolder: (String) -> Unit,
    /** Walks back up inside it. */
    val secretUp: () -> Unit,
    /** Leaves the hidden folder, which stays hidden. */
    val closeSecret: () -> Unit,
    /** Puts the files he picked back where the folder came from. */
    val putSecretBack: (List<String>) -> Unit,
    /** Writes a hidden folder back to the path it came from. */
    val revealSecret: (String) -> Unit,
    /** Forgets a hidden folder and what it holds. */
    val forgetSecret: (String) -> Unit,
    /** Re-reads the hidden folders, for the list in Settings. */
    val refreshSecrets: () -> Unit,
    val setViewMode: (ViewMode) -> Unit,
    val setSortField: (SortField) -> Unit,
    val toggleSortDirection: () -> Unit,
    /** Shows or puts away the drag handles of the manual arrangement. */
    val toggleManualHandles: () -> Unit,
    val refresh: () -> Unit,
    val navigateUp: () -> Boolean,
    val openCrumb: (Crumb) -> Unit,
    val createFolder: (String) -> Unit,
    /** Says why nothing can be created here, for a collection with no folder of its own. */
    val refuseCreate: () -> Unit,
    val createFile: (String) -> Unit,
    val rename: (StorageFile, String) -> Unit,
    val delete: (List<StorageFile>) -> Unit,
    val copy: (List<StorageFile>) -> Unit,
    val cut: (List<StorageFile>) -> Unit,
    val paste: () -> Unit,
    /** He agreed to the paste he was shown. */
    val confirmPaste: () -> Unit,
    /** He closed the paste question without agreeing to it. */
    val dismissPaste: () -> Unit,
    val share: (List<StorageFile>) -> Unit,
    val createArchive: (ArchiveType) -> Unit,
    /** Packs the selection with a password on the archive, or null for a plain one. */
    val createArchiveWithPassword: (ArchiveType, String?) -> Unit,

    /**
     * Makes an archive with the name and password he typed on the creation screen.
     *
     * The name is what he sees in the field, which starts as the folder's own name; an empty
     * one falls back to what the app named archives before, so a blank field is never an
     * archive called nothing.
     */
    /**
     * Makes an archive from the answers the creation screen carries, plus its password.
     *
     * The screen is the only caller: everything else keeps using the simpler two above, which
     * fall back to the archive settings.
     */
    /** Runs the extraction with the answers from the extraction screen. */
    val confirmExtract: (com.engemaa.fileflow.core.model.StorageFile, ArchiveExtractSetup) -> Unit,

    /** Closes the extraction screen without taking anything out. */
    val dismissExtractSetup: () -> Unit,

    /** Opens the folder tree, so the extraction can land somewhere other than here. */
    val pickExtractFolder: () -> Unit,

    /** Walks into a folder in that tree. */
    val enterExtractFolder: (com.engemaa.fileflow.core.model.StorageFile) -> Unit,

    /** Walks back up one level in that tree. */
    val upExtractFolder: () -> Unit,

    /** Takes the folder he is looking at as the place the extraction lands. */
    val chooseExtractFolder: () -> Unit,

    /** Shuts the tree without choosing anything. */
    val cancelExtractFolder: () -> Unit,

    /** Puts the extraction back to landing where he is. */
    val clearExtractFolder: () -> Unit,

    /** He answered the question about names that are already there. */
    val resolveExtractConflicts: (
        Map<String, com.engemaa.fileflow.core.archive.ExistingNameChoice>,
    ) -> Unit,

    /** He shut that question without extracting anything. */
    val cancelExtractConflicts: () -> Unit,

    /** The archive read back whole, so the originals may be deleted. */

    /** He would rather keep the originals. */

    /** He chose to carry on past his size limit. */
    val continuePastLimit: () -> Unit,

    /** He chose to stop at his size limit. */
    val stopAtLimit: () -> Unit,

    val createArchiveFromScreen: (
        com.engemaa.fileflow.core.archive.ArchiveDefaults,
        String?,
        Boolean,
    ) -> Unit,
    /** Which of folders, files or both a folder row says are inside it. */
    val setFolderContents: (FolderContents) -> Unit,
    val extractWith: (StorageFile, ArchiveType) -> Unit,
    val dismissExtractionRetry: () -> Unit,
    val openBin: () -> Unit,
    val closeBin: () -> Unit,
    val restoreFromBin: (BinItem) -> Unit,
    val dropFromBin: (BinItem) -> Unit,
    val emptyBin: () -> Unit,
    val extract: (StorageFile) -> Unit,
    /** Opens a folder inside the archive being previewed. */
    val openArchiveFolder: (String) -> Unit,
    /** Goes up one folder inside the archive being previewed. */
    val archiveUp: () -> Unit,
    /** Unpacks the archive being previewed. */
    val extractPreviewed: () -> Unit,

    /** One file out of an archive he is looking inside, opened without unpacking the rest. */
    val openArchiveEntry: (String) -> Unit,

    /** Takes him to the folder the last extraction filled. */
    val openLandedFolder: () -> Unit,

    /** He let the "where it went" notice go. */
    val dismissLandedNotice: () -> Unit,

    /** The password for a file inside a protected archive, given when it is asked for. */
    val openArchiveEntryWithPassword: (String) -> Unit,

    /** He closed the password question for a file inside an archive. */
    val dismissArchiveEntryPassword: () -> Unit,

    /** The archive's own CRC-32. */
    val testArchiveCrc: () -> Unit,

    /** The archive's own SHA-256. */
    val testArchiveSha: () -> Unit,
    val showProperties: (StorageFile) -> Unit,
    val dismissProperties: () -> Unit,
    val cancelOperation: () -> Unit,
    val toggleFavourite: (StorageFile) -> Unit,

    /** Puts the file coming in and the one already holding its name side by side. */
    val compareClash: (StorageFile) -> Unit,

    /** Leaves the copy out, because the file already here is the same file. */
    val skipClash: () -> Unit,

    /** Deletes the file already here, so the copy takes its name. */
    val replaceClash: () -> Unit,

    /** Keeps both: the copy is given a number instead. */
    val keepBoth: () -> Unit,
    val moveItem: (Int, Int) -> Unit,
    val openFolderById: (String, String) -> Unit,
    val closeSearch: () -> Unit,
    val updateSearchQuery: (String) -> Unit,
    val openSearchHit: (SearchHit) -> Unit,
    /** Keeps the question on screen under a name he chose. */
    val saveCurrentSearch: (String) -> Unit,
    /** Asks a kept question again: its words go back in the field and it runs. */
    val runSavedSearch: (String) -> Unit,
    val forgetSavedSearch: (String) -> Unit,
    val openIconPicker: (StorageFile) -> Unit,
    val closeIconPicker: () -> Unit,
    val setItemIcon: (FileIconChoice?) -> Unit,
    val setExtensionIcon: (FileIconChoice?) -> Unit,
    val setKindIcon: (String, FileIconChoice?) -> Unit,
    val openTagSheet: (StorageFile) -> Unit,
    val closeTagSheet: () -> Unit,
    val setTag: (String, Boolean) -> Unit,
    val setTagFilter: (String?) -> Unit,
    val openCollections: () -> Unit,
    val closeCollections: () -> Unit,
    /** A new collection, with the folder it creates things in when one was chosen. */
    val createCollection: (String, String?, String?) -> Unit,
    /** Sets or clears the folder a collection creates things in. */
    val setCollectionFolder: (String, String?, String?) -> Unit,
    val deleteCollection: (String) -> Unit,
    val viewCollection: (String) -> Unit,
    val startAddToCollection: (StorageFile) -> Unit,
    /** Adds everything selected, in one action, to a collection he picks. */
    val startAddSelectionToCollection: () -> Unit,
    val cancelAddToCollection: () -> Unit,
    val addToCollection: (String) -> Unit,
    val copyPath: (StorageFile) -> Unit,
    val showPreview: (StorageFile) -> Unit,
    val dismissPreview: () -> Unit,
    val compareSelection: () -> Unit,
    /** Which lines the compare screen shows. */
    val setDiffFilter: (DiffFilter) -> Unit,
    /** How strictly two lines are matched. */
    val setDiffStrictness: (com.engemaa.fileflow.core.model.DiffStrictness) -> Unit,
    /** Copies what the compare screen is showing. */
    val copyDiff: () -> Unit,
    /** Lines the rows up so every match faces its pair. */
    val setDiffLinedUp: (Boolean) -> Unit,
    /** Opens the smart replace question inside the comparison. */
    val openDiffReplace: () -> Unit,
    val closeDiffReplace: () -> Unit,
    /** Replaces one piece of text with another in both files. */
    val replaceInDiff: (String, String) -> Unit,
    /** Opens the question about carrying one file's lines across so the two match. */
    val openDiffMatch: () -> Unit,
    /** Editing one line from inside the comparison, and his add-to-all switch. */
    val openDiffLineEdit: (Int, Int) -> Unit,
    val setDiffEditText: (String) -> Unit,
    val setDiffEditAddToAll: (Boolean) -> Unit,
    val closeDiffLineEdit: () -> Unit,
    val saveDiffLineEdit: () -> Unit,
    val closeDiffMatch: () -> Unit,
    /** Writes one file's text into the other, keeping the first when keepFirst is true. */
    val matchDiff: (Boolean) -> Unit,
    /** Opens the page that explains the rename pattern commands. */
    val openRenameDocs: () -> Unit,
    val closeRenameDocs: () -> Unit,
    val dismissDiff: () -> Unit,
    val openBatchRename: () -> Unit,
    val closeBatchRename: () -> Unit,
    val applyBatchRename: (String) -> Unit,
    val setSearchKind: (SearchKind) -> Unit,
    val setSearchScope: (SearchScope) -> Unit,

    /** Chooses how a search is answered: the indexes first, or one named index. */
    val setSearchMode: (SearchMode) -> Unit,

    /** Points "Scan in" at one index. */
    val setSearchGroup: (String) -> Unit,

    /** Removes one of the folders the device already has from the favourites. */
    val removeAutoFavourite: (StorageFile) -> Unit,
    /** Takes a favourite off the rail without going to it. */
    val removeFavourite: (Favourite) -> Unit,

    /** Leaves a collection and goes back to the folder it was opened from. */
    val leaveCollection: () -> Unit,

    /** Opens a favourite folder, from a collection or from a folder. */
    val openFavourite: (String, String) -> Unit,

    /** Turns one of the small details under a file name on or off. */
    val setDetailField: (DetailField, Boolean) -> Unit,

    /** Answers the question about two files with one name inside an archive. */
    val resolveArchiveConflict: (ArchiveConflictChoice, String?) -> Unit,

    /** Leaves the archive unmade. */
    val cancelArchiveConflict: () -> Unit,
    val openHistory: () -> Unit,
    val closeHistory: () -> Unit,
    val clearHistory: () -> Unit,
    /** Removes the history rows he picked, and nothing else. */
    val deleteHistoryEntries: (Set<String>) -> Unit,
    /** Keeps one history row in the saved part, or lets it go. */
    val setHistorySaved: (com.engemaa.fileflow.core.model.LoggedOperation, Boolean) -> Unit,
    /** Puts the picked rows out of sight, or brings them back. */
    val setHistoryHidden: (Set<String>, Boolean) -> Unit,
    val undoOperation: (LoggedOperation) -> Unit,
    /** Takes back the undo he just did. */
    val redoLast: () -> Unit,
    val dismissRedo: () -> Unit,
    val runChecksumFor: (StorageFile) -> Unit = {},
    val copyChecksum: () -> Unit = {},
    val copyChecksumSha1: () -> Unit = {},
    val setHashQuery: (String) -> Unit = {},
    /** Ticks a file in the compare tool's picker. */
    val toggleComparePick: (StorageFile) -> Unit = {},
    /** Compares the files ticked in the tools page. */
    val openCompareFor: (List<StorageFile>) -> Unit = {},
    val searchByHash: () -> Unit = {},
    /** The same search, everywhere on the device, once he has said yes. */
    val searchByHashEverywhere: () -> Unit = {},
    /** He said no: the question goes away and nothing else is hashed. */
    val dismissHashOffer: () -> Unit = {},
    val setEmptyFolderScope: (EmptyFolderScope) -> Unit = {},
    val setLargestMinBytes: (Long) -> Unit = {},
    val toggleEmptyFolder: (String) -> Unit = {},
    val chooseAllEmptyFolders: (Boolean) -> Unit = {},
    val deleteChosenEmptyFolders: () -> Unit = {},
    val openEmptyFolder: (StorageFile) -> Unit = {},
    val openToolFull: (BrowserTool) -> Unit = {},
    val closeToolFull: () -> Unit = {},
    val setHistoryKeep: (Int) -> Unit = {},
    val setHistoryRecording: (Boolean) -> Unit = {},
    /** He gave the password for a protected archive. */
    val extractWithPassword: (StorageFile, String) -> Unit,
    /** He closed the password question without giving one. */
    val dismissArchivePassword: () -> Unit,
    /** Opens the folder he is looking at as another tab. */
    val openTab: () -> Unit,
    /** Switches to another open folder. */
    val switchTab: (String) -> Unit,
    /** Closes an open folder. */
    val closeTab: (String) -> Unit,
    val openTools: () -> Unit,
    val closeTools: () -> Unit,
    val runChecksums: () -> Unit,
    val runEmptyFolderScan: () -> Unit,
    val runLargestFileScan: () -> Unit,
    /** The full scan: the same search, into every folder under this one, with the path written. */
    val runLargestFullScan: () -> Unit,
    val toggleLargestFile: (String) -> Unit,
    val chooseAllLargest: (Boolean) -> Unit,
    val deleteChosenLargest: () -> Unit,
    val openLargestFile: (com.engemaa.fileflow.core.model.StorageFile) -> Unit,
    /** Space: the full scan, drilling into a folder, and ticking what to delete. */
    val runSpaceFullScan: () -> Unit,
    val drillSpace: (com.engemaa.fileflow.core.model.StorageFile) -> Unit,
    val climbSpace: () -> Unit,
    val toggleSpace: (String) -> Unit,
    val chooseAllSpace: (Boolean) -> Unit,
    val deleteChosenSpace: () -> Unit,
    val compressChosenSpace: () -> Unit,
    /** The empty-files half of the empty-folder tool. */
    val runEmptyFileScan: () -> Unit,
    val toggleEmptyFile: (String) -> Unit,
    val chooseAllEmptyFiles: (Boolean) -> Unit,
    val deleteChosenEmptyFiles: () -> Unit,
    val runDuplicateScan: () -> Unit,
    /** Starts or stops following the file the details sheet is showing. */
    val toggleWatch: () -> Unit = {},
    /** Starts or stops following one item, from its row rather than from the details sheet. */
    val toggleTracking: (com.engemaa.fileflow.core.model.StorageFile) -> Unit = {},
    /** Opens and closes the page holding everything followed. */
    val openTracking: () -> Unit = {},
    val closeTracking: () -> Unit = {},
    val dismissWatchNotices: () -> Unit = {},
    val dismissUndone: () -> Unit = {},
    /** Enter on a typed path, and the folder a suggestion names. */
    val submitTypedPath: () -> Unit = {},
    val openPathSuggestion: (PathSuggestion) -> Unit = { },
    val dismissPathMissing: () -> Unit = {},
    val runStorageScan: () -> Unit,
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
        enterFolder = viewModel::openFolder,
        openSelectionTags = viewModel::openSelectionTags,
        closeSelectionTags = viewModel::closeSelectionTags,
        tagSelection = viewModel::tagSelection,
        openSelectionList = viewModel::openSelectionList,
        closeSelectionList = viewModel::closeSelectionList,
        removeFromSelection = viewModel::removeFromSelection,
        createCollectionAndAdd = viewModel::createCollectionAndAdd,
        startAddFilesToCollection = viewModel::startAddFilesToCollection,
        pickerOpenFolder = viewModel::pickerOpenFolder,
        pickerUp = viewModel::pickerUp,
        pickerToggle = viewModel::pickerToggle,
        pickerAdd = viewModel::pickerAdd,
        pickerCancel = viewModel::pickerCancel,
        doubleTapItem = viewModel::onFileDoubleTapped,
        openAllTags = viewModel::openAllTags,
        closeAllTags = viewModel::closeAllTags,
        listReached = viewModel::onListReached,
        submitSecretPassphrase = viewModel::submitSecretPassphrase,
        cancelSecretUnlock = viewModel::cancelSecretUnlock,
        startHideSecret = viewModel::startHideSecret,
        cancelHideSecret = viewModel::cancelHideSecret,
        pickSecretFolder = viewModel::pickSecretFolder,
        cancelSecretPick = viewModel::cancelSecretPick,
        confirmHideSecret = viewModel::confirmHideSecret,
        hideFolderAsSecret = viewModel::hideCurrentFolderAsSecret,
        openSecret = viewModel::openSecretBrowse,
        secretOpenFolder = viewModel::secretOpenFolder,
        secretUp = viewModel::secretUp,
        closeSecret = viewModel::closeSecret,
        putSecretBack = viewModel::putSecretBack,
        revealSecret = viewModel::revealSecret,
        forgetSecret = viewModel::forgetSecret,
        refreshSecrets = viewModel::refreshSecrets,
        setViewMode = viewModel::setViewMode,
        setSortField = viewModel::setSortField,
        toggleSortDirection = viewModel::toggleSortDirection,
        toggleManualHandles = viewModel::toggleManualHandles,
        refresh = viewModel::refresh,
        navigateUp = viewModel::navigateUp,
        openCrumb = viewModel::openCrumb,
        createFolder = viewModel::createFolder,
        refuseCreate = viewModel::refuseCreateHere,
        createFile = viewModel::createFile,
        rename = viewModel::rename,
        delete = viewModel::delete,
        copy = viewModel::copyFiles,
        cut = viewModel::cutFiles,
        paste = viewModel::paste,
        confirmPaste = viewModel::confirmPaste,
        dismissPaste = viewModel::dismissPaste,
        share = viewModel::share,
        createArchive = { type -> viewModel.createArchive(type) },
        createArchiveWithPassword = { type, password ->
            viewModel.createArchive(type, password = password)
        },
        createArchiveFromScreen = { settings, password, deleteOriginals ->
            viewModel.createArchive(settings, password, deleteOriginals)
        },
        confirmExtract = { archive, setup -> viewModel.confirmExtract(archive, setup) },
        dismissExtractSetup = { viewModel.dismissExtractSetup() },
        pickExtractFolder = { viewModel.pickExtractFolder() },
        enterExtractFolder = { folder -> viewModel.enterExtractFolder(folder) },
        upExtractFolder = { viewModel.upExtractFolder() },
        chooseExtractFolder = { viewModel.chooseExtractFolder() },
        cancelExtractFolder = { viewModel.cancelExtractFolder() },
        clearExtractFolder = { viewModel.clearExtractFolder() },
        resolveExtractConflicts = { answers -> viewModel.resolveExtractConflicts(answers) },
        cancelExtractConflicts = { viewModel.cancelExtractConflicts() },
        continuePastLimit = { viewModel.continuePastLimit() },
        stopAtLimit = { viewModel.stopAtLimit() },
        setFolderContents = { contents -> viewModel.setFolderContents(contents) },
        extractWith = { file, type -> viewModel.extractArchiveWith(file, type) },
        dismissExtractionRetry = viewModel::dismissExtractionRetry,
        openBin = viewModel::openBin,
        closeBin = viewModel::closeBin,
        restoreFromBin = viewModel::restoreFromBin,
        dropFromBin = viewModel::dropFromBin,
        emptyBin = viewModel::emptyBin,
        extract = viewModel::extractArchive,
        openArchiveFolder = viewModel::openArchiveFolder,
        archiveUp = viewModel::archiveUp,
        extractPreviewed = viewModel::extractPreviewed,
        openArchiveEntry = viewModel::openArchiveEntry,
        openLandedFolder = viewModel::openLandedFolder,
        dismissLandedNotice = viewModel::dismissLandedNotice,
        openArchiveEntryWithPassword = viewModel::openArchiveEntryWithPassword,
        dismissArchiveEntryPassword = viewModel::dismissArchiveEntryPassword,
        testArchiveCrc = viewModel::testArchiveCrc,
        testArchiveSha = viewModel::testArchiveSha,
        showProperties = viewModel::showProperties,
        dismissProperties = viewModel::dismissProperties,
        cancelOperation = viewModel::cancelOperation,
        toggleFavourite = viewModel::toggleFavourite,
        compareClash = viewModel::compareClash,
        skipClash = viewModel::skipClash,
        replaceClash = viewModel::replaceClash,
        keepBoth = viewModel::keepBoth,
        moveItem = viewModel::moveItem,
        openFolderById = viewModel::openFolderById,
        closeSearch = viewModel::closeSearch,
        updateSearchQuery = viewModel::updateSearchQuery,
        openSearchHit = viewModel::openSearchHit,
        saveCurrentSearch = viewModel::saveCurrentSearch,
        runSavedSearch = viewModel::runSavedSearch,
        forgetSavedSearch = viewModel::forgetSavedSearch,
        openIconPicker = viewModel::openIconPicker,
        closeIconPicker = viewModel::closeIconPicker,
        setItemIcon = viewModel::setItemIcon,
        setExtensionIcon = viewModel::setExtensionIcon,
        setKindIcon = viewModel::setKindIcon,
        openTagSheet = viewModel::openTagSheet,
        closeTagSheet = viewModel::closeTagSheet,
        setTag = viewModel::setTag,
        setTagFilter = viewModel::setTagFilter,
        openCollections = viewModel::openCollections,
        closeCollections = viewModel::closeCollections,
        createCollection = viewModel::createCollection,
        setCollectionFolder = viewModel::setCollectionDestination,
        deleteCollection = viewModel::deleteCollection,
        viewCollection = viewModel::viewCollection,
        startAddToCollection = viewModel::startAddToCollection,
        startAddSelectionToCollection = viewModel::startAddSelectionToCollection,
        cancelAddToCollection = viewModel::cancelAddToCollection,
        addToCollection = viewModel::addToCollection,
        copyPath = viewModel::copyPath,
        showPreview = viewModel::showPreview,
        dismissPreview = viewModel::dismissPreview,
        compareSelection = viewModel::compareSelection,
        setDiffFilter = viewModel::setDiffFilter,
        setDiffStrictness = viewModel::setDiffStrictness,
        copyDiff = viewModel::copyDiff,
        setDiffLinedUp = viewModel::setDiffLinedUp,
        openDiffReplace = viewModel::openDiffReplace,
        closeDiffReplace = viewModel::closeDiffReplace,
        replaceInDiff = viewModel::replaceInDiff,
        openDiffMatch = viewModel::openDiffMatch,
        openDiffLineEdit = viewModel::openDiffLineEdit,
        setDiffEditText = viewModel::setDiffEditText,
        setDiffEditAddToAll = viewModel::setDiffEditAddToAll,
        closeDiffLineEdit = viewModel::closeDiffLineEdit,
        saveDiffLineEdit = viewModel::saveDiffLineEdit,
        closeDiffMatch = viewModel::closeDiffMatch,
        matchDiff = viewModel::matchDiff,
        openRenameDocs = viewModel::openRenameDocs,
        closeRenameDocs = viewModel::closeRenameDocs,
        dismissDiff = viewModel::dismissDiff,
        openBatchRename = viewModel::openBatchRename,
        closeBatchRename = viewModel::closeBatchRename,
        applyBatchRename = viewModel::applyBatchRename,
        setSearchKind = viewModel::setSearchKind,
        setSearchScope = viewModel::setSearchScope,
        setSearchMode = viewModel::setSearchMode,
        setSearchGroup = viewModel::setSearchGroup,
        removeAutoFavourite = viewModel::removeAutoFavourite,
        removeFavourite = viewModel::removeFavourite,
        leaveCollection = viewModel::leaveCollectionPlace,
        openFavourite = viewModel::openFavourite,
        setDetailField = viewModel::setDetailField,
        resolveArchiveConflict = viewModel::resolveArchiveConflict,
        cancelArchiveConflict = viewModel::cancelArchiveConflict,
        openHistory = viewModel::openHistory,
        closeHistory = viewModel::closeHistory,
        clearHistory = viewModel::clearHistory,
        deleteHistoryEntries = viewModel::deleteHistoryEntries,
        setHistorySaved = viewModel::setHistorySaved,
        setHistoryHidden = viewModel::setHistoryHidden,
        undoOperation = viewModel::undoOperation,
        redoLast = viewModel::redoLast,
        dismissRedo = viewModel::dismissRedo,
        runChecksumFor = viewModel::runChecksumFor,
        copyChecksum = viewModel::copyChecksum,
        copyChecksumSha1 = viewModel::copyChecksumSha1,
        setHashQuery = viewModel::setHashQuery,
        toggleComparePick = viewModel::toggleComparePick,
        openCompareFor = viewModel::openCompareFor,
        searchByHash = viewModel::searchByHash,
        searchByHashEverywhere = { viewModel.searchByHash(wholeDevice = true) },
        dismissHashOffer = viewModel::dismissHashOffer,
        setEmptyFolderScope = viewModel::setEmptyFolderScope,
        setLargestMinBytes = viewModel::setLargestMinBytes,
        toggleEmptyFolder = viewModel::toggleEmptyFolder,
        chooseAllEmptyFolders = viewModel::chooseAllEmptyFolders,
        deleteChosenEmptyFolders = viewModel::deleteChosenEmptyFolders,
        openEmptyFolder = viewModel::openEmptyFolder,
        openToolFull = viewModel::openToolFull,
        closeToolFull = viewModel::closeToolFull,
        setHistoryKeep = viewModel::setHistoryKeep,
        setHistoryRecording = viewModel::setHistoryRecording,
        extractWithPassword = viewModel::extractArchiveWithPassword,
        dismissArchivePassword = viewModel::dismissArchivePassword,
        openTab = viewModel::openTab,
        switchTab = viewModel::switchTab,
        closeTab = viewModel::closeTab,
        openTools = viewModel::openTools,
        closeTools = viewModel::closeTools,
        runChecksums = viewModel::runChecksums,
        runEmptyFolderScan = viewModel::runEmptyFolderScan,
        runLargestFileScan = viewModel::runLargestFileScan,
        runLargestFullScan = viewModel::runLargestFullScan,
        toggleLargestFile = viewModel::toggleLargestFile,
        chooseAllLargest = viewModel::chooseAllLargest,
        deleteChosenLargest = viewModel::deleteChosenLargest,
        openLargestFile = viewModel::openLargestFile,
        runSpaceFullScan = viewModel::runSpaceFullScan,
        drillSpace = viewModel::drillSpace,
        climbSpace = viewModel::climbSpace,
        toggleSpace = viewModel::toggleSpace,
        chooseAllSpace = viewModel::chooseAllSpace,
        deleteChosenSpace = viewModel::deleteChosenSpace,
        compressChosenSpace = viewModel::compressChosenSpace,
        runEmptyFileScan = viewModel::runEmptyFileScan,
        toggleEmptyFile = viewModel::toggleEmptyFile,
        chooseAllEmptyFiles = viewModel::chooseAllEmptyFiles,
        deleteChosenEmptyFiles = viewModel::deleteChosenEmptyFiles,
        runDuplicateScan = viewModel::runDuplicateScan,
        toggleWatch = viewModel::toggleWatch,
        toggleTracking = viewModel::toggleTracking,
        openTracking = viewModel::openTracking,
        closeTracking = viewModel::closeTracking,
        dismissWatchNotices = viewModel::dismissWatchNotices,
        dismissUndone = viewModel::dismissUndone,
        submitTypedPath = viewModel::submitTypedPath,
        openPathSuggestion = viewModel::openPathSuggestion,
        dismissPathMissing = viewModel::dismissPathMissing,
        runStorageScan = viewModel::runStorageScan,
        deleteEmptyFolders = viewModel::deleteEmptyFolders,
        dismissMessage = viewModel::dismissMessage,
        dismissError = viewModel::dismissError,
    )
}
