package com.engemaa.fileflow.feature.browser

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.core.model.IconRules
import com.engemaa.fileflow.core.model.StorageFile

/**
 * Chooses an icon for one item, or for every file with the same extension.
 *
 * The two choices are separate on purpose: putting a star on one report should
 * not change every other file of that type, and changing a type should not need
 * the same tap on every file. The item's own icon wins when both are set.
 */
@Composable
internal fun IconPickerDialog(
    file: StorageFile,
    overrides: IconOverrides,
    onItemIcon: (FileIconChoice?) -> Unit,
    onExtensionIcon: (FileIconChoice?) -> Unit,
    onDismiss: () -> Unit,
) {
    val extension = IconRules.extensionKey(file.name, file.isDirectory)
    // Read as the start of a sentence, so the heading says "Every .txt file"
    // rather than "All every .txt file".
    val extensionLabel = if (file.isDirectory) {
        "Every folder"
    } else if (extension.isEmpty()) {
        "Every file with no extension"
    } else {
        "Every ." + extension + " file"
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
                    .heightIn(max = 560.dp)
                    // The dialog scrolls rather than clipping: two halves with a
                    // grid and a button row each do not fit on a small screen,
                    // and a control below the fold is a control that is missing.
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(text = "This item only", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "One file, whatever kind it is.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconChoicePicker(selected = itemChoice, onPick = onItemIcon)

                HorizontalDivider()

                Text(text = extensionLabel, style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Every file of this kind, in every folder. The item's own " +
                        "icon wins over this one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconChoicePicker(selected = extensionChoice, onPick = onExtensionIcon)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
