package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.R

/**
 * Picks a folder for a collection to create things in.
 *
 * Walks the storage the way the app's own folders are walked, rather than asking for a
 * path to type: the folder a collection creates in is a real folder on the device, and
 * choosing it is one tap down the tree. A folder that cannot be read is left out instead
 * of opening into an error.
 */
@Composable
fun FolderChooserDialog(
    startFolder: String?,
    title: String,
    onPick: (folderId: String, folderName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val start = startFolder?.takeIf { it.startsWith("/") && File(it).isDirectory }
        ?: "/storage/emulated/0"
    var current by remember { mutableStateOf(start) }
    val folders = remember(current) {
        File(current).listFiles()
            ?.filter { it.isDirectory && it.canRead() }
            ?.sortedBy { it.name.lowercase() }
            .orEmpty()
    }
    val parent = File(current).parent

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // A path is read left to right even on a right-to-left screen. Drawn in an
                // Arabic paragraph, "/DCIM" puts its slash at the end, which is a different
                // path; so the line is laid out the way the path is written, not the way the
                // screen is. The folder names below keep the screen's direction.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = current,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (parent != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { current = parent }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.chooser_up), style = MaterialTheme.typography.bodyMedium)
                    }
                    HorizontalDivider()
                }
                if (folders.isEmpty()) {
                    Text(
                        text = stringResource(R.string.chooser_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                folders.forEach { folder ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { current = folder.absolutePath }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(folder.name, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onPick(current, File(current).name.ifBlank { current }) },
            ) { Text(stringResource(R.string.chooser_use)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
