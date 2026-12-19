package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry
import com.engemaa.fileflow.core.model.CollectionRules
import com.engemaa.fileflow.feature.browser.R

/**
 * The list of collections, with a field for a new one.
 *
 * The line at the top says what a collection is before anything is created:
 * entries are shortcuts, and the files stay where they are.
 */
@Composable
fun CollectionsDialog(
    collections: List<Collection>,
    onOpen: (String) -> Unit,
    onCreate: (String, String?, String?) -> Unit,
    onSetFolder: (String, String?, String?) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    startFolder: String? = null,
    /**
     * Opens the picker that puts files into a collection.
     *
     * Reported from the phone: a collection could only be filled by finding its files in
     * the list first, which meant leaving the collection and walking to the folder.
     */
    onAddFiles: (String) -> Unit = {},
) {
    var name by remember { mutableStateOf("") }
    val valid = CollectionRules.isValid(name)
    // The folder chosen for the collection about to be made, and the collection whose
    // folder is being changed, are two different questions asked with the same chooser.
    var newFolder by remember { mutableStateOf<Pair<String, String>?>(null) }
    var choosingFor by remember { mutableStateOf<Collection?>(null) }
    var choosingNew by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.collections_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.collections_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (collections.isEmpty()) {
                    Text(
                        text = stringResource(R.string.collections_none),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                collections.forEach { collection ->
                    Column {
                        // The name and its three lines get the whole width, and the actions
                        // sit on a line of their own under them. They used to share one row:
                        // three buttons measured first left the text a column about thirty
                        // pixels wide, so every line broke into fragments. The constraint was
                        // the buttons, not the sentence.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(collection.id) }
                                .padding(top = 8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(
                                    text = collection.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = pluralStringResource(
                                        R.plurals.collection_entries,
                                        collection.entries.size,
                                        collection.entries.size,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = collection.destinationFolderName
                                        ?.let { stringResource(R.string.collection_creates_in, it) }
                                        ?: stringResource(R.string.collection_no_folder),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { onAddFiles(collection.id) }) {
                                Text(stringResource(R.string.collection_add_files))
                            }
                            TextButton(onClick = { choosingFor = collection }) {
                                Text(stringResource(R.string.collection_folder))
                            }
                            TextButton(onClick = { onDelete(collection.id) }) {
                                Text(stringResource(R.string.menu_delete))
                            }
                        }
                        HorizontalDivider()
                    }
                }

                Text(
                    text = stringResource(R.string.collections_new),
                    style = MaterialTheme.typography.titleSmall,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    isError = name.isNotEmpty() && !valid,
                    label = { Text(stringResource(R.string.collection_name)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = newFolder?.second
                                ?.let { stringResource(R.string.collection_creates_in, it) }
                                ?: stringResource(R.string.collection_no_folder_chosen),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { choosingNew = true }) {
                        Text(stringResource(R.string.collection_folder))
                    }
                }
                TextButton(
                    enabled = valid,
                    onClick = {
                        onCreate(CollectionRules.normalize(name), newFolder?.first, newFolder?.second)
                        name = ""
                        newFolder = null
                    },
                ) {
                    Text(stringResource(R.string.collection_create))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        },
    )

    if (choosingNew) {
        FolderChooserDialog(
            startFolder = startFolder,
            title = stringResource(R.string.chooser_for_new_collection),
            onPick = { id, folderName ->
                newFolder = id to folderName
                choosingNew = false
            },
            onDismiss = { choosingNew = false },
        )
    }
    choosingFor?.let { collection ->
        FolderChooserDialog(
            startFolder = collection.destinationFolderId ?: startFolder,
            title = stringResource(R.string.chooser_for_collection, collection.name),
            onPick = { id, folderName ->
                onSetFolder(collection.id, id, folderName)
                choosingFor = null
            },
            onDismiss = { choosingFor = null },
        )
    }
}

/** Chooses which collection an item joins. */
@Composable
fun AddToCollectionDialog(
    fileName: String,
    collections: List<Collection>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    /**
     * Makes a collection and puts what he picked into it, without leaving the screen.
     *
     * Reported from the phone: with nothing to pick from, the only way in was to cancel the
     * selection, make a collection, and select everything again.
     */
    onCreateAndAdd: (String) -> Unit = {},
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_to_collection_title, fileName)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (collections.isEmpty()) {
                    Text(
                        text = stringResource(R.string.add_to_collection_none_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                collections.forEach { collection ->
                    TextButton(
                        onClick = { onPick(collection.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(collection.name)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text(stringResource(R.string.collections_new)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = { onCreateAndAdd(newName.trim()) },
                    enabled = CollectionRules.isValid(newName),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.add_to_collection_create))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

/** The key a missing entry is tracked under. */
internal fun entryKey(entry: CollectionEntry): String = entry.providerId + "|" + entry.fileId
