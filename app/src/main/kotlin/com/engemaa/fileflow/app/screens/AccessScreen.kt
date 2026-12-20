package com.engemaa.fileflow.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.app.R
import com.engemaa.fileflow.core.storage.StorageRoot

/**
 * Shown when the app has no access to storage yet.
 *
 * It explains what the system screen is for before sending the user there,
 * because All files access is a large permission and a person deserves to
 * know why an app is asking. The narrower folder option stays available.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccessScreen(
    allFilesGranted: Boolean,
    onGrantAllFiles: () -> Unit,
    onChooseFolder: () -> Unit,
    savedRoots: List<StorageRoot>,
    onOpenRoot: (StorageRoot) -> Unit,
    onForgetRoot: (StorageRoot) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Catfe") }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                // The screen holds two paragraphs, a hint, two buttons and the
                // folders already added. Without this, a large text size on a
                // short phone pushed the buttons, the way to grant access among
                // them, off the bottom edge where nothing could scroll to them.
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.access_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.access_why),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.access_all_files),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onGrantAllFiles, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        if (allFilesGranted) R.string.access_open_again else R.string.access_open,
                    ),
                )
            }
            Text(
                text = stringResource(R.string.access_how),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text(
                text = stringResource(R.string.access_narrow_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.access_narrow_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.access_choose_folder))
            }

            if (savedRoots.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.access_folders_added),
                    style = MaterialTheme.typography.titleMedium,
                )
                // Laid out inside the scrolling column rather than in a lazy
                // list: a lazy list needs a height of its own, and inside a
                // scrolling parent it either takes none and shows nothing or
                // fights the parent for the gesture. A handful of saved folders
                // does not need recycling.
                Column(modifier = Modifier.fillMaxWidth()) {
                    savedRoots.forEach { root ->
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = root.displayName,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 12.dp),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                TextButton(onClick = { onOpenRoot(root) }) {
                                    Text(stringResource(R.string.access_open_folder))
                                }
                                TextButton(onClick = { onForgetRoot(root) }) {
                                    Text(stringResource(R.string.access_remove_folder))
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
