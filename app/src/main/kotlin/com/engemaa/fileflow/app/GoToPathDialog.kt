package com.engemaa.fileflow.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.res.stringResource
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
 *
 * It is drawn as its own surface rather than as an alert dialog: an alert measures its body by
 * asking for the smallest it can be, and a text field cannot answer that question about
 * itself, so the two of them ask each other forever.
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
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.sheet_go_to_path),
                    style = MaterialTheme.typography.headlineSmall,
                )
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
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(
                        enabled = result == TypedPathResult.OK,
                        onClick = { onGo(path) },
                    ) { Text("Open") }
                }
            }
        }
    }
}
