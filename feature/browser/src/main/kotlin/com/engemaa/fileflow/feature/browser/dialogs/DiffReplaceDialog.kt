package com.engemaa.fileflow.feature.browser.dialogs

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.TextReplace
import com.engemaa.fileflow.feature.browser.R

/**
 * The smart replace, inside the comparison.
 *
 * He asked for it by name: replace every "hella" with "hello" and say how many places will
 * change before anything does. The count is worked out with the same rule the comparison is
 * using, so a case-insensitive comparison counts the places a case-insensitive replace would
 * touch, and the number on this screen is the number that changes.
 */
@Composable
fun DiffReplaceDialog(
    firstText: String,
    secondText: String,
    ignoreCase: Boolean,
    onReplace: (String, String) -> Unit,
    onDismiss: () -> Unit,
    /** What the fields start with, which a render sets so a real question is on screen. */
    initialFind: String = "",
    initialReplace: String = "",
) {
    var find by remember { mutableStateOf(initialFind) }
    var replace by remember { mutableStateOf(initialReplace) }
    val places = TextReplace.count(firstText, find, ignoreCase) +
        TextReplace.count(secondText, find, ignoreCase)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.compare_replace_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.compare_replace_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = find,
                    onValueChange = { find = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.compare_replace_find)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = replace,
                    onValueChange = { replace = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.compare_replace_with)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = when {
                        find.isEmpty() -> stringResource(R.string.compare_replace_waiting)
                        places == 0 -> stringResource(R.string.compare_replace_none)
                        places == 1 -> stringResource(R.string.compare_replace_one)
                        else -> stringResource(R.string.compare_replace_many, places)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (places > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = find.isNotEmpty() && places > 0,
                onClick = { onReplace(find, replace) },
            ) { Text(stringResource(R.string.compare_replace_action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.compare_replace_cancel))
            }
        },
    )
}
