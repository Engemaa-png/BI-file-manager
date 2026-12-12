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
import androidx.compose.material.icons.filled.Link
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
    onCreate: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val valid = CollectionRules.isValid(name)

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
                            }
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
                TextButton(
                    enabled = valid,
                    onClick = {
                        onCreate(CollectionRules.normalize(name))
                        name = ""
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
}

/** The entries of one collection, with missing ones marked so they can be cleared. */
@Composable
internal fun CollectionContentsDialog(
    collection: Collection,
    staleKeys: Set<String>,
    onOpenEntry: (CollectionEntry) -> Unit,
    onRemoveEntry: (CollectionEntry) -> Unit,
    onRemoveMissing: () -> Unit,
    onDismiss: () -> Unit,
) {
    val missing = collection.entries.count { staleKeys.contains(entryKey(it)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(collection.name) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (collection.entries.isEmpty()) {
                    Text(
                        text = "Nothing in this collection yet. Open a file's menu and choose " +
                            "Add to collection.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                collection.entries.forEach { entry ->
                    val isMissing = staleKeys.contains(entryKey(entry))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Link,
                            contentDescription = "Shortcut",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = !isMissing) { onOpenEntry(entry) }
                                .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                        ) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isMissing) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                            if (isMissing) {
                                Text(
                                    text = "This file is gone from that folder.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        TextButton(onClick = { onRemoveEntry(entry) }) { Text("Remove") }
                    }
                    HorizontalDivider()
                }

                if (missing > 0) {
                    TextButton(onClick = onRemoveMissing) {
                        Text("Remove " + missing + " missing")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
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
