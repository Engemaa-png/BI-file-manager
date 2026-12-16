package com.engemaa.fileflow.app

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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import com.engemaa.fileflow.feature.browser.DialogBody
import java.io.File

/**
 * Going to a folder by typing where it is.
 *
 * Walking down a tree is fine when the folder is near. When he knows the path, typing it is
 * the shorter way, and it is the only way to reach a folder whose parent is not one he wants
 * to look at on the way.
 *
 * It is only offered where a path can actually be honoured: with all files access the app
 * addresses folders by their real path, so the path he types is the path it opens. Under a
 * single granted folder Android hands out opaque document ids instead, and a typed path there
 * would be a promise the app cannot keep.
 */
@Composable
internal fun GoToPathDialog(
    home: String?,
    onDismiss: () -> Unit,
    onGo: (String) -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    val path = TypedPath.normalise(typed, home)
    val result = TypedPath.check(
        typed = typed,
        home = home,
        exists = { candidate -> File(candidate).exists() },
        isDirectory = { candidate -> File(candidate).isDirectory },
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to a folder by path") },
        text = {
            // The same body the other dialogs use: a plain Column in this slot is measured
            // with its intrinsic height and a text field inside it can loop forever.
            DialogBody {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    label = { Text("Path") },
                    placeholder = { Text("/storage/emulated/0/DCIM") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = TypedPath.message(result, path),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (result == TypedPathResult.OK) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = result == TypedPathResult.OK,
                onClick = { onGo(path) },
            ) { Text("Open") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
