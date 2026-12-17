package com.engemaa.fileflow.feature.browser.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.FileProperties
import com.engemaa.fileflow.core.model.formatSize
import com.engemaa.fileflow.feature.browser.list.ItemFormatting
import com.engemaa.fileflow.feature.browser.R

/** Details for one item: what it is, how big, where it lives. */
@Composable
internal fun PropertiesDialog(
    properties: FileProperties,
    onDismiss: () -> Unit,
    /** Whether this file is one he follows, and the way to change that. */
    watched: Boolean = false,
    onToggleWatch: (() -> Unit)? = null,
) {
    // The day is written in the language the app is speaking rather than the phone's, which
    // is the same rule the rows follow.
    val locale = LocalConfiguration.current.locales[0]
    val folderWord = stringResource(R.string.props_folder)
    val rootWord = stringResource(R.string.chrome_internal_storage)
    val unknownWord = stringResource(R.string.props_size_unknown)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(properties.name) },
        text = {
            DialogBody {
                PropertyRow(stringResource(R.string.props_type), kindWord(properties, folderWord))
                PropertyRow(
                    label = stringResource(R.string.props_size),
                    value = when {
                        properties.isDirectory -> folderWord
                        properties.sizeLabel.isEmpty() -> unknownWord
                        else -> properties.sizeLabel
                    },
                )
                properties.contents?.let { contents ->
                    PropertyRow(
                        label = stringResource(R.string.props_holds),
                        value = contentsLine(contents),
                    )
                }
                properties.modifiedAt?.let { at ->
                    PropertyRow(
                        label = stringResource(R.string.props_modified),
                        value = ItemFormatting.date(at, locale),
                    )
                }
                PropertyRow(
                    label = stringResource(R.string.props_location),
                    value = properties.location
                        .mapIndexed { index, name ->
                            if (index == 0 && properties.locationStartsWithDeviceRoot) {
                                rootWord
                            } else {
                                name
                            }
                        }
                        .joinToString(" / "),
                )
                properties.mimeType?.let {
                    PropertyRow(stringResource(R.string.props_mime), it)
                }
                PropertyRow(
                    label = stringResource(R.string.props_permissions),
                    value = if (properties.writable) {
                        stringResource(R.string.props_read_write)
                    } else {
                        stringResource(R.string.props_read_only)
                    },
                )
                if (onToggleWatch != null) {
                    // Following a file is a check at open, not a watch in the background,
                    // and the line above the button says so rather than leaving him to guess.
                    Text(
                        text = if (watched) {
                            stringResource(R.string.props_watch_on)
                        } else {
                            stringResource(R.string.props_watch_off)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = onToggleWatch) {
                        Text(
                            if (watched) {
                                stringResource(R.string.props_watch_stop)
                            } else {
                                stringResource(R.string.props_watch_start)
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.props_close)) }
        },
    )
}

/** What the item is, in the app's language: a folder, a file, or the kind of file. */
@Composable
private fun kindWord(properties: FileProperties, folderWord: String): String = when {
    properties.isDirectory -> folderWord
    properties.extension.isNotEmpty() ->
        stringResource(R.string.props_kind_extension, properties.extension.uppercase())
    else -> stringResource(R.string.props_kind_file)
}

/** "3 files in 1 folder, 1.5 MB", with the counts in the shapes the language asks for. */
@Composable
private fun contentsLine(contents: com.engemaa.fileflow.core.model.FolderContents): String {
    val files = pluralStringResource(R.plurals.props_files, contents.files, contents.files)
    val folders = pluralStringResource(R.plurals.props_folders, contents.folders, contents.folders)
    val size = formatSize(contents.bytes)
    return if (contents.truncated) {
        stringResource(R.string.props_contents_at_least, files, folders, size)
    } else {
        stringResource(R.string.props_contents, files, folders, size)
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(0.6f),
        )
    }
}
