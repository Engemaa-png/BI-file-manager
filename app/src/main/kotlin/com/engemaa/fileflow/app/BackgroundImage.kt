package com.engemaa.fileflow.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Loads a background picture without a third-party image library.
 *
 * The bitmap is decoded off the main thread and sampled down to something close
 * to a screen, because a modern camera picture is several thousand pixels wide
 * and only a fraction of that can be shown. A picture that cannot be read is
 * reported as null so the app simply keeps its plain background.
 */
internal object BackgroundImage {

    private const val TARGET_WIDTH = 1440

    /** Small enough for a preview in a dialog, big enough to see the picture. */
    const val THUMBNAIL_WIDTH = 160

    suspend fun load(
        context: Context,
        uriString: String,
        targetWidth: Int = TARGET_WIDTH,
    ): ImageBitmap? =
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(uriString)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                } ?: return@withContext null

                val options = BitmapFactory.Options().apply {
                    inSampleSize = sampleSizeFor(bounds.outWidth, targetWidth)
                }
                val bitmap: Bitmap? = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, options)
                }
                bitmap?.asImageBitmap()
            } catch (error: Exception) {
                // A moved or deleted picture must not stop the app from opening.
                null
            }
        }

    /** Power-of-two downsampling, the only values BitmapFactory honours cheaply. */
    private fun sampleSizeFor(width: Int, targetWidth: Int): Int {
        if (width <= 0 || targetWidth <= 0) return 1
        var sample = 1
        while (width / sample > targetWidth) sample *= 2
        return sample
    }
}
