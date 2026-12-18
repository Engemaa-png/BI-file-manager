package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import com.engemaa.fileflow.core.secret.SecretGesture
import com.engemaa.fileflow.feature.browser.R

/**
 * Hiding the folder he is standing in.
 *
 * Two things are said here in red before anything happens: the contents go into the app's
 * own storage, so uninstalling the app takes them; and nothing is encrypted. The gesture he
 * picks is how he will open it again from this folder.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HideFolderDialog(
    folderName: String,
    /** The files in the folder around this one: a double tap names one of them. */
    parentFiles: List<String> = emptyList(),
    onHide: (name: String, passphrase: String, gesture: SecretGesture, tapFile: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(folderName) }
    var passphrase by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var gesture by remember { mutableStateOf(SecretGesture.DOUBLE_TAP) }
    var tapFile by remember { mutableStateOf<String?>(null) }
    val agrees = passphrase.isNotEmpty() && passphrase == again
    val longEnough = passphrase.trim().length >= 4
    // A double tap needs a file in the folder around this one to land on. Without one, the
    // gesture could be recorded and never work, so the question will not let it be chosen.
    val needsFile = gesture == SecretGesture.DOUBLE_TAP && parentFiles.isEmpty()
    val ready = agrees && longEnough && !needsFile &&
        (gesture != SecretGesture.DOUBLE_TAP || tapFile != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.secret_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // The warning he asked for, in red, where the folder is made.
                Text(
                    text = stringResource(R.string.secret_warning),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.secret_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text(stringResource(R.string.secret_passphrase)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = again,
                    onValueChange = { again = it },
                    label = { Text(stringResource(R.string.secret_passphrase_again)) },
                    singleLine = true,
                    isError = again.isNotEmpty() && !agrees,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.secret_gesture),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecretGesture.entries.forEach { choice ->
                        FilterChip(
                            selected = choice == gesture,
                            onClick = { gesture = choice },
                            label = { Text(stringResource(gestureLabel(choice))) },
                        )
                    }
                }
                if (gesture == SecretGesture.DOUBLE_TAP) {
                    if (parentFiles.isEmpty()) {
                        Text(
                            text = stringResource(R.string.secret_tap_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.secret_tap_file),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            parentFiles.forEach { file ->
                                FilterChip(
                                    selected = file == tapFile,
                                    onClick = { tapFile = file },
                                    label = { Text(file, maxLines = 1) },
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onHide(name.trim(), passphrase, gesture, tapFile) },
                enabled = ready,
            ) {
                Text(stringResource(R.string.secret_hide))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

/** The word for one way of opening a hidden folder. */
internal fun gestureLabel(gesture: SecretGesture): Int = when (gesture) {
    SecretGesture.TOP -> R.string.secret_gesture_top
    SecretGesture.BOTTOM -> R.string.secret_gesture_bottom
    SecretGesture.DOUBLE_TAP -> R.string.secret_gesture_double_tap
}

/**
 * The passphrase question for a hidden folder.
 *
 * A wrong phrase says so and the question stays open: being thrown out of the folder he just
 * asked to open would be its own small punishment.
 */
@Composable
fun UnlockSecretDialog(
    name: String,
    onSubmit: (String) -> Boolean,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.secret_unlock_title) + ": " + name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        wrong = false
                    },
                    label = { Text(stringResource(R.string.secret_passphrase)) },
                    singleLine = true,
                    isError = wrong,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (wrong) {
                    Text(
                        text = stringResource(R.string.secret_wrong),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!onSubmit(text)) {
                        wrong = true
                    }
                },
                enabled = text.isNotEmpty(),
            ) {
                Text(stringResource(R.string.secret_unlock))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
