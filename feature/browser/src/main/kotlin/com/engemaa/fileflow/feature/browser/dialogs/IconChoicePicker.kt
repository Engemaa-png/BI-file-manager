package com.engemaa.fileflow.feature.browser.dialogs

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.FileIconKey
import com.engemaa.fileflow.feature.browser.list.FileIcons
import com.engemaa.fileflow.feature.browser.list.IconPictures
import com.engemaa.fileflow.feature.browser.R

/**
 * One place to choose an icon: the built-in drawings, a picture of your own, or
 * back to the default.
 *
 * The item sheet and the settings screen both offer the same three ways to
 * choose, so they share this rather than growing two versions that drift apart.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconChoicePicker(
    selected: FileIconChoice?,
    onPick: (FileIconChoice?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        uri?.let { onPick(FileIconChoice.Picture(keepPicture(context, it))) }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        IconGrid(selected = selected, onPick = { onPick(FileIconChoice.Builtin(it)) })
        // Wraps: with a picture chosen the swatch joins this row, and three
        // controls do not fit one line inside a dialog on a narrow screen.
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            OutlinedButton(onClick = { picker.launch(arrayOf("image/*")) }) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text(stringResource(R.string.icon_use_picture))
            }
            if (selected is FileIconChoice.Picture) {
                PictureSwatch(
                    uriString = selected.uri,
                    label = stringResource(R.string.icon_picture_in_use),
                )
            }
            TextButton(onClick = { onPick(null) }) {
                Text(stringResource(R.string.icon_use_default))
            }
        }
    }
}

/** The built-in drawings, one tap each. */
@Composable
internal fun IconGrid(selected: FileIconChoice?, onPick: (FileIconKey) -> Unit) {
    // The drawings carry their names for a screen reader, and a name is a word:
    // it comes from the language on, in the same order the drawings are listed.
    val names = stringArrayResource(R.array.icon_names)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 56.dp),
        // Bounded on purpose: the picker is used twice in one dialog, and an
        // unbounded grid takes every pixel left, which pushed the picture button
        // of the second half out of the dialog where nobody could reach it.
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 180.dp),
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
                    .semantics {
                        contentDescription = names.getOrNull(key.ordinal) ?: key.name
                    },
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

/** The chosen picture, shown where the choice was made so it is not a blind pick. */
@Composable
internal fun PictureSwatch(uriString: String, label: String) {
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

/**
 * Keeps the chosen picture where the app can always read it.
 *
 * The address the picker hands over is only readable while the screen that asked
 * for it is alive, so an icon stored as an address turns into a blank square the
 * next time the app opens. The picture is copied into the app's own storage
 * instead, which needs no permission and cannot be revoked. If the copy cannot be
 * made the address is stored as a fallback, so the choice is no worse than it was
 * before the copy existed.
 */
internal fun keepPicture(context: Context, uri: Uri): String {
    val copied = runCatching {
        val directory = java.io.File(context.applicationContext.filesDir, ICON_PICTURE_DIRECTORY)
        directory.mkdirs()
        val target = java.io.File(directory, "icon-" + System.currentTimeMillis() + ".img")
        val opened = context.contentResolver.openInputStream(uri) ?: return@runCatching null
        opened.use { input -> target.outputStream().use { output -> input.copyTo(output) } }
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(target.absolutePath, bounds)
        if (bounds.outWidth > 0 && bounds.outHeight > 0) target.absolutePath else null
    }.getOrNull()
    return copied ?: uri.toString()
}

/**
 * One chosen icon on its own: the drawing, or the picture, at a small size.
 *
 * Settings lists what has been chosen per kind of file, so it needs the same
 * thing the list draws without a file to hang it on.
 */
@Composable
fun IconChoiceSwatch(choice: FileIconChoice?, size: androidx.compose.ui.unit.Dp = 28.dp) {
    val names = stringArrayResource(R.array.icon_names)
    when (choice) {
        is FileIconChoice.Picture -> PictureSwatch(
            uriString = choice.uri,
            label = stringResource(R.string.icon_chosen_picture),
        )
        is FileIconChoice.Builtin -> Icon(
            imageVector = FileIcons.vectorFor(choice.key),
            contentDescription = names.getOrNull(choice.key.ordinal) ?: choice.key.name,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(size),
        )

        null -> Icon(
            imageVector = Icons.Default.Image,
            contentDescription = stringResource(R.string.icon_none_chosen),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(size),
        )
    }
}

/**
 * Where icon pictures are copied to, under the app's own files directory.
 *
 * Named here so the code that cleans up unreferenced pictures does not have to
 * repeat the name and drift away from it.
 */
const val ICON_PICTURE_DIRECTORY = "icon-pictures"
