package com.engemaa.fileflow.feature.browser.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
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
import com.engemaa.fileflow.feature.browser.R

/**
 * The small dialog that asks what to call a search he is keeping.
 *
 * It is its own composable so it can be drawn on its own: a dialog that only ever appears from
 * inside another screen is a dialog nobody can look at, and this is the one screen of the
 * search work he has not seen.
 *
 * The name starts as the words he typed, because "type:pdf in:Work" is what the search is and
 * accepting it is then one tap; what he calls it is his to change.
 */
@Composable
fun SavedSearchNameDialog(
    initial: String,
    onDismiss: () -> Unit,
    onKeep: (String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.search_saved_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(stringResource(R.string.search_saved_name)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onKeep(name) },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.search_saved_keep)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
