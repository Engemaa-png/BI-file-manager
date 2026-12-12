package com.engemaa.fileflow.feature.browser

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.FileIconKey
import com.engemaa.fileflow.core.model.IconRules
import com.engemaa.fileflow.core.model.StorageFile

/**
 * Chooses an icon for one item, or for every file with the same extension.
 *
 * The two choices are separate on purpose: putting a star on one report should
 * not change every other file of that type, and changing a type should not
 * need the same tap on every file. The item's own icon wins when both are set.
 */
@Composable
internal fun IconPickerDialog(
    file: StorageFile,
    overrides: com.engemaa.fileflow.core.model.IconOverrides,
    onItemIcon: (FileIconChoice?) -> Unit,
    onExtensionIcon: (FileIconChoice?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val pickPictureForItem = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? -> uri?.let { onItemIcon(FileIconChoice.Picture(keepPicture(context, it))) } }
    val pickPictureForExtension = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? -> uri?.let { onExtensionIcon(FileIconChoice.Picture(keepPicture(context, it))) } }
    val extension = IconRules.extensionKey(file.name, file.isDirectory)
    // Read as the start of a sentence, so the heading says "Every .txt file"
    // rather than "All every .txt file".
    val extensionLabel = if (file.isDirectory) {
        "Every folder"
    } else if (extension.isEmpty()) {
        "Every file with no extension"
    } else {
        "Every ." + extension + " file"
    }
    val itemChoice = overrides.byItem[IconRules.itemKey(file.providerId, file.id)]
    val extensionChoice = overrides.byExtension[extension]

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Icon for " + file.name) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "This item only",
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "One file, whatever kind it is.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconGrid(selected = itemChoice, onPick = { onItemIcon(FileIconChoice.Builtin(it)) })
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { pickPictureForItem.launch(arrayOf("image/*")) }) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Use a picture")
                    }
                    if (itemChoice is FileIconChoice.Picture) {
                        PictureSwatch(uriString = itemChoice.uri, label = "The picture in use")
                    }
                    TextButton(onClick = { onItemIcon(null) }) { Text("Use the default") }
                }

                HorizontalDivider()

                Text(
                    text = extensionLabel,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "Every file of this kind, in every folder. The item's own " +
                        "icon wins over this one.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconGrid(
                    selected = extensionChoice,
                    onPick = { onExtensionIcon(FileIconChoice.Builtin(it)) },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = { pickPictureForExtension.launch(arrayOf("image/*")) }) {
                        Icon(
                            imageVector = Icons.Default.Image,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Use a picture")
                    }
                    if (extensionChoice is FileIconChoice.Picture) {
                        PictureSwatch(uriString = extensionChoice.uri, label = "The picture in use")
                    }
                    TextButton(onClick = { onExtensionIcon(null) }) { Text("Use the default") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

/** The chosen picture, shown where the choice was made so it is not a blind pick. */
@Composable
private fun PictureSwatch(uriString: String, label: String) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(initialValue = null, uriString) {
        value = IconPictures.load(context, uriString)
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(2.dp, MaterialTheme.colorScheme.primary, shape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = image
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun IconGrid(selected: FileIconChoice?, onPick: (FileIconKey) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 56.dp),
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(FileIconKey.entries) { key ->
            val isSelected = selected == FileIconChoice.Builtin(key)
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                    )
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                        shape = CircleShape,
                    )
                    .clickable { onPick(key) }
                    .semantics { contentDescription = FileIcons.label(key) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FileIcons.vectorFor(key),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(4.dp)
                        .size(24.dp),
                )
            }
        }
    }
}

/**
 * Keeps the chosen picture readable after a restart.
 *
 * The picker hands out a read permission that lasts as long as the app would
 * otherwise need it, so it is taken as a lasting one here: an icon that turns
 * into a blank square the next morning would be worse than no picture at all.
 * If the provider refuses, the address is still stored and the icon shows the
 * file's own drawing instead.
 */
private fun keepPicture(context: Context, uri: Uri): String {
    runCatching {
        context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
        )
    }
    return uri.toString()
}
