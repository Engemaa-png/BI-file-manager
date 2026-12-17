package com.engemaa.fileflow.feature.browser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.engemaa.fileflow.core.model.StorageFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.engemaa.fileflow.app.read

/**
 * The small picture of an image or a video, so a folder of photos looks like
 * photos instead of a wall of the same generic icon.
 *
 * Low resolution on purpose: the row is twenty-eight dots tall and the grid tile
 * forty, so the picture is decoded to roughly twice that and no more. Nothing
 * here touches the main thread: every decode runs on the IO dispatcher, and the
 * caller stops asking when its row leaves the screen.
 *
 * A file that cannot produce a picture returns null, and the row keeps the icon
 * it would have had, rather than an empty box.
 */
internal object Thumbnails {

    /** The longest side of a stored thumbnail, in pixels. */
    private const val TARGET = 160
    private const val KEEP = 160

    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val videoExtensions = setOf("mp4", "mkv", "mov", "webm", "3gp", "m4v", "avi")

    private val cache = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?) =
            size > KEEP
    }

    /** Whether this row can show a picture instead of an icon. */
    fun wants(file: StorageFile): Boolean =
        !file.isDirectory && (isImage(file) || isVideo(file))

    private fun isImage(file: StorageFile): Boolean =
        file.mimeType?.startsWith("image/") == true ||
            file.extension.lowercase() in imageExtensions

    private fun isVideo(file: StorageFile): Boolean =
        file.mimeType?.startsWith("video/") == true ||
            file.extension.lowercase() in videoExtensions

    suspend fun load(context: Context, file: StorageFile): ImageBitmap? {
        val key = file.id
        synchronized(cache) { cache[key] }?.let { return it }
        val picture = withContext(Dispatchers.IO) {
            if (isVideo(file)) videoFrame(context, file) else decodeImage(context, file)
        } ?: return null
        synchronized(cache) { cache[key] = picture }
        return picture
    }

    private fun decodeImage(context: Context, file: StorageFile): ImageBitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream(context, file) { stream -> BitmapFactory.decodeStream(stream, null, bounds) }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth) }
        openStream(context, file) { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }?.asImageBitmap()
    } catch (error: Exception) {
        // A picture the app cannot read keeps its icon; it must not break the list.
        null
    }

    /**
     * One frame of a video.
     *
     * The retriever is the platform's own path for this and needs no extra
     * permission for a file the app can already read. It is always released,
     * because a retriever left open holds a decoder.
     */
    private fun videoFrame(context: Context, file: StorageFile): ImageBitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            if (file.id.startsWith("content:")) {
                retriever.setDataSource(context, Uri.parse(file.id))
            } else {
                retriever.setDataSource(file.id)
            }
            val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val scaled = scaleDown(frame)
            if (scaled !== frame) frame.recycle()
            scaled.asImageBitmap()
        } catch (error: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= TARGET) return bitmap
        val ratio = TARGET.toFloat() / longest.toFloat()
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    private fun sampleSize(width: Int): Int {
        if (width <= 0) return 1
        var sample = 1
        while (width / sample > TARGET) sample *= 2
        return sample
    }

    /** A filesystem id is an absolute path; a provider id is a content address. */
    private fun <T> openStream(
        context: Context,
        file: StorageFile,
        read: (java.io.InputStream) -> T,
    ): T? = if (file.id.startsWith("content:")) {
        context.contentResolver.openInputStream(Uri.parse(file.id))?.use(read)
    } else {
        java.io.File(file.id).takeIf { it.isFile }?.inputStream()?.use(read)
    }
}
