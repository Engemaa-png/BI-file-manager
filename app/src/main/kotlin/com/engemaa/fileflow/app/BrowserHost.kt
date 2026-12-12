package com.engemaa.fileflow.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.ShareUriSource
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.core.storage.StorageRoot
import com.engemaa.fileflow.feature.browser.BrowserEvent
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.FavouritesRepository
import com.engemaa.fileflow.feature.browser.ManualOrderRepository
import com.engemaa.fileflow.feature.browser.rememberBrowserActions

/**
 * Wires one storage root to the browser: provider, operation engine, ZIP
 * bridge and view model. Everything is remembered per root, so switching root
 * or access mode starts clean instead of reusing stale state.
 */
@Composable
internal fun BrowserHost(
    root: StorageRoot,
    provider: StorageProvider,
    accessLabel: String,
    rootOptions: List<StorageRoot> = emptyList(),
    onSelectRoot: (StorageRoot) -> Unit = {},
    onSwitchAccess: (() -> Unit)? = null,
    shortcuts: List<StorageFile> = emptyList(),
    favourites: FavouritesRepository? = null,
    manualOrder: ManualOrderRepository? = null,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: ((ThemeMode) -> Unit)? = null,
) {
    val context = LocalContext.current
    val engine = remember(provider) { FileOperationEngine(provider) }
    val bridge = remember(provider) { ProviderArchiveBridge(provider) }
    val shareSource = provider as? ShareUriSource

    val viewModel: BrowserViewModel = viewModel(
        key = root.id + "|" + provider.providerId,
        factory = BrowserViewModel.Factory {
            BrowserViewModel(
                provider = provider,
                engine = engine,
                archiveBridge = bridge,
                shareUriSource = shareSource,
                favouritesRepository = favourites,
                manualOrderRepository = manualOrder,
                rootFolderId = root.id,
                rootFolderName = root.displayName,
            )
        },
    )

    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = rememberBrowserActions(viewModel)

    LaunchedEffect(viewModel, provider) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.OpenFile -> openFile(context, shareSource, event.file)
                is BrowserEvent.ShareFiles -> shareFiles(context, event.uris)
            }
        }
    }

    BrowserScreen(
        state = state,
        actions = actions,
        header = {
            BrowserHeader(
                accessLabel = accessLabel,
                rootOptions = rootOptions,
                onSelectRoot = onSelectRoot,
                onSwitchAccess = onSwitchAccess,
                shortcuts = shortcuts,
                showShortcuts = state.crumbs.size == 1,
                onShortcut = viewModel::openFolderById,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
            )
        },
    )
}

/**
 * One line above the list that says which access mode is active, plus the
 * places the user can jump to. Naming the mode matters: the app behaves
 * differently with all files access and with a single granted folder.
 */
@Composable
private fun BrowserHeader(
    accessLabel: String,
    rootOptions: List<StorageRoot>,
    onSelectRoot: (StorageRoot) -> Unit,
    onSwitchAccess: (() -> Unit)?,
    shortcuts: List<StorageFile>,
    showShortcuts: Boolean,
    onShortcut: (String, String) -> Unit,
    themeMode: ThemeMode,
    onThemeModeChange: ((ThemeMode) -> Unit)?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = accessLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (onSwitchAccess != null) {
                TextButton(onClick = onSwitchAccess) { Text("Change") }
            }
            if (onThemeModeChange != null) {
                var themeMenuOpen by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { themeMenuOpen = true }) { Text("Theme") }
                    DropdownMenu(
                        expanded = themeMenuOpen,
                        onDismissRequest = { themeMenuOpen = false },
                    ) {
                        ThemeMode.entries.forEach { option ->
                            val label = themeLabel(option) +
                                if (option == themeMode) "  (current)" else ""
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    onThemeModeChange(option)
                                    themeMenuOpen = false
                                },
                            )
                        }
                    }
                }
            }
        }

        if (rootOptions.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                rootOptions.forEach { option ->
                    TextButton(onClick = { onSelectRoot(option) }) {
                        Text(option.displayName)
                    }
                }
            }
        }

        if (showShortcuts && shortcuts.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                shortcuts.forEach { shortcut ->
                    TextButton(onClick = { onShortcut(shortcut.id, shortcut.name) }) {
                        Text(shortcut.name)
                    }
                }
            }
        }
    }
}

/** Hands the file to whichever app can open it. */
private fun openFile(context: Context, shareSource: ShareUriSource?, file: StorageFile) {
    val uri = shareSource?.shareUriFor(file.id) ?: return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(Uri.parse(uri), file.mimeType ?: "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(intent)
    } catch (noApp: Exception) {
        // Nothing on the device claims that type; the list stays usable.
    }
}

/** Opens the Android share sheet for the selected files. */
private fun shareFiles(context: Context, uriStrings: List<String>) {
    if (uriStrings.isEmpty()) return
    val uris = ArrayList(uriStrings.map { Uri.parse(it) })
    val intent = if (uris.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_STREAM, uris.first())
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
    }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(intent, "Share with"))
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Follow the device"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}
