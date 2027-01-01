package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.feature.browser.written
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.clickable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.PreviewKind
import com.engemaa.fileflow.core.model.formatSize
import androidx.compose.ui.res.stringResource
import com.engemaa.fileflow.feature.browser.R

/**
 * What a file looks like without leaving the app.
 *
 * A picture is decoded once per open and scaled to fit; a text file is shown from
 * its start, in a monospaced font so lines stay aligned. Anything else says so
 * and points at opening the file in another app, which is the honest answer for
 * a format this app cannot draw.
 */
@Composable
fun PreviewDialog(
    state: PreviewState,
    onDismiss: () -> Unit,
    /** Opens a folder inside an archive, the way a folder in the list opens. */
    onOpenFolder: (String) -> Unit = {},
    /** Goes up one folder inside an archive. */
    onUp: () -> Unit = {},
    /** Unpacks the archive he is looking inside. */
    onExtract: () -> Unit = {},
) {
    val bitmap = remember(state.bytes) {
        val bytes = state.bytes
        if (state.kind == PreviewKind.IMAGE && bytes != null) {
            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } else {
            null
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(state.name) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                when {
                    state.loading -> CircularProgressIndicator()
                    state.note != null || state.noteWords != null -> Text(
                        text = state.noteWords?.let { written(LocalContext.current, it) }
                            ?: state.note.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    bitmap != null -> Image(
                        bitmap = bitmap,
                        contentDescription = stringResource(R.string.preview_of, state.name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    state.text != null -> Text(
                        text = state.text,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )

                    state.entries.isNotEmpty() -> {
                        val here = ArchiveBrowse.at(state.entries, state.folder)
                        Column {
                            val trail = ArchiveBrowse.trail(state.folder)
                            Text(
                                text = if (trail.isEmpty()) {
                                    state.name
                                } else {
                                    state.name + " / " + trail.joinToString(" / ")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            )
                            if (state.folder.isNotEmpty()) {
                                TextButton(onClick = onUp, contentPadding = PaddingValues(0.dp)) {
                                    Text(stringResource(R.string.archive_up))
                                }
                            }
                            Text(
                                text = pluralStringResource(
                                    R.plurals.preview_entries,
                                    here.folders.size + here.files.size,
                                    here.folders.size + here.files.size,
                                ) + " " + stringResource(R.string.preview_inside_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                            // Folders first, then files, the way the list shows a folder: going
                            // inside is the whole point of looking at an archive.
                            here.folders.forEach { folder ->
                                val path = if (state.folder.isEmpty()) folder else state.folder + "/" + folder
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenFolder(path) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = folder,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 8.dp),
                                    )
                                }
                            }
                            here.files.forEach { entry ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                    Text(
                                        text = ArchiveBrowse.nameOf(entry.path),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 2,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = formatSize(entry.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    else -> Text(
                        text = stringResource(R.string.preview_nothing),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
        },
        dismissButton = if (state.kind == PreviewKind.ARCHIVE && state.archiveFile != null) {
            {
                TextButton(onClick = onExtract) { Text(stringResource(R.string.archive_extract)) }
            }
        } else {
            null
        },
    )
}

/** What the preview sheet is showing. */
/** One line of an archive: what is inside it, and how big it is. */
data class PreviewEntry(
    val path: String,
    val size: Long,
    val isDirectory: Boolean,
)

data class PreviewState(
    val name: String,
    val kind: PreviewKind,
    val loading: Boolean = true,
    val bytes: ByteArray? = null,
    val text: String? = null,
    val note: String? = null,
    /**
     * A note made of a string resource, for the lines that must be in his language.
     *
     * The view model has no Context, so the line and its numbers travel here and the screen
     * writes them, the same way a message does.
     */
    val noteWords: com.engemaa.fileflow.feature.browser.Message.Words? = null,
    /**
     * The password that opened this archive, for the files inside it.
     *
     * Kept for as long as the archive is open and nowhere else: it is what lets the second
     * file inside a protected archive open without asking again.
     */
    val password: String? = null,
    /** What an archive holds, listed without unpacking it. */
    val entries: List<PreviewEntry> = emptyList(),
    /** The folder inside the archive he is standing in, empty at its top. */
    val folder: String = "",
    /** The archive itself, so it can be extracted from here. */
    val archiveFile: StorageFile? = null,
    /** What the listing adds up to: files, folders, size out, size in, and the ratio. */
    val inspection: com.engemaa.fileflow.core.archive.ArchiveInspection? = null,
    /** Whether the archive wants a password, which is worth knowing before tapping anything. */
    val encrypted: Boolean = false,
    /** The last checksum he asked for: which one, and what it came out as. */
    val checksumLabel: Int? = null,
    val checksumValue: String? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PreviewState) return false
        return name == other.name &&
            kind == other.kind &&
            loading == other.loading &&
            text == other.text &&
            note == other.note &&
            noteWords == other.noteWords &&
            password == other.password &&
            entries == other.entries &&
            folder == other.folder &&
            inspection == other.inspection &&
            encrypted == other.encrypted &&
            checksumLabel == other.checksumLabel &&
            checksumValue == other.checksumValue &&
            (bytes?.contentEquals(other.bytes) ?: (other.bytes == null))
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + kind.hashCode()
        result = 31 * result + loading.hashCode()
        result = 31 * result + (bytes?.contentHashCode() ?: 0)
        return result
    }
}
