package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.BatchRename
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.PatternWords
import com.engemaa.fileflow.core.model.RenameStep
import com.engemaa.fileflow.core.model.StorageFile
import androidx.compose.ui.res.pluralStringResource

/**
 * Renames a selection by pattern, showing every new name before anything moves.
 *
 * The preview is the point: a batch rename that surprises somebody is a batch
 * rename that lost their files. A clash or an unusable name is shown on the row
 * that has it and the Apply button stays off.
 */
@Composable
fun BatchRenameDialog(
    files: List<StorageFile>,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
    /** The text of a file, for a pattern that asks for one of its lines. */
    textOf: (StorageFile) -> String? = { null },
    /** Opens the guide's page on the pattern language. */
    onShowDocs: (() -> Unit)? = null,
    /** What the field starts with, which a render sets so a real pattern is on screen. */
    initialPattern: String = "{name} {n}",
) {
    var pattern by remember { mutableStateOf(initialPattern) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val plan = BatchRename.plan(files, pattern, textOf = textOf)
    val steps = plan.steps
    val canApply = plan.patternProblem == null &&
        BatchRename.canApply(steps) &&
        BatchRename.changes(steps).isNotEmpty()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                pluralStringResource(
                    R.plurals.rename_dialog_title,
                    files.size,
                    files.size,
                ),
            )
        },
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
                    label = { Text(stringResource(R.string.rename_dialog_pattern)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                // He asked for the notes here to go: the idea in one line, and a way through
                // to the page that explains every command.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.rename_idea),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (onShowDocs != null) {
                        TextButton(onClick = onShowDocs) {
                            Text(stringResource(R.string.rename_docs_button))
                        }
                    }
                }
                plan.patternProblem?.let { problem ->
                    Text(
                        text = PatternWords.problem(context, problem),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                steps.forEach { step -> RenamePreviewRow(step) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canApply,
                onClick = { onApply(pattern) },
            ) {
                Text(stringResource(R.string.rename_dialog_rename))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun RenamePreviewRow(step: RenameStep) {
    val context = androidx.compose.ui.platform.LocalContext.current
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
                    text = PatternWords.problem(context, problem),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
