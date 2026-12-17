package com.engemaa.fileflow.app.data

import android.content.Context
import com.engemaa.fileflow.core.model.FileIconChoice
import com.engemaa.fileflow.core.model.IconOverrides
import com.engemaa.fileflow.feature.browser.dialogs.ICON_PICTURE_DIRECTORY
import java.io.File

/**
 * Cleans up icon pictures nobody is using.
 *
 * Every picture chosen for an icon is copied into the app's own storage, and
 * changing the icon leaves the old copy behind. Left alone they would pile up
 * for as long as the app is installed, so the copies that no icon points at any
 * more are removed. Nothing else is touched: the directory is the app's own, and
 * only files inside it are considered.
 */
internal object IconPictureFiles {

    fun prune(context: Context, overrides: IconOverrides) {
        val referenced = (overrides.byItem.values + overrides.byExtension.values)
            .filterIsInstance<FileIconChoice.Picture>()
            .map { it.uri }
            .toSet()
        val directory = File(context.applicationContext.filesDir, ICON_PICTURE_DIRECTORY)
        runCatching {
            directory.listFiles()?.forEach { file ->
                if (file.absolutePath !in referenced) file.delete()
            }
        }
    }
}
