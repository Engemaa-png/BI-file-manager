package com.engemaa.fileflow.app.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.engemaa.fileflow.core.index.IndexTypes
import com.engemaa.fileflow.core.index.IndexFileKind
import com.engemaa.fileflow.app.services.IndexBuilds
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.index.IndexFolder
import com.engemaa.fileflow.core.index.IndexFrequency
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexGroupRules
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.index.IndexUpdateMode
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.feature.browser.dialogs.DialogBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import com.engemaa.fileflow.app.automation.AutomationOnIndexScan
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.app.services.buildIndexGroup
import com.engemaa.fileflow.app.services.buildReportLine
import com.engemaa.fileflow.app.screens.defaultIndexName
import com.engemaa.fileflow.app.screens.describe
import com.engemaa.fileflow.app.screens.labelRes

/**
 * The index groups: one page, reached from the side sheet and from Settings.
 *
 * It is a page and not a sheet because it is a place he comes back to: he adds an
 * index, changes what it covers, and rebuilds it. The same composable is used by
 * both routes so the two can never drift into two different screens.
 */
@Composable
internal fun IndexGroupsScreen(
    store: SearchIndexStore,
    provider: StorageProvider,
    rootFolderId: String,
    rootFolderName: String,
    currentFolderId: String?,
    currentFolderPath: String,
    onBuilt: () -> Unit = {},
    /** An index built or thrown away, so the history can say so. */
    onRecorded: (com.engemaa.fileflow.core.model.LoggedOperationKind, String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
) {
    var groups by remember { mutableStateOf(store.groups()) }
    var editing by remember { mutableStateOf<IndexGroup?>(null) }
    var creating by remember { mutableStateOf(false) }
    var resultLine by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    // The build runs on the app's own job, so closing this page does not stop it and the
    // main screen keeps showing how far it has got.
    val runner = remember(store, provider.providerId, rootFolderId) {
        IndexBuilds.of(
            context = context,
            store = store,
            provider = provider,
            rootFolderId = rootFolderId,
            rootFolderName = rootFolderName,
        )
    }
    val buildProgress by runner.progress.collectAsState()
    val buildingId = buildProgress?.takeIf { it.running }?.groupId
    // The ones waiting their turn behind the build that is running.
    val waitingIds by runner.waiting.collectAsState()
    val now = System.currentTimeMillis()

    BackHandler { onBack() }

    fun reload() {
        groups = store.groups()
    }

    fun rebuild(group: IndexGroup) {
        resultLine = ""
        if (!runner.start(group)) {
            resultLine = context.getString(R.string.index_build_busy)
        }
    }

    // When the build lands, the line says what it did, and the page re-reads the groups so
    // the new build time shows without him pulling anything.
    LaunchedEffect(buildProgress?.running, buildProgress?.groupId) {
        val finished = buildProgress ?: return@LaunchedEffect
        if (finished.running) return@LaunchedEffect
        val group = store.group(finished.groupId) ?: return@LaunchedEffect
        val built = runner.lastResult
        resultLine = if (built == null) {
            context.getString(R.string.index_build_failed, group.name)
        } else {
            buildReportLine(context, group, built)
        }
        reload()
        onBuilt()
        onRecorded(com.engemaa.fileflow.core.model.LoggedOperationKind.INDEX_BUILD, group.name)
    }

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
                    contentDescription = stringResource(R.string.index_back),
                )
            }
            Text(
                text = stringResource(R.string.index_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.index_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (groups.isEmpty()) {
                Text(
                    text = stringResource(R.string.index_none),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            groups.forEach { group ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(text = group.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = group.describe(context),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = group.state.describe(context, now),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (buildingId == group.id) {
                        Text(
                            text = stringResource(R.string.index_building, group.name),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else if (group.id in waitingIds) {
                        Text(
                            text = stringResource(R.string.index_waiting),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // A build asked for while another is running waits its turn instead of
                        // being refused: he asked for three groups to be built, and the queue is
                        // what a person expects.
                        TextButton(
                            onClick = { rebuild(group) },
                            enabled = buildingId != group.id && group.id !in waitingIds,
                        ) { Text(stringResource(R.string.index_rebuild)) }
                        TextButton(
                            onClick = { editing = group },
                            enabled = buildingId != group.id,
                        ) { Text(stringResource(R.string.index_change)) }
                        TextButton(
                            onClick = {
                                store.deleteGroup(group.id)
                                reload()
                                onBuilt()
                                onRecorded(
                                    com.engemaa.fileflow.core.model.LoggedOperationKind.INDEX_DELETE,
                                    group.name,
                                )
                            },
                            enabled = buildingId != group.id,
                        ) { Text(stringResource(R.string.index_delete)) }
                    }
                }
                HorizontalDivider()
            }

            if (resultLine.isNotEmpty()) {
                Text(
                    text = resultLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Button(
                onClick = { creating = true },
            ) { Text(stringResource(R.string.index_new)) }
        }
    }

    if (creating || editing != null) {
        val editingGroup = editing
        IndexGroupDialog(
            group = editingGroup,
            existing = groups,
            provider = provider,
            rootFolderId = rootFolderId,
            rootFolderName = rootFolderName,
            currentFolderId = currentFolderId,
            currentFolderPath = currentFolderPath,
            onDismiss = {
                creating = false
                editing = null
            },
            onSave = { group ->
                store.saveGroup(group)
                reload()
                onBuilt()
                creating = false
                editing = null
            },
        )
    }
}

/** The form for one index: its name, what it covers, and when it rebuilds. */
@OptIn(ExperimentalLayoutApi::class)
/** The word for one kind of file, in the language that is on. */
/** How many of an existing group's extensions go into its first block when it is opened. */
private const val BLOCK_EXTENSIONS = 4

/** The choices that carry a number: every so many hours, days or weeks. */
private val clockFrequencies = listOf(
    IndexFrequency.HOURLY,
    IndexFrequency.DAILY,
    IndexFrequency.WEEKLY,
)

internal fun indexKindLabel(kind: IndexFileKind): Int = when (kind) {
    IndexFileKind.PHOTOS -> R.string.index_kind_photos
    IndexFileKind.VIDEOS -> R.string.index_kind_videos
    IndexFileKind.MUSIC -> R.string.index_kind_music
    IndexFileKind.DOCUMENTS -> R.string.index_kind_documents
    IndexFileKind.ARCHIVES -> R.string.index_kind_archives
    IndexFileKind.CODE -> R.string.index_kind_code
    IndexFileKind.APPS -> R.string.index_kind_apps
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IndexGroupDialog(
    group: IndexGroup?,
    existing: List<IndexGroup>,
    provider: StorageProvider,
    rootFolderId: String,
    rootFolderName: String,
    currentFolderId: String?,
    currentFolderPath: String,
    onDismiss: () -> Unit,
    onSave: (IndexGroup) -> Unit,
) {
    val others = existing.filter { it.id != group?.id }
    val context = androidx.compose.ui.platform.LocalContext.current
    var name by remember {
        mutableStateOf(group?.name ?: defaultIndexName(context, existing))
    }
    var kind by remember { mutableStateOf(group?.scope?.kind ?: IndexScopeKind.EVERYTHING) }
    var folders by remember { mutableStateOf(group?.scope?.folders ?: emptyList()) }
    var picking by remember { mutableStateOf(false) }
    // One block per type, which is how he builds it: a block holds the extensions of one kind
    // of thing. What is saved is the same set of extensions as before - this is how it is put
    // together, not what it means.
    val openingBlocks: List<Set<String>> =
        group?.scope?.extensions?.sorted()?.chunked(BLOCK_EXTENSIONS)?.map { it.toSet() }
            ?.ifEmpty { listOf(emptySet<String>()) }
            ?: listOf(emptySet())
    var blocks by remember { mutableStateOf(openingBlocks) }
    var extensions by remember {
        mutableStateOf(blocks.flatten().sorted().joinToString(", "))
    }
    var updateMode by remember { mutableStateOf(group?.updateMode ?: IndexUpdateMode.MANUAL) }
    var frequency by remember { mutableStateOf(group?.frequency ?: IndexFrequency.DAILY) }
    // The number he picks: "every 3 hours" and "every 2 weeks" are both a count and a unit.
    var every by remember { mutableStateOf((group?.every ?: 1).toString()) }
    val everyNumber = every.toIntOrNull()?.coerceIn(1, 99) ?: 1
    val problem = IndexGroupRules.nameProblem(name, others, ignoreId = group?.id)
    val problemLine = problem?.describe(context, name)

    val scope = when (kind) {
        IndexScopeKind.EVERYTHING -> IndexScope(kind = IndexScopeKind.EVERYTHING)
        IndexScopeKind.FOLDER -> IndexScope(kind = IndexScopeKind.FOLDER, folders = folders)

        IndexScopeKind.EXTENSIONS -> IndexScope(
            kind = IndexScopeKind.EXTENSIONS,
            extensions = extensions.split(",", " ")
                .map { it.trim().removePrefix(".").lowercase() }
                .filter { it.isNotEmpty() }
                .toSet(),
        )
    }
    val canSave = problem == null &&
        !(kind == IndexScopeKind.FOLDER && folders.isEmpty()) &&
        !(kind == IndexScopeKind.EXTENSIONS && scope.extensions.isEmpty())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (group == null) R.string.index_new else R.string.index_change_title,
                ),
            )
        },
        text = {
            DialogBody {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.index_name)) },
                    singleLine = true,
                    isError = problem != null,
                    supportingText = problemLine?.let { said -> { Text(said) } },
                )

                SectionTitle(stringResource(R.string.index_covers))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = kind == IndexScopeKind.EVERYTHING,
                        onClick = { kind = IndexScopeKind.EVERYTHING },
                        label = { Text(stringResource(R.string.index_scope_everything_chip)) },
                    )
                    FilterChip(
                        selected = kind == IndexScopeKind.FOLDER,
                        onClick = { kind = IndexScopeKind.FOLDER },
                        enabled = currentFolderId != null,
                        label = { Text(stringResource(R.string.index_scope_folder_chip)) },
                    )
                    FilterChip(
                        selected = kind == IndexScopeKind.EXTENSIONS,
                        onClick = { kind = IndexScopeKind.EXTENSIONS },
                        label = { Text(stringResource(R.string.index_scope_types_chip)) },
                    )
                }
                when (kind) {
                    IndexScopeKind.FOLDER -> Column {
                        if (folders.isEmpty()) {
                            Text(
                                text = stringResource(R.string.index_no_folder_yet),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        folders.forEach { folder ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = folder.path.ifEmpty { folder.name },
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = { folders = folders.filterNot { it.id == folder.id } },
                                    ) { Text(stringResource(R.string.index_remove)) }
                                }
                                // Whether this folder brings what is under it, said on the
                                // folder's own row: one folder of loose files and one of
                                // finished work want different answers, and the group's
                                // setting cannot say both.
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (folder.deep) {
                                                stringResource(R.string.index_folder_deep)
                                            } else {
                                                stringResource(R.string.index_folder_only)
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = folder.deep,
                                        onCheckedChange = { deep ->
                                            folders = folders.map {
                                                if (it.id == folder.id) it.copy(deep = deep) else it
                                            }
                                        },
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { picking = true }) {
                                Text(stringResource(R.string.index_choose_folders))
                            }
                            TextButton(
                                onClick = {
                                    if (currentFolderId != null &&
                                        folders.none { it.id == currentFolderId }
                                    ) {
                                        folders = folders + IndexFolder(
                                            id = currentFolderId,
                                            path = currentFolderPath,
                                            name = currentFolderPath.substringAfterLast('/')
                                                .ifEmpty { rootFolderName },
                                        )
                                    }
                                },
                                enabled = currentFolderId != null,
                            ) { Text(stringResource(R.string.index_add_current)) }
                        }
                    }

                    IndexScopeKind.EXTENSIONS -> {
                        // The kinds first: picking Photos is what a person means, and typing
                        // ten extensions by hand was the only way to say it before.
                        Text(
                            text = stringResource(R.string.index_types_kinds),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val chosenKinds = IndexTypes.kindsCoveredBy(
                                extensions.split(",", " ")
                                    .map { it.trim().removePrefix(".").lowercase() }
                                    .filter { it.isNotEmpty() }
                                    .toSet(),
                            )
                            IndexFileKind.entries.forEach { fileKind ->
                                FilterChip(
                                    selected = fileKind in chosenKinds,
                                    onClick = {
                                        val current = extensions.split(",", " ")
                                            .map { it.trim().removePrefix(".").lowercase() }
                                            .filter { it.isNotEmpty() }
                                            .toMutableSet()
                                        if (fileKind in chosenKinds) {
                                            current.removeAll(fileKind.extensions)
                                        } else {
                                            current.addAll(fileKind.extensions)
                                        }
                                        extensions = current.sorted().joinToString(", ")
                                    },
                                    label = { Text(stringResource(indexKindLabel(fileKind))) },
                                )
                            }
                        }
                        // One block per type: the extensions of one kind of thing, with the
                        // kinds as chips that fill that block. Adding another type adds a
                        // block rather than extending one long line of "pdf, png, ...".
                        blocks.forEachIndexed { blockIndex, block ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = stringResource(
                                                R.string.index_type_block,
                                                blockIndex + 1,
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (blocks.size > 1) {
                                            TextButton(
                                                onClick = {
                                                    blocks = blocks.filterIndexed { i, _ -> i != blockIndex }
                                                    extensions = blocks.flatten().sorted()
                                                        .joinToString(", ")
                                                },
                                            ) { Text(stringResource(R.string.index_remove)) }
                                        }
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        IndexFileKind.entries.forEach { fileKind ->
                                            val inBlock = fileKind.extensions.all { it in block }
                                            FilterChip(
                                                selected = inBlock,
                                                onClick = {
                                                    val now = if (inBlock) {
                                                        block - fileKind.extensions
                                                    } else {
                                                        block + fileKind.extensions
                                                    }
                                                    blocks = blocks.toMutableList().also {
                                                        it[blockIndex] = now
                                                    }
                                                    extensions = blocks.flatten().sorted()
                                                        .joinToString(", ")
                                                },
                                                label = { Text(stringResource(indexKindLabel(fileKind))) },
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = block.sorted().joinToString(", "),
                                        onValueChange = { typed ->
                                            val now = typed.split(",", " ")
                                                .map { it.trim().removePrefix(".").lowercase() }
                                                .filter { it.isNotEmpty() }
                                                .toSet()
                                            blocks = blocks.toMutableList().also {
                                                it[blockIndex] = now
                                            }
                                            extensions = blocks.flatten().sorted()
                                                .joinToString(", ")
                                        },
                                        label = { Text(stringResource(R.string.index_types_field)) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                        TextButton(
                            onClick = { blocks = blocks + listOf(emptySet<String>()) },
                        ) { Text(stringResource(R.string.index_type_add)) }
                        if (scope.extensions.isEmpty()) {
                            Text(
                                text = stringResource(R.string.index_types_none),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    IndexScopeKind.EVERYTHING -> Text(
                        text = stringResource(R.string.index_everything_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SectionTitle(stringResource(R.string.index_when_rebuilds))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IndexUpdateMode.entries.forEach { mode ->
                        FilterChip(
                            selected = updateMode == mode,
                            onClick = { updateMode = mode },
                            label = { Text(stringResource(mode.labelRes())) },
                        )
                    }
                }
                if (updateMode == IndexUpdateMode.AUTOMATIC) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IndexFrequency.entries
                            // "Every time the folder opens" is only a thing to say when the
                            // index is a set of folders. Offering it on any other index would
                            // be a choice that cannot happen.
                            .filter { it != IndexFrequency.ON_FOLDER_OPEN || folders.isNotEmpty() }
                            .forEach { option ->
                                FilterChip(
                                    selected = frequency == option,
                                    onClick = { frequency = option },
                                    label = { Text(stringResource(option.labelRes())) },
                                )
                            }
                    }
                    if (frequency in clockFrequencies) {
                        OutlinedTextField(
                            value = every,
                            onValueChange = { typed -> every = typed.filter { it.isDigit() }.take(3) },
                            label = { Text(stringResource(R.string.index_freq_count)) },
                            supportingText = {
                                Text(
                                    text = stringResource(R.string.index_rebuilt_every, everyNumber.describe(context, frequency)),
                                )
                            },
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        IndexGroup(
                            id = group?.id ?: "idx-" + System.currentTimeMillis(),
                            name = name.trim(),
                            scope = scope,
                            updateMode = updateMode,
                            frequency = if (frequency == IndexFrequency.ON_FOLDER_OPEN && folders.isEmpty()) {
                                IndexFrequency.DAILY
                            } else {
                                frequency
                            },
                            every = everyNumber,
                            state = group?.state ?: com.engemaa.fileflow.core.index.IndexState(),
                        ),
                    )
                },
                enabled = canSave,
            ) { Text(stringResource(R.string.index_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.index_cancel)) }
        },
    )

    if (picking) {
        FolderPickerDialog(
            provider = provider,
            rootFolderId = rootFolderId,
            rootFolderName = rootFolderName,
            chosen = folders,
            onToggle = { folder, add ->
                folders = if (add) {
                    if (folders.none { it.id == folder.id }) folders + folder else folders
                } else {
                    folders.filterNot { it.id == folder.id }
                }
            },
            onDismiss = { picking = false },
        )
    }
}

/**
 * Choosing the folders an index covers, by walking to them.
 *
 * Standing in a folder and adding it works only for the folder the browser is
 * showing, which is no help when the two folders he wants are in different places.
 * So the form browses: a folder is ticked where it is found, and going into it
 * does not untick it.
 */
@Composable
private fun FolderPickerDialog(
    provider: StorageProvider,
    rootFolderId: String,
    rootFolderName: String,
    chosen: List<IndexFolder>,
    onToggle: (IndexFolder, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var stack by remember { mutableStateOf(listOf(rootFolderName to rootFolderId)) }
    var children by remember { mutableStateOf<List<StorageFile>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(stack) {
        loading = true
        error = ""
        children = try {
            withContext(Dispatchers.IO) { provider.list(stack.last().second) }
                .filter { it.isDirectory }
                .sortedBy { it.name.lowercase() }
        } catch (failure: Exception) {
            error = context.getString(R.string.index_folder_unreadable)
            emptyList()
        }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.index_choose_folders)) },
        text = {
            DialogBody {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (stack.size > 1) stack = stack.dropLast(1)
                        },
                        enabled = stack.size > 1,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.index_up_one),
                        )
                    }
                    Text(
                        text = stack.joinToString(" / ") { it.first },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                // The top of the storage is a folder like any other, so it can be
                // ticked like one. An exception at the one row everybody sees first
                // would make the picker feel broken.
                val rootPicked = chosen.any { it.id == rootFolderId }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = rootPicked,
                        onCheckedChange = { checked ->
                            onToggle(
                                IndexFolder(
                                    id = rootFolderId,
                                    path = rootFolderName,
                                    name = rootFolderName,
                                ),
                                checked,
                            )
                        },
                    )
                    Text(
                        text = stringResource(R.string.index_storage_root, rootFolderName),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (rootPicked) stringResource(R.string.index_added) else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (loading) {
                    Text(
                        text = stringResource(R.string.index_reading),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (error.isNotEmpty()) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                children.forEach { folder ->
                    val path = stack.joinToString("/") { it.first } + "/" + folder.name
                    val picked = chosen.any { it.id == folder.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                stack = stack + (folder.name to folder.id)
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = picked,
                            onCheckedChange = { checked ->
                                onToggle(
                                    IndexFolder(
                                        id = folder.id,
                                        path = path,
                                        name = folder.name,
                                    ),
                                    checked,
                                )
                            },
                        )
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (picked) stringResource(R.string.index_added) else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (!loading && error.isEmpty() && children.isEmpty()) {
                    Text(
                        text = stringResource(R.string.index_none_inside),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.index_done)) }
        },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 8.dp),
    )
}
