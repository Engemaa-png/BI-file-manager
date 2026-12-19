package com.engemaa.fileflow.feature.browser.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.SizeFormat
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.SecretEntry

/**
 * A hidden folder, browsed where it lives.
 *
 * The files are inside the app and stay there: this screen reads them from app storage and
 * opening it puts nothing back on the device. The way out is a button on the screen itself,
 * because a folder he can get into but not out of would be a trap. What it says is what it
 * does: inside the app, other apps cannot see these files, and nothing here claims
 * encryption.
 */
@Composable
fun SecretScreen(
    name: String,
    path: String,
    entries: List<SecretEntry>,
    lastPutBack: Int? = null,
    onOpenFolder: (String) -> Unit,
    onUp: () -> Unit,
    onClose: () -> Unit,
    onPutBack: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var picking by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = if (path.isEmpty()) onClose else onUp) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.secret_browse_back),
                    )
                }
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (entries.isNotEmpty()) {
                    TextButton(onClick = { picking = true }) {
                        Icon(
                            imageVector = Icons.Default.Upload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.secret_put_back))
                    }
                }
            }
            Text(
                text = stringResource(R.string.secret_inside_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (path.isNotEmpty()) {
                Text(
                    text = "/" + path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            lastPutBack?.let { count ->
                Text(
                    text = if (count == 0) {
                        stringResource(R.string.secret_put_back_failed)
                    } else {
                        pluralStringResource(R.plurals.secret_back_count, count, count)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            HorizontalDivider()
            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.secret_empty_folder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(entries, key = { it.path }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = entry.isFolder) { onOpenFolder(entry.path) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (entry.isFolder) {
                                    Icons.Default.Folder
                                } else {
                                    Icons.Default.InsertDriveFile
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.size(12.dp))
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = SizeFormat.of(entry.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (picking) {
        SecretPutBackDialog(
            entries = entries,
            onPutBack = { picked ->
                picking = false
                onPutBack(picked)
            },
            onDismiss = { picking = false },
        )
    }
}

/**
 * Which of the files here go back to the device.
 *
 * A folder picked here means everything inside it, so a whole tree can come out without
 * walking into it first. Nothing is picked to begin with: putting files back where other
 * apps can see them is his choice to make, not a default to undo.
 */
@Composable
private fun SecretPutBackDialog(
    entries: List<SecretEntry>,
    onPutBack: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var picked by remember { mutableStateOf(emptySet<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.secret_put_back_title)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.secret_put_back_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                // He asked for this: a folder with a lot in it made picking them one by one
                // the only way to put it all back, and the answer is the same every time.
                val allPicked = entries.isNotEmpty() && picked.size == entries.size
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            picked = if (allPicked) {
                                emptySet()
                            } else {
                                entries.mapTo(mutableSetOf()) { it.path }
                            }
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = allPicked,
                        onCheckedChange = { on ->
                            picked = if (on) {
                                entries.mapTo(mutableSetOf()) { it.path }
                            } else {
                                emptySet()
                            }
                        },
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.secret_put_back_select_all),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                LazyColumn(modifier = Modifier.height(280.dp)) {
                    items(entries, key = { it.path }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    picked = if (entry.path in picked) {
                                        picked - entry.path
                                    } else {
                                        picked + entry.path
                                    }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = entry.path in picked,
                                onCheckedChange = { on ->
                                    picked = if (on == true) picked + entry.path else picked - entry.path
                                },
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (picked.isEmpty()) {
                    Text(
                        text = stringResource(R.string.secret_put_back_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onPutBack(picked.toList()) },
                enabled = picked.isNotEmpty(),
            ) { Text(stringResource(R.string.secret_put_back_action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        },
    )
}
