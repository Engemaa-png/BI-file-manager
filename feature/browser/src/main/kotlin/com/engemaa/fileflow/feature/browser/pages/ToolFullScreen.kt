package com.engemaa.fileflow.feature.browser.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.SizeFormat
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.dialogs.TreemapChart
import com.engemaa.fileflow.feature.browser.EmptyFolderScope
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.ToolsState
import com.engemaa.fileflow.feature.browser.HashSearch

/**
 * One tool, with the whole screen to itself.
 *
 * The sheet is where a tool is chosen; this is where its result is read. Each one gets the
 * room the sheet could not give it: a file to pick for a fingerprint and a button to copy it,
 * a scope and a tick per folder for the empty ones, a size to type for the largest files, and
 * a map of the space that is worth looking at rather than a thumbnail.
 */
@Composable
fun ToolFullScreen(
    tool: BrowserTool,
    state: ToolsState,
    /** The fingerprint search in flight, so the panel it was started from says it is running. */
    hashSearch: HashSearch? = null,
    files: List<StorageFile>,
    folderPath: String,
    /** What this phone calls internal storage in the language that is on. */
    storageRootWord: String = "",
    deviceStorageRootId: String? = null,
    onPickFile: (StorageFile) -> Unit,
    onCopyChecksum: () -> Unit,
    onCopyChecksumSha1: () -> Unit = {},
    onHashQuery: (String) -> Unit = {},
    onHashSearch: () -> Unit = {},
    /** The wide search he agreed to, and the answer that it is not needed. */
    onHashSearchWhole: () -> Unit = {},
    onHashDismissOffer: () -> Unit = {},
    onToggleComparePick: (StorageFile) -> Unit = {},
    onRunCompare: (List<StorageFile>) -> Unit = {},
    onScope: (EmptyFolderScope) -> Unit,
    onMinBytes: (Long) -> Unit,
    onRunLargest: () -> Unit,
    onRunLargestFull: () -> Unit = {},
    onRunSpace: () -> Unit = {},
    onRunSpaceFull: () -> Unit = {},
    onDrillSpace: (StorageFile) -> Unit = {},
    onClimbSpace: () -> Unit = {},
    onToggleSpace: (String) -> Unit = {},
    onChooseAllSpace: (Boolean) -> Unit = {},
    onDeleteChosenSpace: () -> Unit = {},
    onCompressChosenSpace: () -> Unit = {},
    onToggleLargest: (String) -> Unit = {},
    onChooseAllLargest: (Boolean) -> Unit = {},
    onDeleteChosenLargest: () -> Unit = {},
    onOpenLargest: (StorageFile) -> Unit = {},
    onRunEmptyFolders: () -> Unit,
    onRunEmptyFiles: () -> Unit = {},
    onToggleFolder: (String) -> Unit,
    onToggleEmptyFile: (String) -> Unit = {},
    onChooseAll: (Boolean) -> Unit,
    onChooseAllEmptyFiles: (Boolean) -> Unit = {},
    onDeleteChosen: () -> Unit,
    onDeleteChosenEmptyFiles: () -> Unit = {},
    onOpenFolder: (StorageFile) -> Unit,
    onBack: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.tools_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(tool.title), style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = folderPath.ifBlank { stringResource(R.string.tools_this_folder) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            when (tool) {
                BrowserTool.COMPARE -> ComparePickBody(
                    state = state,
                    files = files,
                    onToggle = onToggleComparePick,
                    onRun = onRunCompare,
                )
                BrowserTool.CHECKSUMS -> ChecksumBody(
                    onCopySha1 = onCopyChecksumSha1,
                    onQuery = onHashQuery,
                    onSearch = onHashSearch,
                    onSearchWhole = onHashSearchWhole,
                    onDismissOffer = onHashDismissOffer,
                    state = state,
                    files = files,
                    hashSearch = hashSearch,
                    onPickFile = onPickFile,
                    onCopy = onCopyChecksum,
                )
                BrowserTool.EMPTY_FOLDERS -> EmptyFoldersBody(
                    state = state,
                    storageRootWord = storageRootWord,
                    deviceStorageRootId = deviceStorageRootId,
                    onScope = onScope,
                    onRun = onRunEmptyFolders,
                    onToggle = onToggleFolder,
                    onChooseAll = onChooseAll,
                    onDeleteChosen = onDeleteChosen,
                    onOpenFolder = onOpenFolder,
                    onRunFiles = onRunEmptyFiles,
                    onToggleFile = onToggleEmptyFile,
                    onChooseAllFiles = onChooseAllEmptyFiles,
                    onDeleteChosenFiles = onDeleteChosenEmptyFiles,
                )
                BrowserTool.LARGEST -> LargestBody(
                    state = state,
                    onMinBytes = onMinBytes,
                    onRun = onRunLargest,
                    onRunFull = onRunLargestFull,
                    onToggle = onToggleLargest,
                    onChooseAll = onChooseAllLargest,
                    onDeleteChosen = onDeleteChosenLargest,
                    onOpen = onOpenLargest,
                )
                BrowserTool.SPACE -> SpaceBody(
                    state = state,
                    onRunHere = onRunSpace,
                    onRunFull = onRunSpaceFull,
                    onDrill = onDrillSpace,
                    onClimb = onClimbSpace,
                    onToggle = onToggleSpace,
                    onChooseAll = onChooseAllSpace,
                    onDeleteChosen = onDeleteChosenSpace,
                    onCompressChosen = onCompressChosenSpace,
                )
                BrowserTool.DUPLICATES -> DuplicatesBody(state = state)
            }
        }
    }
}

