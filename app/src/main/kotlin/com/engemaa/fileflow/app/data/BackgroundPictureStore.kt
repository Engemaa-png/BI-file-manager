package com.engemaa.fileflow.app.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

/**
 * Keeps the chosen background picture inside the app's own storage.
 *
 * Storing the address the picker gave us is not enough. That address comes with
 * a read permission that lasts only while the screen that asked for it is alive,
 * so the picture is readable in the moment it is picked and unreadable the next
 * time the app opens, which looks exactly like the choice never being kept. The
 * picture is copied here instead: one file in the app's private storage, which
 * needs no permission at all and cannot be revoked, moved or deleted by anything
 * outside the app.
 *
 * The copy is checked before it is kept, so a file that is not a picture is
 * refused here rather than becoming a background that silently draws nothing.
 */
class BackgroundPictureStore(context: Context) {

    private val resolver = context.applicationContext.contentResolver
    private val directory = File(context.applicationContext.filesDir, "background")

    /** Where the picture lives, or null when none is stored. */
    fun stored(): String? = target().takeIf { it.isFile && it.length() > 0 }?.absolutePath

    /**
     * Copies [uri] in and returns its path, or null when the address cannot be
     * read or does not hold a picture.
     */
    fun save(uri: Uri): String? {
        return try {
            directory.mkdirs()
            val temporary = File(directory, "picture.tmp")
            val opened = resolver.openInputStream(uri) ?: return null
            opened.use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            if (temporary.length() == 0L || !isPicture(temporary)) {
                temporary.delete()
                return null
            }
            val target = target()
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            target.absolutePath
        } catch (error: Exception) {
            // An unreadable address is a message in the dialog, not a crash.
            null
        }
    }

    /** Throws the stored picture away, for when the user removes it. */
    fun clear() {
        runCatching {
            directory.listFiles()?.forEach { it.delete() }
        }
    }

    private fun target(): File = File(directory, "picture.img")

    private fun isPicture(file: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }
}
