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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.SurfaceTint
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.ShareUriSource
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.core.storage.StorageRoot
import com.engemaa.fileflow.feature.browser.BrowserEvent
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.FavouritesRepository
import com.engemaa.fileflow.feature.browser.IconRepository
import com.engemaa.fileflow.feature.browser.LastFolderRepository
import com.engemaa.fileflow.feature.browser.ViewModeRepository
import com.engemaa.fileflow.feature.browser.OperationHistoryRepository
import com.engemaa.fileflow.feature.browser.SortRepository
import com.engemaa.fileflow.feature.browser.CollectionRepository
import com.engemaa.fileflow.feature.browser.TagRepository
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
    rootOptions: List<StorageRoot> = emptyList(),
    onSelectRoot: (StorageRoot) -> Unit = {},
    onSwitchAccess: (() -> Unit)? = null,
    switchAccessLabel: String? = null,
    onRequestAllFiles: (() -> Unit)? = null,
    offerAllFiles: Boolean = false,
    onOpenAccessSettings: () -> Unit = {},
    onDismissAccessOffer: () -> Unit = {},
    shortcuts: List<StorageFile> = emptyList(),
    favourites: FavouritesRepository? = null,
    manualOrder: ManualOrderRepository? = null,
    icons: IconRepository? = null,
    tags: TagRepository? = null,
    collections: CollectionRepository? = null,
    history: OperationHistoryRepository? = null,
    sort: SortRepository? = null,
    lastFolder: LastFolderRepository? = null,
    viewMode: ViewModeRepository? = null,
    theme: ThemeSettings = ThemeSettings(),
    onThemeChange: ((ThemeSettings) -> Unit)? = null,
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
                iconRepository = icons,
                tagRepository = tags,
                collectionRepository = collections,
                historyRepository = history,
                sortRepository = sort,
                lastFolderRepository = lastFolder,
                viewModeRepository = viewMode,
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
                is BrowserEvent.CopyPath -> copyPath(context, event.path)
            }
        }
    }

    BrowserScreen(
        state = state,
        actions = actions,
        // With a picture behind the app the screen keeps its own background
        // out of the way, so the picture is dimmed once, not twice.
        containerColor = if (theme.backgroundUri == null) {
            MaterialTheme.colorScheme.background
        } else {
            Color.Transparent
        },
        // A chosen surface colour is a wash of that colour over the theme's own
        // background, so the list keeps its contrast in light and dark alike.
        // With a picture behind the app the wash stays see-through, like the
        // panels above it.
        listTint = theme.surfaceTint?.let { chosen ->
            val painted = Color(SurfaceTint.painted(chosen, plainBackground().toArgb()))
            if (theme.backgroundUri == null) painted else painted.copy(alpha = SURFACE_ALPHA)
        },
        header = {
            BrowserHeader(
                rootOptions = rootOptions,
                onSelectRoot = onSelectRoot,
                onSwitchAccess = onSwitchAccess,
                switchAccessLabel = switchAccessLabel,
                onRequestAllFiles = onRequestAllFiles,
                offerAllFiles = offerAllFiles,
                folderName = root.displayName,
                onOpenAccessSettings = onOpenAccessSettings,
                onDismissAccessOffer = onDismissAccessOffer,
                shortcuts = shortcuts,
                showShortcuts = state.crumbs.size == 1,
                onShortcut = viewModel::openFolderById,
                theme = theme,
                onThemeChange = onThemeChange,
            )
        },
    )
}

/**
 * The row above the list.
 *
 * It holds the theme control and a small menu, plus the places the user can
 * jump to. The access mode is not written on the screen any more: once All
 * files access is granted there is nothing to say about it, and while it is
 * refused the app makes one offer and then stops. Switching between the two
 * modes lives in the menu, so it is reachable without being in the way.
 */
@Composable
private fun BrowserHeader(
    rootOptions: List<StorageRoot>,
    onSelectRoot: (StorageRoot) -> Unit,
    onSwitchAccess: (() -> Unit)?,
    switchAccessLabel: String?,
    onRequestAllFiles: (() -> Unit)?,
    offerAllFiles: Boolean,
    folderName: String,
    onOpenAccessSettings: () -> Unit,
    onDismissAccessOffer: () -> Unit,
    shortcuts: List<StorageFile>,
    showShortcuts: Boolean,
    onShortcut: (String, String) -> Unit,
    theme: ThemeSettings,
    onThemeChange: ((ThemeSettings) -> Unit)?,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onThemeChange != null) {
                var themeDialogOpen by remember { mutableStateOf(false) }
                TextButton(onClick = { themeDialogOpen = true }) { Text("Theme") }
                if (themeDialogOpen) {
                    ThemeDialog(
                        settings = theme,
                        onChange = onThemeChange,
                        onDismiss = { themeDialogOpen = false },
                    )
                }
            }

            if (onSwitchAccess != null || onRequestAllFiles != null) {
                var menuOpen by remember { mutableStateOf(false) }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (onRequestAllFiles != null) {
                            DropdownMenuItem(
                                text = { Text("Allow all files access") },
                                onClick = {
                                    menuOpen = false
                                    onRequestAllFiles()
                                },
                            )
                        }
                        if (onSwitchAccess != null && switchAccessLabel != null) {
                            DropdownMenuItem(
                                text = { Text(switchAccessLabel) },
                                onClick = {
                                    menuOpen = false
                                    onSwitchAccess()
                                },
                            )
                        }
                    }
                }
            }
        }

        if (offerAllFiles) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Catfe can only see " + folderName,
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "All files access is off. Turning it on lets the app browse " +
                            "the whole device, the way a file manager should.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismissAccessOffer) { Text("Not now") }
                        TextButton(onClick = onOpenAccessSettings) { Text("Open settings") }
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

/** The theme background with no alpha, for mixing a surface colour into. */
@Composable
private fun plainBackground(): Color {
    val background = MaterialTheme.colorScheme.background
    return Color(background.red, background.green, background.blue)
}

/** Puts a path on the clipboard and says so, because a clipboard is invisible. */
private fun copyPath(context: Context, path: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
    clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Path", path))
    android.widget.Toast.makeText(context, "Path copied", android.widget.Toast.LENGTH_SHORT).show()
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

