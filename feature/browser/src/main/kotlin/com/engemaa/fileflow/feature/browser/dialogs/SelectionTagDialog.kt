package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.R

/**
 * One tag, put on everything he has picked, or taken off it.
 *
 * Collections could be filled from a selection and tags could only be set one file at a time,
 * which is the wrong way round: a tag is the thing he reaches for when he has picked a dozen
 * files that belong together. The tags already in use are offered as chips, so the same word
 * is spelled the same way every time, and a new one is typed once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectionTagDialog(
    tags: List<String>,
    picked: Int,
    onApply: (tag: String, present: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var tag by remember { mutableStateOf("") }
    val ready = tag.trim().isNotEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.selection_tag_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.selection_tag_picked, picked),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (tags.isEmpty()) {
                    Text(
                        text = stringResource(R.string.selection_tag_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.forEach { existing ->
                            AssistChip(
                                onClick = { tag = existing },
                                label = { Text(existing) },
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it },
                    label = { Text(stringResource(R.string.selection_tag_field)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(tag.trim(), true) }, enabled = ready) {
                Text(stringResource(R.string.selection_tag_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = { onApply(tag.trim(), false) }, enabled = ready) {
                Text(stringResource(R.string.selection_tag_remove))
            }
        },
    )
}
