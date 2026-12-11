package com.engemaa.fileflow.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.operations.FileOperationEngine
import com.engemaa.fileflow.core.storage.StorageRoot
import com.engemaa.fileflow.core.storage.android.SafStorageProvider
import com.engemaa.fileflow.feature.browser.BrowserEvent
import com.engemaa.fileflow.feature.browser.BrowserScreen
import com.engemaa.fileflow.feature.browser.BrowserViewModel
import com.engemaa.fileflow.feature.browser.rememberBrowserActions

/**
 * Wires one granted folder to the browser: provider, operation engine, ZIP
 * bridge and view model. Everything is remembered per folder, so opening a
 * different folder starts clean instead of reusing stale state.
 */
@Composable
internal fun BrowserHost(root: StorageRoot) {
    val context = LocalContext.current
    val treeUri = remember(root.id) { Uri.parse(root.id) }
    val provider = remember(root.id) { SafStorageProvider(context, treeUri) }
    val engine = remember(provider) { FileOperationEngine(provider) }
    val bridge = remember(provider) { SafArchiveBridge(provider) }

    val viewModel: BrowserViewModel = viewModel(
        key = root.id,
        factory = BrowserViewModel.Factory {
            BrowserViewModel(
                provider = provider,
                engine = engine,
                archiveBridge = bridge,
                shareUriSource = provider,
                rootFolderId = provider.rootDocumentId,
                rootFolderName = root.displayName,
            )
        },
    )

    val state by viewModel.state.collectAsStateWithLifecycle()
    val actions = rememberBrowserActions(viewModel)

    LaunchedEffect(viewModel, provider) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.OpenFile -> openFile(context, provider, event.file)
                is BrowserEvent.ShareFiles -> shareFiles(context, event.uris)
            }
        }
    }

    BrowserScreen(state = state, actions = actions)
}

/** Hands the file to whichever app can open it. */
private fun openFile(context: Context, provider: SafStorageProvider, file: StorageFile) {
    val uri = provider.shareUriFor(file.id) ?: return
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
