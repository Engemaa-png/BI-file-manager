package com.engemaa.fileflow.app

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.engemaa.fileflow.feature.browser.DialogBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding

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
    onBack: () -> Unit,
) {
    var groups by remember { mutableStateOf(store.groups()) }
    var editing by remember { mutableStateOf<IndexGroup?>(null) }
    var creating by remember { mutableStateOf(false) }
    var buildingId by remember { mutableStateOf<String?>(null) }
    var resultLine by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val now = System.currentTimeMillis()

    BackHandler { onBack() }

    fun reload() {
        groups = store.groups()
    }

    fun rebuild(group: IndexGroup) {
        buildingId = group.id
        resultLine = ""
        scope.launch {
            val built = buildIndexGroup(store, provider, rootFolderId, rootFolderName, group) {
                AutomationOnIndexScan.afterScan(context)
            }
            buildingId = null
            resultLine = buildReportLine(group, built)
            reload()
            onBuilt()
        }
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
                    contentDescription = "Back",
                )
            }
            Text(text = "Index groups", style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "An index is a picture of some of your files, kept on the device so " +
                    "a search can answer without walking every folder. A smart scan asks " +
                    "the indexes first and only walks the folders when they have nothing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (groups.isEmpty()) {
                Text(
                    text = "No index yet. Make one, choose what it covers, and build it.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            groups.forEach { group ->
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(text = group.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = group.describe(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = group.state.describe(now),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (buildingId == group.id) {
                        Text(
                            text = "Building " + group.name + "...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { rebuild(group) },
                            enabled = buildingId == null,
                        ) { Text("Rebuild") }
                        TextButton(
                            onClick = { editing = group },
                            enabled = buildingId == null,
                        ) { Text("Change") }
                        TextButton(
                            onClick = {
                                store.deleteGroup(group.id)
                                reload()
                                onBuilt()
                            },
                            enabled = buildingId == null,
                        ) { Text("Delete") }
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
                enabled = buildingId == null,
            ) { Text("New index") }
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
    var name by remember { mutableStateOf(group?.name ?: IndexGroupRules.nextName(existing)) }
    var kind by remember { mutableStateOf(group?.scope?.kind ?: IndexScopeKind.EVERYTHING) }
    var folders by remember { mutableStateOf(group?.scope?.folders ?: emptyList()) }
    var picking by remember { mutableStateOf(false) }
    var extensions by remember {
        mutableStateOf(group?.scope?.extensions?.sorted()?.joinToString(", ").orEmpty())
    }
    var updateMode by remember { mutableStateOf(group?.updateMode ?: IndexUpdateMode.MANUAL) }
    var frequency by remember { mutableStateOf(group?.frequency ?: IndexFrequency.DAILY) }
    val problem = IndexGroupRules.nameProblem(name, others, ignoreId = group?.id)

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
        title = { Text(if (group == null) "New index" else "Change the index") },
        text = {
            DialogBody {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    isError = problem != null,
                    supportingText = problem?.let { { Text(it) } },
                )

                SectionTitle("What it covers")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    FilterChip(
                        selected = kind == IndexScopeKind.EVERYTHING,
                        onClick = { kind = IndexScopeKind.EVERYTHING },
                        label = { Text("Everything") },
                    )
                    FilterChip(
                        selected = kind == IndexScopeKind.FOLDER,
                        onClick = { kind = IndexScopeKind.FOLDER },
                        enabled = currentFolderId != null,
                        label = { Text("This folder") },
                    )
                    FilterChip(
                        selected = kind == IndexScopeKind.EXTENSIONS,
                        onClick = { kind = IndexScopeKind.EXTENSIONS },
                        label = { Text("These types") },
                    )
                }
                when (kind) {
                    IndexScopeKind.FOLDER -> Column {
                        if (folders.isEmpty()) {
                            Text(
                                text = "No folder yet. Add the one you are in, then go to " +
                                    "another folder and add that too.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        folders.forEach { folder ->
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
                                ) { Text("Remove") }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { picking = true }) { Text("Choose folders") }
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
                            ) { Text("Add the one I am in") }
                        }
                    }

                    IndexScopeKind.EXTENSIONS -> OutlinedTextField(
                        value = extensions,
                        onValueChange = { extensions = it },
                        label = { Text("Types, e.g. py, txt") },
                        singleLine = true,
                        isError = scope.extensions.isEmpty(),
                    )

                    IndexScopeKind.EVERYTHING -> Text(
                        text = "Every folder the app can reach.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                SectionTitle("When it rebuilds")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IndexUpdateMode.entries.forEach { mode ->
                        FilterChip(
                            selected = updateMode == mode,
                            onClick = { updateMode = mode },
                            label = { Text(mode.label) },
                        )
                    }
                }
                if (updateMode == IndexUpdateMode.AUTOMATIC) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IndexFrequency.entries.forEach { option ->
                            FilterChip(
                                selected = frequency == option,
                                onClick = { frequency = option },
                                label = { Text(option.label) },
                            )
                        }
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
                            frequency = frequency,
                            state = group?.state ?: com.engemaa.fileflow.core.index.IndexState(),
                        ),
                    )
                },
                enabled = canSave,
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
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
            error = "That folder could not be read"
            emptyList()
        }
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choose folders") },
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
                            contentDescription = "Up one folder",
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
                        text = "This storage (" + rootFolderName + ")",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (rootPicked) "Added" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (loading) {
                    Text(text = "Reading...", style = MaterialTheme.typography.bodySmall)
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
                            text = if (picked) "Added" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                if (!loading && error.isEmpty() && children.isEmpty()) {
                    Text(
                        text = "No folders inside this one",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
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
