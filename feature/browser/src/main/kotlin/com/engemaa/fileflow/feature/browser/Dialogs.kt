package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.FileNames
import com.engemaa.fileflow.core.model.StorageFile

/** Asks for a name, and says up front when the name cannot be used. */
@Composable
internal fun NameDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    hint: String? = null,
) {
    var value by remember { mutableStateOf(initialValue) }
    val valid = FileNames.isValid(value)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    singleLine = true,
                    isError = !valid,
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!valid) {
                    Text(
                        text = "Use a name with no slashes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else if (hint != null) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value) },
                enabled = valid,
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Deletion confirmation. It says plainly that the files are gone from the
 * device, because that is what happens: there is no recycle bin here yet.
 */
@Composable
internal fun DeleteDialog(
    files: List<StorageFile>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val count = files.size
    val subject = if (count == 1) {
        "\"" + files.first().name + "\""
    } else {
        count.toString() + " items"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete " + subject + "?") },
        text = {
            Text(
                "This deletes them from the device straight away. Files deleted " +
                    "from a folder the app manages cannot be recovered from inside Catfe.",
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/** Actions for one file, opened from its row menu or a long press. */
@Composable
internal fun FileActionsDialog(
    file: StorageFile,
    canExtract: Boolean,
    isFavourite: Boolean,
    onRename: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onShare: () -> Unit,
    onExtract: () -> Unit,
    onProperties: () -> Unit,
    onIcon: () -> Unit,
    onTags: () -> Unit,
    onAddToCollection: () -> Unit,
    onPreview: () -> Unit,
    onCopyPath: () -> Unit,
    onToggleFavourite: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(file.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DialogAction("Rename", onRename)
                DialogAction("Copy", onCopy)
                DialogAction("Cut", onCut)
                if (!file.isDirectory) {
                    DialogAction("Share", onShare)
                }
                if (canExtract) {
                    DialogAction("Extract ZIP here", onExtract)
                }
                if (file.isDirectory) {
                    DialogAction(
                        label = if (isFavourite) {
                            "Remove from favourites"
                        } else {
                            "Add to favourites"
                        },
                        onClick = onToggleFavourite,
                    )
                }
                if (!file.isDirectory) {
                    DialogAction("Preview", onPreview)
                }
                DialogAction("Add to collection", onAddToCollection)
                DialogAction("Tags", onTags)
                DialogAction("Copy path", onCopyPath)
                DialogAction("Icon", onIcon)
                DialogAction("Properties", onProperties)
                DialogAction("Delete", onDelete, isDestructive = true)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun DialogAction(
    label: String,
    onClick: () -> Unit,
    isDestructive: Boolean = false,
) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            color = if (isDestructive) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
    }
}
