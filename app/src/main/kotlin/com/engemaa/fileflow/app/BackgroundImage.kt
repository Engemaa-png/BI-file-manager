package com.engemaa.fileflow.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Loads a background picture without a third-party image library.
 *
 * The picture is normally a file the app copied into its own storage, but an
 * address from an older version is still read, so a choice made before the copy
 * existed does not break. The bitmap is decoded off the main thread and sampled
 * down to something close to a screen, because a modern camera picture is
 * several thousand pixels wide and only a fraction of that can be shown. A
 * picture that cannot be read is reported as null, and the dialog says so.
 */
internal object BackgroundImage {

    private const val TARGET_WIDTH = 1440

    /** Small enough for a preview in a dialog, big enough to see the picture. */
    const val THUMBNAIL_WIDTH = 160

    suspend fun load(
        context: Context,
        uriString: String,
        targetWidth: Int = TARGET_WIDTH,
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            decode(context, uriString, bounds) ?: return@withContext null
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, targetWidth)
            }
            decode(context, uriString, options)?.asImageBitmap()
        } catch (error: Exception) {
            // A moved or deleted picture must not stop the app from opening.
            null
        }
    }

    /** One place that knows a stored file path from an address, so callers do not. */
    private fun decode(
        context: Context,
        uriString: String,
        options: BitmapFactory.Options,
    ): Bitmap? = if (isAddress(uriString)) {
        context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    } else {
        val file = File(uriString)
        if (!file.isFile) null else BitmapFactory.decodeFile(file.absolutePath, options)
    }

    private fun isAddress(value: String): Boolean =
        value.startsWith("content:") || value.startsWith("file:")

    /** Power-of-two downsampling, the only values BitmapFactory honours cheaply. */
    private fun sampleSizeFor(width: Int, targetWidth: Int): Int {
        if (width <= 0 || targetWidth <= 0) return 1
        var sample = 1
        while (width / sample > targetWidth) sample *= 2
        return sample
    }
}
