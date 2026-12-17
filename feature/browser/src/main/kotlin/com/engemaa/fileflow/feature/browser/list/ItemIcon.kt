package com.engemaa.fileflow.feature.browser.list

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.StorageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The icon of one item, whether it is a built-in drawing or a picture the user
 * chose.
 *
 * A picture is decoded off the main thread and kept in a small cache, because
 * the list asks for the same icon again on every scroll. A picture that cannot
 * be read falls back to the icon the file would have had anyway, so a file
 * whose picture moved is still a file you can see.
 */
@Composable
internal fun ItemIcon(
    file: StorageFile,
    choice: FileIconChoice?,
    size: Dp,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.primary,
) {
    val fallback = FileIcons.forFile(file, (choice as? FileIconChoice.Builtin)?.key)
    if (choice is FileIconChoice.Picture) {
        val context = LocalContext.current
        val image by produceState<ImageBitmap?>(initialValue = null, choice.uri) {
            value = IconPictures.load(context, choice.uri)
        }
        val bitmap = image
        if (bitmap != null) {
            Picture(bitmap, size, modifier)
            return
        }
    } else if (Thumbnails.wants(file)) {
        // The real picture of an image or a video frame, in place of the icon.
        // produceState stops the request when the row scrolls away.
        val context = LocalContext.current
        val image by produceState<ImageBitmap?>(initialValue = null, file.id, size) {
            value = Thumbnails.load(context, file)
        }
        val bitmap = image
        if (bitmap != null) {
            Picture(bitmap, size, modifier)
            return
        }
    }
    Icon(
        imageVector = fallback,
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(size),
    )
}

/** One small picture in a row or a tile, cropped to a rounded square. */
@Composable
private fun Picture(bitmap: ImageBitmap, size: Dp, modifier: Modifier) {
    Image(
        bitmap = bitmap,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size / 5)),
    )
}

/** Decoded icon pictures, kept so a scrolling list does not decode them again. */
internal object IconPictures {

    private const val TARGET = 192
    private const val KEEP = 64

    private val cache = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) =
            size > KEEP
    }

    suspend fun load(context: Context, uriString: String): ImageBitmap? {
        synchronized(cache) { cache[uriString] }?.let { return it }
        val bitmap = withContext(Dispatchers.IO) { decode(context, uriString) } ?: return null
        synchronized(cache) { cache[uriString] = bitmap }
        return bitmap
    }

    private fun decode(context: Context, uriString: String): ImageBitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(context, uriString, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth)
        }
        open(context, uriString, options)?.asImageBitmap()
    } catch (error: Exception) {
        // A picture that moved or lost its permission must not break the list.
        null
    }

    /**
     * A picture is either a file the app copied into its own storage or, for a
     * choice made before that copy existed, an address from the picker.
     */
    private fun open(
        context: Context,
        uriString: String,
        options: BitmapFactory.Options,
    ): android.graphics.Bitmap? = if (
        uriString.startsWith("content:") || uriString.startsWith("file:")
    ) {
        context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    } else {
        val file = java.io.File(uriString)
        if (!file.isFile) null else BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun sampleSize(width: Int): Int {
        if (width <= 0) return 1
        var sample = 1
        while (width / sample > TARGET) sample *= 2
        return sample
    }
}
