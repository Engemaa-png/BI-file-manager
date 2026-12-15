package com.engemaa.fileflow.feature.browser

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
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.Collection
import com.engemaa.fileflow.core.model.CollectionEntry
import com.engemaa.fileflow.core.model.CollectionRules

/**
 * The list of collections, with a field for a new one.
 *
 * The line at the top says what a collection is before anything is created:
 * entries are shortcuts, and the files stay where they are.
 */
@Composable
internal fun CollectionsDialog(
    collections: List<Collection>,
    onOpen: (String) -> Unit,
    onCreate: (String, String?, String?) -> Unit,
    onSetFolder: (String, String?, String?) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    startFolder: String? = null,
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
        title = { Text("Collections") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "A collection is a set of shortcuts to files in different " +
                        "folders. Nothing is copied or moved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (collections.isEmpty()) {
                    Text(
                        text = "No collections yet.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                collections.forEach { collection ->
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(collection.id) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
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
                                    text = collection.entries.size.toString() +
                                        if (collection.entries.size == 1) " entry" else " entries",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = collection.destinationFolderName?.let { "Creates in " + it }
                                        ?: "No folder yet: nothing can be created inside it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { choosingFor = collection }) { Text("Folder") }
                            TextButton(onClick = { onDelete(collection.id) }) { Text("Delete") }
                        }
                        HorizontalDivider()
                    }
                }

                Text(text = "A new collection", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    isError = name.isNotEmpty() && !valid,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = newFolder?.second?.let { "Creates in " + it } ?: "No folder chosen",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { choosingNew = true }) { Text("Folder") }
                }
                TextButton(
                    enabled = valid,
                    onClick = {
                        onCreate(CollectionRules.normalize(name), newFolder?.first, newFolder?.second)
                        name = ""
                        newFolder = null
                    },
                ) {
                    Text("Create")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )

    if (choosingNew) {
        FolderChooserDialog(
            startFolder = startFolder,
            title = "Folder for the new collection",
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
            title = "Folder for " + collection.name,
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
internal fun AddToCollectionDialog(
    fileName: String,
    collections: List<Collection>,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add " + fileName + " to a collection") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (collections.isEmpty()) {
                    Text(
                        text = "There are no collections yet. Open Collections from the top bar " +
                            "to make one.",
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
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** The key a missing entry is tracked under. */
internal fun entryKey(entry: CollectionEntry): String = entry.providerId + "|" + entry.fileId
