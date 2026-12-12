package com.engemaa.fileflow.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.engemaa.fileflow.feature.browser.DialogBody

/**
 * The one time the app says the bin exists.
 *
 * He asked for a short explanation rather than a nag: it appears once, says what
 * the bin would do for him, offers to turn it on, and does not come back whether
 * he takes it or not. Turning it off again lives in Settings, where the rest of
 * the bin's choices are.
 */
@Composable
internal fun BinIntroDialog(
    onTurnOn: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keep deleted files for a while?") },
        text = {
            DialogBody {
                Text(
                    text = "Catfe can hold what you delete for a few days instead of removing it " +
                        "at once, so a file deleted by mistake can come back. It is off now, and " +
                        "you can change it any time in Settings, under Bin.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onTurnOn) { Text("Turn it on") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Not now") }
        },
    )
}