@Composable
private fun ChecksumBody(
    state: ToolsState,
    files: List<StorageFile>,
    /** The fingerprint search in flight, so this panel says it is still going. */
    hashSearch: HashSearch? = null,
    onPickFile: (StorageFile) -> Unit,
    onCopy: () -> Unit,
    onCopySha1: () -> Unit = {},
    onQuery: (String) -> Unit = {},
    onSearch: () -> Unit = {},
    onSearchWhole: () -> Unit = {},
    onDismissOffer: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize()) {
        val chosen = state.checksumFile
        if (chosen != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(chosen.name, style = MaterialTheme.typography.titleSmall)
                    val digest = state.checksum
                    Text(
                        text = digest ?: if (state.running != null) {
                            stringResource(R.string.tools_working_fingerprint)
                        } else {
                            stringResource(R.string.tools_no_fingerprint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (digest != null) {
                        TextButton(onClick = onCopy) { Text(stringResource(R.string.tools_copy_fingerprint)) }
                    }
                    // He asked for the shorter one beside it: some places publish a SHA-1 and
                    // not a SHA-256, and comparing needs the same length on both sides.
                    state.checksumSha1?.let { shorter ->
                        Text(
                            text = stringResource(R.string.tools_sha1) + " " + shorter,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onCopySha1) {
                            Text(stringResource(R.string.tools_copy_sha1))
                        }
                    }
                }
            }
        }
        // Finding a file by its fingerprint: he asked for it inside both, with the warning
        // that hashing everything is not instant.
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.tools_hash_search),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = stringResource(R.string.tools_hash_search_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // The search keeps running when he leaves this page, so it says here that it is
            // still going rather than leaving the panel looking as if nothing happened.
            hashSearch?.let { search ->
                if (!search.running && search.stoppedShort) {
                    Text(
                        text = stringResource(
                            R.string.tools_hash_stopped,
                            pluralStringResource(
                                R.plurals.tools_hash_hashed,
                                search.hashed,
                                search.hashed,
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (search.running) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(
                            R.string.tools_hash_running,
                            pluralStringResource(
                                R.plurals.tools_hash_hashed,
                                search.hashed,
                                search.hashed,
                            ),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.hashQuery,
                    onValueChange = onQuery,
                    singleLine = true,
                    label = { Text(stringResource(R.string.tools_hash_field)) },
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onSearch) {
                    Text(stringResource(R.string.tools_hash_find))
                }
            }
            state.hashScanned?.let { scanned ->
                Text(
                    text = if (state.hashMatches.isEmpty()) {
                        stringResource(R.string.tools_hash_none, scanned)
                    } else {
                        stringResource(R.string.tools_hash_found, state.hashMatches.size, scanned)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.hashMatches.forEach { file ->
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            // Nothing nearby is the moment to ask, not to hash the whole phone on his
            // behalf: he asked for the search to look around first and for the wide one to
            // be his choice.
            if (state.hashOfferWhole) {
                Text(
                    text = stringResource(R.string.tools_hash_offer),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onSearchWhole) {
                        Text(stringResource(R.string.tools_hash_search_all))
                    }
                    TextButton(onClick = onDismissOffer) {
                        Text(stringResource(R.string.tools_hash_not_now))
                    }
                }
            }
        }
        Text(
            text = if (chosen == null) {
                stringResource(R.string.tools_pick_file)
            } else {
                stringResource(R.string.tools_pick_another)
            },
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        )
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(files) { file ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPickFile(file) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(file.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(
                        text = if (file.id == chosen?.id) stringResource(R.string.tools_picked) else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun EmptyFoldersBody(
    state: ToolsState,
    storageRootWord: String,
    deviceStorageRootId: String?,
    onScope: (EmptyFolderScope) -> Unit,
    onRun: () -> Unit,
    onToggle: (String) -> Unit,
    onChooseAll: (Boolean) -> Unit,
    onDeleteChosen: () -> Unit,
    onOpenFolder: (StorageFile) -> Unit,
    onRunFiles: () -> Unit,
    onToggleFile: (String) -> Unit,
    onChooseAllFiles: (Boolean) -> Unit,
    onDeleteChosenFiles: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.tools_where_to_look), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
                onClick = { onScope(EmptyFolderScope.THIS_FOLDER) },
                label = { Text(stringResource(R.string.tools_only_this_folder)) },
                leadingIcon = if (state.scope == EmptyFolderScope.THIS_FOLDER) {
                    { Text("✓") }
                } else {
                    null
                },
            )
            AssistChip(
                onClick = { onScope(EmptyFolderScope.EVERYTHING) },
                label = { Text(stringResource(R.string.tools_everything_under)) },
                leadingIcon = if (state.scope == EmptyFolderScope.EVERYTHING) {
                    { Text("✓") }
                } else {
                    null
                },
            )
        }
        Button(onClick = onRun) { Text(stringResource(R.string.tools_look_for_empty)) }
        if (state.running != null) {
            Text(state.running, style = MaterialTheme.typography.bodySmall)
        }
        if (state.emptyFolders.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onChooseAll(true) }) { Text(stringResource(R.string.tools_tick_all)) }
                TextButton(onClick = { onChooseAll(false) }) { Text(stringResource(R.string.tools_untick_all)) }
            }
            state.emptyFolders.forEach { folder ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = folder.file.id in state.emptyChosen,
                        onCheckedChange = { onToggle(folder.file.id) },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(folder.file.name, style = MaterialTheme.typography.bodyMedium)
                        // Where it is, not what it is called: the trail from the folder he
                        // chose, cut in the middle when it is long so both ends stay readable.
                        // Where it is, read from where the scan started: the folders between
                        // that and the row, with internal storage named in the language on.
                        val above = state.emptyFolderRoot.map { crumb ->
                            if (crumb.id == deviceStorageRootId) storageRootWord else crumb.name
                        } + folder.trail
                        Text(
                            text = above.joinToString(" / ").ifBlank { folder.file.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(onClick = { onOpenFolder(folder.file) }) { Text(stringResource(R.string.tools_go_to_it)) }
                }
                HorizontalDivider()
            }
            // Only when there is something to delete: a button that cannot act is noise.
            if (state.emptyChosen.isNotEmpty()) {
                Button(onClick = onDeleteChosen) {
                    Text(stringResource(R.string.tools_delete_ticked, state.emptyChosen.size))
                }
            }
        }
        HorizontalDivider()
        // The other half of tidying up, in the tool where tidying up already happens: files
        // with nothing in them, found by the same where-to-look choice as the folders.
        Text(stringResource(R.string.tools_empty_files_title), style = MaterialTheme.typography.titleSmall)
        Button(onClick = onRunFiles) { Text(stringResource(R.string.tools_find_empty_files)) }
        if (state.emptyFiles.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onChooseAllFiles(true) }) { Text(stringResource(R.string.tools_tick_all)) }
                TextButton(onClick = { onChooseAllFiles(false) }) { Text(stringResource(R.string.tools_untick_all)) }
            }
            state.emptyFiles.forEach { file ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = file.file.id in state.emptyFileChosen,
                        onCheckedChange = { onToggleFile(file.file.id) },
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(file.file.name, style = MaterialTheme.typography.bodyMedium)
                        val above = state.emptyFolderRoot.map { crumb ->
                            if (crumb.id == deviceStorageRootId) storageRootWord else crumb.name
                        } + file.trail
                        Text(
                            text = above.joinToString(" / ").ifBlank { file.file.name },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HorizontalDivider()
            }
            if (state.emptyFileChosen.isNotEmpty()) {
                Button(onClick = onDeleteChosenFiles) {
                    Text(stringResource(R.string.tools_delete_ticked, state.emptyFileChosen.size))
                }
            }
        }
        state.emptyFileCount?.let { count ->
            Text(
                text = if (count == 0) {
                    stringResource(R.string.tools_no_empty_files)
                } else {
                    pluralStringResource(R.plurals.tools_empty_files, count, count)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.emptyFilesStoppedEarly) {
            Text(
                text = stringResource(R.string.tools_scan_stopped),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.error?.let { message ->
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        state.emptyFolderCount?.let { count ->
            if (count == 0) {
                Text(
                    text = stringResource(R.string.tools_no_empty_folders),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Text(
                    text = pluralStringResource(R.plurals.tools_empty_folders, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (state.emptyFoldersStoppedEarly) {
            Text(
                text = stringResource(R.string.tools_scan_stopped),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The units a size can be typed in.
 *
 * Not everyone deals in bytes: a number with a unit beside it is what a person means by "a
 * hundred megabytes", and the bytes are the app's business, not his.
 */
private enum class SizeUnit(val bytes: Long, val label: String) {
    KILOBYTES(1024L, "KB"),
    MEGABYTES(1024L * 1024L, "MB"),
    GIGABYTES(1024L * 1024L * 1024L, "GB"),
    ;

    /** The biggest unit this size is a whole number of, so a saved size reads as it was typed. */
    companion object {
        fun bestFor(bytes: Long): SizeUnit = when {
            bytes > 0L && bytes % GIGABYTES.bytes == 0L -> GIGABYTES
            bytes > 0L && bytes % MEGABYTES.bytes == 0L -> MEGABYTES
            bytes > 0L && bytes % KILOBYTES.bytes == 0L -> KILOBYTES
            else -> MEGABYTES
        }

        /** The number to show for a size in this unit, rounded up so it is never less than he asked. */
        fun countFor(bytes: Long, unit: SizeUnit): Long =
            if (bytes <= 0L) 0L else (bytes + unit.bytes - 1L) / unit.bytes
    }
}

@Composable
private fun LargestBody(
    state: ToolsState,
    onMinBytes: (Long) -> Unit,
    onRun: () -> Unit,
    onRunFull: () -> Unit,
    onToggle: (String) -> Unit,
    onChooseAll: (Boolean) -> Unit,
    onDeleteChosen: () -> Unit,
    onOpen: (StorageFile) -> Unit,
) {
    var unit by remember { mutableStateOf(SizeUnit.bestFor(state.minBytes)) }
    var typed by remember {
        mutableStateOf(
            SizeUnit.countFor(state.minBytes, unit).takeIf { it > 0L }?.toString().orEmpty(),
        )
    }
    // Everything that changes the size goes through here, so the number in the field and the
    // size the scan uses can never disagree.
    val setMinimum: (Long) -> Unit = { bytes ->
        typed = SizeUnit.countFor(bytes, unit).takeIf { it > 0L }?.toString().orEmpty()
        onMinBytes(bytes)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(R.string.tools_min_size), style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = typed,
            onValueChange = { text ->
                typed = text.filter { it.isDigit() }
                onMinBytes((typed.toLongOrNull() ?: 0L) * unit.bytes)
            },
            label = { Text(stringResource(R.string.tools_size)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SizeUnit.entries.forEach { candidate ->
                FilterChip(
                    selected = candidate == unit,
                    onClick = {
                        // The size stays what it is; only the way it is written changes.
                        val bytes = state.minBytes
                        unit = candidate
                        typed = SizeUnit.countFor(bytes, candidate).takeIf { it > 0L }?.toString().orEmpty()
                    },
                    label = { Text(candidate.label) },
                )
            }
        }
        if (state.minBytes > 0L) {
            Text(
                text = stringResource(R.string.tools_min_size_is, SizeFormat.of(state.minBytes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1_048_576L, 10_485_760L, 104_857_600L).forEach { size ->
                AssistChip(onClick = { setMinimum(size) }, label = { Text(SizeFormat.of(size)) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRun) { Text(stringResource(R.string.tools_in_this_folder)) }
            Button(onClick = onRunFull) { Text(stringResource(R.string.tools_full_scan)) }
        }
        Text(
            text = stringResource(R.string.tools_full_scan_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.running != null) {
            Text(state.running, style = MaterialTheme.typography.bodySmall)
        }
        state.error?.let { message ->
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        if (state.largest.isNotEmpty()) {
            Text(
                text = stringResource(
                    if (state.largestDeep) R.string.tools_found_by_full_scan else R.string.tools_found_here,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onChooseAll(true) }) { Text(stringResource(R.string.tools_tick_all)) }
                TextButton(onClick = { onChooseAll(false) }) { Text(stringResource(R.string.tools_untick_all)) }
            }
        }
        state.largest.forEach { file ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = file.id in state.largestChosen,
                    onCheckedChange = { onToggle(file.id) },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tools_file_size_line, file.name, SizeFormat.of(file.bytes)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = file.trail.joinToString(" / ").ifBlank { stringResource(R.string.tools_this_folder) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = {
                        onOpen(
                            StorageFile(
                                id = file.id,
                                name = file.name,
                                parentId = file.parentId,
                                isDirectory = false,
                                size = file.bytes,
                                modifiedAt = null,
                                mimeType = null,
                                providerId = file.providerId,
                            ),
                        )
                    },
                ) { Text(stringResource(R.string.tools_go_to_it)) }
            }
            HorizontalDivider()
        }
        if (state.largestChosen.isNotEmpty()) {
            Button(onClick = onDeleteChosen) {
                Text(stringResource(R.string.tools_delete_ticked, state.largestChosen.size))
            }
        }
        state.largestEntriesSeen?.let { seen ->
            Text(
                text = stringResource(
                    R.string.tools_entries_seen,
                    pluralStringResource(R.plurals.tools_entries, seen, seen),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.largestEntriesSeen != null && state.largest.isEmpty()) {
            Text(
                text = stringResource(R.string.tools_no_files_here),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.largestStoppedEarly) {
            Text(
                text = stringResource(R.string.tools_scan_stopped),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SpaceBody(
    state: ToolsState,
    onRunHere: () -> Unit,
    onRunFull: () -> Unit,
    onDrill: (StorageFile) -> Unit,
    onClimb: () -> Unit,
    onToggle: (String) -> Unit,
    onChooseAll: (Boolean) -> Unit,
    onDeleteChosen: () -> Unit,
    onCompressChosen: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRunHere) { Text(stringResource(R.string.tools_in_this_folder)) }
            Button(onClick = onRunFull) { Text(stringResource(R.string.tools_full_scan)) }
        }
        Text(
            text = stringResource(R.string.tools_space_full_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Where the numbers are about: the folder he walked into, one tap back out.
        state.spaceRoot?.let { root ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClimb) { Text(stringResource(R.string.tools_space_up)) }
                Text(
                    text = root.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Drilling in is a move, so it is shown as one: what is inside slides in from the
        // side the folder was on, and the numbers outside slide out the other way. A tap on
        // a block is a different gesture - the block itself opens - so that one grows out of
        // the picture instead of sliding, which is what he asked for when he marked the
        // space bar with "prees here".
        var openingTile by remember { mutableStateOf(false) }
        LaunchedEffect(state.spaceRoot?.id) { openingTile = false }
        AnimatedContent(
            targetState = state.spaceRoot?.id ?: "",
            transitionSpec = {
                if (openingTile) {
                    (scaleIn(initialScale = 0.82f) + fadeIn()) togetherWith fadeOut()
                } else {
                    (slideInHorizontally { width -> width / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { width -> -width / 3 } + fadeOut())
                }
            },
            label = "space-drill",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.treemap.isEmpty()) {
                    Text(
                        text = stringResource(R.string.tools_run_space),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    TreemapChart(
                        items = state.treemap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp),
                        // The blocks are the folders, and they are a way in only after a full
                        // scan: what "In this folder" measures is the picture of one level,
                        // and he said pressing it should show the list normally instead of
                        // taking him somewhere. After a full scan a block opens the same
                        // distribution screen for that folder, as if he had entered it and
                        // scanned it - which is what the tap does, since drilling measures
                        // the folder it lands in. The list below opens folders either way.
                        onTap = if (!state.spaceDeep) null else { index ->
                            val folder = state.space.getOrNull(index)
                            val id = folder?.id
                            if (folder != null && id != null) {
                                openingTile = true
                                onDrill(
                                    StorageFile(
                                        id = id,
                                        name = folder.name,
                                        parentId = folder.parentId,
                                        isDirectory = true,
                                        size = null,
                                        modifiedAt = null,
                                        mimeType = null,
                                        providerId = folder.providerId,
                                    ),
                                )
                            }
                        },
                    )
                }
                if (state.running != null) {
                    Text(state.running, style = MaterialTheme.typography.bodySmall)
                }
                if (state.space.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { onChooseAll(true) }) { Text(stringResource(R.string.tools_tick_all)) }
                        TextButton(onClick = { onChooseAll(false) }) { Text(stringResource(R.string.tools_untick_all)) }
                    }
                }
                // The counts are worded here, not in the scan: "1 files" is what a sentence built
                // where the language is unknown looks like.
                state.space.forEach { folder ->
                    val id = folder.id
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (id != null) {
                            Checkbox(
                                checked = id in state.spaceChosen,
                                onCheckedChange = { onToggle(id) },
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.tools_space_line,
                                    folder.name,
                                    SizeFormat.of(folder.bytes),
                                    pluralStringResource(R.plurals.tools_files, folder.files, folder.files),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            // Where it is, when the full scan found it below the folder he is in.
                            if (folder.trail.isNotEmpty()) {
                                Text(
                                    text = folder.trail.joinToString(" / "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (id != null) {
                            TextButton(
                                onClick = {
                                    onDrill(
                                        StorageFile(
                                            id = id,
                                            name = folder.name,
                                            parentId = folder.parentId,
                                            isDirectory = true,
                                            size = null,
                                            modifiedAt = null,
                                            mimeType = null,
                                            providerId = folder.providerId,
                                        ),
                                    )
                                },
                            ) { Text(stringResource(R.string.tools_open)) }
                        }
                    }
                    HorizontalDivider()
                }
                if (state.spaceChosen.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onCompressChosen) {
                            Text(stringResource(R.string.tools_compress_ticked, state.spaceChosen.size))
                        }
                        Button(onClick = onDeleteChosen) {
                            Text(stringResource(R.string.tools_delete_ticked, state.spaceChosen.size))
                        }
                    }
                }
            }
        }
        state.error?.let { message ->
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        state.spaceTotalBytes?.let { total ->
            Text(
                text = stringResource(R.string.tools_total_here, SizeFormat.of(total)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.spaceTotalBytes != null && state.space.isEmpty()) {
            Text(
                text = stringResource(R.string.tools_no_folders_here),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.spaceStoppedEarly) {
            Text(
                text = stringResource(R.string.tools_scan_stopped),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The duplicate scan's result: what the copies are, and what they cost.
 *
 * The scan hands back the facts and this words them, because a count built where the
 * language is unknown reads "1 files" in every language.
 */
@Composable
private fun DuplicatesBody(state: ToolsState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (state.running != null) {
            Text(state.running, style = MaterialTheme.typography.bodySmall)
        }
        state.error?.let { message ->
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        state.duplicates.forEach { group ->
            Text(
                text = stringResource(
                    R.string.tools_duplicate_line,
                    pluralStringResource(R.plurals.tools_copies, group.copies, group.copies),
                    group.name,
                    SizeFormat.of(group.bytes),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        state.duplicateWastedBytes?.let { wasted ->
            Text(
                text = stringResource(R.string.tools_wasted_space, SizeFormat.of(wasted)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.duplicateWastedBytes != null && state.duplicates.isEmpty()) {
            Text(
                text = stringResource(R.string.tools_no_duplicates),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * Choosing what to compare.
 *
 * Compare moved here from the top of the file list because he asked for it: the tools page is
 * where a tool is chosen, and its full screen is where there is room to tick more than two
 * files. The first one ticked is the one the rest are measured against, which the line above
 * the list says rather than leaving him to find out from the panels.
 */
@Composable
private fun ComparePickBody(
    state: ToolsState,
    files: List<StorageFile>,
    onToggle: (StorageFile) -> Unit,
    onRun: (List<StorageFile>) -> Unit,
) {
    val textFiles = files.filter { !it.isDirectory }
    val picked = textFiles.filter { it.id in state.comparePicked }
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.tools_compare_pick),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
        )
        Text(
            text = stringResource(R.string.tools_compare_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        Button(
            onClick = { onRun(picked) },
            enabled = picked.size >= 2,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
            Text(stringResource(R.string.tools_compare_run) + " (" + picked.size + ")")
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(textFiles) { file ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(file) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = file.id in state.comparePicked,
                        onCheckedChange = { onToggle(file) },
                    )
                    Text(
                        text = file.name,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (picked.firstOrNull()?.id == file.id) {
                        Text(
                            text = stringResource(R.string.tools_picked),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
