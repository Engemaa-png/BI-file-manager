package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.FileIconKey
import com.engemaa.fileflow.core.model.IconRules
import com.engemaa.fileflow.core.model.StorageFile

/**
 * Chooses an icon for one item, or for every file with the same extension.
 *
 * The two choices are separate on purpose: putting a star on one report should
 * not change every other file of that type, and changing a type should not
 * need the same tap on every file. The item's own icon wins when both are set.
 */
@Composable
internal fun IconPickerDialog(
    file: StorageFile,
    overrides: com.engemaa.fileflow.core.model.IconOverrides,
    onItemIcon: (FileIconKey?) -> Unit,
    onExtensionIcon: (FileIconKey?) -> Unit,
    onDismiss: () -> Unit,
) {
    val extension = IconRules.extensionKey(file.name, file.isDirectory)
    val extensionLabel = if (file.isDirectory) {
        "every folder"
    } else if (extension.isEmpty()) {
        "files with no extension"
    } else {
        "every ." + extension + " file"
    }
    val itemChoice = overrides.byItem[IconRules.itemKey(file.providerId, file.id)]
    val extensionChoice = overrides.byExtension[extension]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Icon for " + file.name) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "This item only",
                    style = MaterialTheme.typography.titleSmall,
                )
                IconGrid(selected = itemChoice, onPick = onItemIcon)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onItemIcon(null) }) { Text("Use the default") }
                }

                Text(
                    text = "All " + extensionLabel,
                    style = MaterialTheme.typography.titleSmall,
                )
                IconGrid(selected = extensionChoice, onPick = onExtensionIcon)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onExtensionIcon(null) }) { Text("Use the default") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun IconGrid(selected: FileIconKey?, onPick: (FileIconKey) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 56.dp),
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(FileIconKey.entries) { key ->
            val isSelected = selected == key
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = CircleShape,
                    )
                    .clickable { onPick(key) }
                    .semantics { contentDescription = FileIcons.label(key) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FileIcons.vectorFor(key),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(24.dp),
                )
            }
        }
    }
}
