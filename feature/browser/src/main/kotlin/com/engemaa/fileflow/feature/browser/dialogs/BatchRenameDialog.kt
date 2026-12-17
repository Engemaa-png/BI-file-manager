package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.BatchRename
import com.engemaa.fileflow.core.model.RenameStep
import com.engemaa.fileflow.core.model.StorageFile

/**
 * Renames a selection by pattern, showing every new name before anything moves.
 *
 * The preview is the point: a batch rename that surprises somebody is a batch
 * rename that lost their files. A clash or an unusable name is shown on the row
 * that has it and the Apply button stays off.
 */
@Composable
internal fun BatchRenameDialog(
    files: List<StorageFile>,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pattern by remember { mutableStateOf("{name} {n}") }
    val steps = BatchRename.plan(files, pattern)
    val canApply = BatchRename.canApply(steps) && BatchRename.changes(steps).isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename " + files.size + " items") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    singleLine = true,
                    label = { Text("Pattern") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "{name} is the name without its extension, {ext} is the extension, " +
                        "{n} counts up from 1. The extension is kept when you leave it out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                steps.forEach { step -> RenamePreviewRow(step) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canApply,
                onClick = { onApply(pattern) },
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun RenamePreviewRow(step: RenameStep) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = step.file.name,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = FontFamily.Monospace,
            )
            Text(
                text = "-> " + step.newName,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = if (step.problem == null) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.error
                },
            )
            step.problem?.let { problem ->
                Text(
                    text = problem,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
