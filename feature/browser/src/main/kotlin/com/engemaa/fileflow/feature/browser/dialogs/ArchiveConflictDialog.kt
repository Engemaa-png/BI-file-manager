package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.engemaa.fileflow.core.archive.ArchiveConflictChoice
import com.engemaa.fileflow.core.archive.ZipSource
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.R

/**
 * What he is asked when two things would share a name inside an archive.
 *
 * It is a question with three ways out, and the name field is the first of them,
 * so the answer he types is the answer used. Asking here is the point: the same
 * clash found later, during extraction, can only be untangled by guessing.
 */
data class ArchiveConflictRequest(
    val type: com.engemaa.fileflow.core.archive.ArchiveType,
    val sources: List<ZipSource>,
    val duplicate: String,
    val remaining: List<String>,
)

@Composable
internal fun ArchiveConflictDialog(
    request: ArchiveConflictRequest,
    onResolve: (ArchiveConflictChoice, String?) -> Unit,
    onCancel: () -> Unit,
) {
    var name by remember(request.duplicate) { mutableStateOf("") }
    val count = request.sources.count { it.path == request.duplicate }

    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.conflict_dialog_title)) },
        text = {
            DialogBody {
                Text(
                    text = count.toString() + " of the files you picked would be called " +
                        request.duplicate + " inside the archive. What should happen to the " +
                        "later ones?",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.conflict_dialog_rename_to)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                )
                TextButton(
                    onClick = { onResolve(ArchiveConflictChoice.RENAME, name) },
                    enabled = name.isNotBlank() && name.trim() != request.duplicate,
                ) { Text(stringResource(R.string.conflict_dialog_rename)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onResolve(ArchiveConflictChoice.SUFFIX, null) }) {
                Text(stringResource(R.string.conflict_dialog_add_number))
            }
        },
        dismissButton = {
            TextButton(onClick = { onResolve(ArchiveConflictChoice.OVERWRITE, null) }) {
                Text(stringResource(R.string.conflict_dialog_overwrite))
            }
        },
    )
}
