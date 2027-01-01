package com.engemaa.fileflow.feature.browser.pages

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.feature.browser.R
import com.engemaa.fileflow.feature.browser.dialogs.ArchiveBrowse
import com.engemaa.fileflow.feature.browser.dialogs.PreviewState
import com.engemaa.fileflow.feature.browser.written

/**
 * An archive opened as a place, on a page of its own.
 *
 * He asked for this in his words: the zip should open a real folder inside, named after the
 * archive, full screen, without extracting anything. So the page has the archive's name at the
 * top, the folders it holds as rows he can walk into, and the files beside them with their
 * sizes. Nothing is unpacked and nothing is copied: the folders are read from the archive.
 */
@Composable
fun ArchiveFolderScreen(
    state: PreviewState,
    onOpenFolder: (String) -> Unit,
    onUp: () -> Unit,
    onClose: () -> Unit,
    /** Extracting needs a folder to extract into. Another app's archive has none, so null
     *  leaves the button out rather than offering one that cannot work. */
    onExtract: (() -> Unit)?,
    /** One file out of the archive, opened without unpacking the rest of it. */
    onOpenFile: (String) -> Unit = {},
    /** The archive's own CRC-32, read through the stream. */
    onCrc: () -> Unit = {},
    /** The archive's own SHA-256. */
    onSha: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var bySize by remember { mutableStateOf(false) }
    val inside = state.folder
    val here = ArchiveBrowse.at(state.entries, inside)
    val files = here.files
        .filter { query.isBlank() || ArchiveBrowse.nameOf(it.path).contains(query.trim(), ignoreCase = true) }
        .let { shown ->
            // The sort is his, and it only orders: searching narrows, sorting arranges.
            if (bySize) shown.sortedByDescending { it.size } else shown.sortedBy { ArchiveBrowse.nameOf(it.path).lowercase() }
        }
    // Back walks up through the archive before it leaves it, which is what a folder does.
    BackHandler { if (inside.isEmpty()) onClose() else onUp() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { if (inside.isEmpty()) onClose() else onUp() }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.archive_place_back),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (inside.isEmpty()) {
                            stringResource(R.string.archive_place_top)
                        } else {
                            inside
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onExtract != null) {
                    TextButton(onClick = onExtract) {
                        Text(stringResource(R.string.archive_place_extract))
                    }
                }
            }
            // Why the archive could not be read, or what was done to open it: an archive that
            // fails to open used to show an empty page, which reads as an empty archive.
            val noteLine = state.noteWords?.let { written(LocalContext.current, it) } ?: state.note
            if (noteLine != null) {
                Text(
                    text = noteLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            val inspection = state.inspection
            if (inspection != null) {
                Text(
                    text = stringResource(
                        R.string.archive_inspect_counts,
                        inspection.files,
                        inspection.folders,
                    ) + "  ·  " + stringResource(
                        R.string.archive_inspect_sizes,
                        sizeText(inspection.unpackedBytes),
                        sizeText(inspection.packedBytes),
                        ratioText(inspection.ratio),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                if (state.encrypted) {
                    Text(
                        text = stringResource(R.string.archive_inspect_encrypted),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                if (inspection.warnings.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.archive_inspect_warnings),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    )
                    inspection.warnings.forEach { warning ->
                        Text(
                            text = stringResource(warning.labelRes()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onCrc) {
                    Text(stringResource(R.string.archive_check_crc))
                }
                TextButton(onClick = onSha) {
                    Text(stringResource(R.string.archive_check_sha))
                }
            }
            state.checksumLabel?.let { label ->
                Text(
                    text = stringResource(label, state.checksumValue.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.archive_inspect_search)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = !bySize,
                    onClick = { bySize = false },
                    label = { Text(stringResource(R.string.archive_inspect_sort_name)) },
                )
                FilterChip(
                    selected = bySize,
                    onClick = { bySize = true },
                    label = { Text(stringResource(R.string.archive_inspect_sort_size)) },
                )
            }
            HorizontalDivider()
            if (here.folders.isEmpty() && here.files.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.archive_place_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(here.folders, key = { "folder:" + it }) { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenFolder(
                                        if (inside.isEmpty()) folder else inside.trimEnd('/') + "/" + folder,
                                    )
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(text = folder, style = MaterialTheme.typography.bodyLarge)
                        }
                        HorizontalDivider()
                    }
                    items(files, key = { "file:" + it.path }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenFile(entry.path) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                Icons.Default.InsertDriveFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                            Text(
                                text = ArchiveBrowse.nameOf(entry.path),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = sizeText(entry.size),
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
}

/** The ratio as a person reads it: one decimal, and "same size" when there is nothing to say. */
private fun ratioText(ratio: Double): String =
    if (ratio <= 0.0) "1.0x" else String.format(java.util.Locale.US, "%.1fx", ratio)

/** A warning, in his language. */
@androidx.annotation.StringRes
private fun com.engemaa.fileflow.core.archive.ArchiveWarning.labelRes(): Int = when (this) {
    com.engemaa.fileflow.core.archive.ArchiveWarning.APK_INSIDE -> R.string.archive_warning_apk
}

/** A size as a person reads it. */
private fun sizeText(bytes: Long): String = when {
    bytes >= 1_000_000_000L -> (bytes / 1_000_000_000L).toString() + " GB"
    bytes >= 1_000_000L -> (bytes / 1_000_000L).toString() + " MB"
    bytes >= 1_000L -> (bytes / 1_000L).toString() + " KB"
    else -> bytes.toString() + " B"
}
