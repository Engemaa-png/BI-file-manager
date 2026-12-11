package com.engemaa.fileflow.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.StorageRoot
import com.engemaa.fileflow.core.storage.android.SafRootStore
import com.engemaa.fileflow.core.storage.android.SafStorageProvider
import com.engemaa.fileflow.feature.browser.BrowserEvent
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.rememberBrowserActions

/**
 * The app shell: either the folder picker, when no folder has been granted
 * yet, or the browser for the last folder the user opened.
 */
@Composable
fun FileFlowApp() {
    val context = LocalContext.current
    val rootStore = remember { SafRootStore(context) }
    var roots by remember { mutableStateOf(rootStore.roots()) }
    var activeRootId by remember { mutableStateOf(rootStore.lastUsedRootId()) }

    val pickFolder = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val root = rootStore.save(uri)
            roots = rootStore.roots()
            rootStore.setLastUsedRootId(root.id)
            activeRootId = root.id
        }
    }

    val activeRoot = roots.firstOrNull { it.id == activeRootId }

    if (activeRoot == null) {
        FolderPickerScreen(
            roots = roots,
            onChooseFolder = { pickFolder.launch(null) },
            onOpenRoot = { root ->
                rootStore.setLastUsedRootId(root.id)
                activeRootId = root.id
            },
            onForgetRoot = { root ->
                rootStore.forget(root)
                roots = rootStore.roots()
            },
        )
    } else {
        BrowserHost(root = activeRoot)
    }
}

/**
 * First screen. It explains in one sentence what the permission the system
 * dialog grants actually allows, because "access to all files" is not what
 * the app asks for and it should not look like it is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderPickerScreen(
    roots: List<StorageRoot>,
    onChooseFolder: () -> Unit,
    onOpenRoot: (StorageRoot) -> Unit,
    onForgetRoot: (StorageRoot) -> Unit,
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("FileFlow") }) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Choose a folder to start",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = "Android gives an app access to one folder at a time. " +
                    "You pick it in the system dialog, and FileFlow can only see " +
                    "what is inside that folder. No other folder is touched, and " +
                    "no account or internet connection is needed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Button(onClick = onChooseFolder, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Folder, contentDescription = null)
                Text(text = "  Choose a folder")
            }

            if (roots.isNotEmpty()) {
                Text(
                    text = "Folders you added",
                    style = MaterialTheme.typography.titleMedium,
                )
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(roots, key = { it.id }) { root ->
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
                                TextButton(onClick = { onOpenRoot(root) }) { Text("Open") }
                                TextButton(onClick = { onForgetRoot(root) }) { Text("Remove") }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}
