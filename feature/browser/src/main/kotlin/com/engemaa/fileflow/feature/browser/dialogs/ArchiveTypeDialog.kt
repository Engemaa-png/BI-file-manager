package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.archive.ArchiveType
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.R

/**
 * Which type to compress with, asked only when there is a choice.
 *
 * The list comes from Settings for compressing: a type switched off there never
 * appears, and when only one is left the app does not ask at all. Extraction uses
 * the same dialog only after a first attempt failed, so it offers every method
 * rather than the ones switched on for compressing.
 */
@Composable
internal fun ArchiveTypeDialog(
    types: List<ArchiveType>,
    title: String = "Compress as",
    onPick: (ArchiveType) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            DialogBody {
                types.forEach { type ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(type) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(text = type.label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = stringResource(R.string.archive_type_a_file, type.extension),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
