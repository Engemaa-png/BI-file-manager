package com.engemaa.fileflow.feature.browser.ports

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.engemaa.fileflow.core.archive.ArchiveLimits
import com.engemaa.fileflow.core.archive.SevenZArchiveReader
import com.engemaa.fileflow.core.archive.ZipArchiveReader
import com.engemaa.fileflow.core.model.PreviewKind
import com.engemaa.fileflow.core.model.PreviewRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.engemaa.fileflow.feature.browser.dialogs.ArchiveBrowse
import com.engemaa.fileflow.feature.browser.dialogs.PreviewEntry
import com.engemaa.fileflow.feature.browser.dialogs.PreviewState
import com.engemaa.fileflow.feature.browser.pages.ArchiveFolderScreen

/**
 * An archive handed over by another app.
 *
 * The app is registered for zip and 7z, so opening one from a file manager or a
 * mail attachment lands here. The file is not copied into the app and nothing is
 * extracted: it is read through the permission Android grants for that one file,
 * and what it holds is listed.
 *
 * It opens in the same place a zip opened from inside the app does: full screen, named
 * after itself, with the folders inside it to walk into. He reported that coming from
 * Android's open-with still gave the old flat list of names while opening the same file
 * from inside the app gave the new place, and this is the reason: this path had its own
 * dialog and never reached the page.
 */
@Composable
fun IncomingArchive(
    uri: Uri,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var state by remember(uri) {
        mutableStateOf(PreviewState(name = "Archive", kind = PreviewKind.ARCHIVE))
    }

    LaunchedEffect(uri) {
        state = readIncomingArchive(context, uri)
    }

    if (state.loading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    ArchiveFolderScreen(
        state = state,
        onOpenFolder = { folder -> state = state.copy(folder = folder) },
        onUp = { state = state.copy(folder = ArchiveBrowse.parentOf(state.folder)) },
        onClose = onDismiss,
        // Nothing to extract to: another app handed over one file and no folder, so the
        // page opens without that button rather than offering a button that cannot work.
        onExtract = null,
    )
}

private suspend fun readIncomingArchive(context: Context, uri: Uri): PreviewState =
    withContext(Dispatchers.IO) {
        val name = displayName(context, uri)
        try {
            val limits = ArchiveLimits(maxEntries = PreviewRules.MAX_ARCHIVE_ENTRIES)
            val entries = context.contentResolver.openInputStream(uri)?.use { input ->
                if (name.endsWith(".7z", ignoreCase = true)) {
                    SevenZArchiveReader(limits).list(input)
                } else {
                    ZipArchiveReader(limits).list(input)
                }
            }
            if (entries == null) {
                return@withContext PreviewState(
                    name = name,
                    kind = PreviewKind.ARCHIVE,
                    loading = false,
                    note = "The app that opened this archive did not give access to it.",
                )
            }
            PreviewState(
                name = name,
                kind = PreviewKind.ARCHIVE,
                loading = false,
                note = if (entries.isEmpty()) "This archive is empty." else null,
                // The folders are kept: the place draws the folder he is standing in, so a
                // flat list of files would lose the shape of the archive.
                entries = entries.map {
                    PreviewEntry(path = it.path, size = it.size, isDirectory = it.isDirectory)
                },
            )
        } catch (error: Exception) {
            PreviewState(
                name = name,
                kind = PreviewKind.ARCHIVE,
                loading = false,
                note = "This archive could not be read from the app that opened it.",
            )
        }
    }

/** What the file is called where it came from, which is all the list needs. */
private fun displayName(context: Context, uri: Uri): String {
    val fromProvider = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()
    return fromProvider ?: uri.lastPathSegment ?: "Archive"
}
