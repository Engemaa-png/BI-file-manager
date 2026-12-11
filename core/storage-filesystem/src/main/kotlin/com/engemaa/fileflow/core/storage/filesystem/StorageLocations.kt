package com.engemaa.fileflow.core.storage.filesystem

import android.content.Context
import android.os.Environment
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageRoot
import java.io.File

/**
 * The places this mode can browse: internal storage first, then any SD card
 * that is mounted and readable.
 *
 * Only storage that actually exists is listed. An absent SD card is not shown
 * as an empty entry.
 */
object StorageLocations {

    fun roots(context: Context): List<StorageRoot> {
        val result = mutableListOf<StorageRoot>()

        val internal = Environment.getExternalStorageDirectory()
        if (internal != null && internal.exists() && internal.canRead()) {
            result += StorageRoot(
                id = internal.absolutePath,
                displayName = "Internal storage",
                providerId = FileSystemStorageProvider.PROVIDER_ID,
            )
        }

        removableRoots(context).forEachIndexed { index, directory ->
            result += StorageRoot(
                id = directory.absolutePath,
                displayName = if (index == 0) "SD card" else "SD card " + (index + 1),
                providerId = FileSystemStorageProvider.PROVIDER_ID,
            )
        }

        return result
    }

    /**
     * Well-known folders that exist on this device, so the user does not have
     * to walk the tree to reach Downloads or DCIM.
     */
    fun shortcuts(): List<StorageFile> {
        val internal = Environment.getExternalStorageDirectory() ?: return emptyList()
        val names = listOf(
            Environment.DIRECTORY_DOWNLOADS,
            Environment.DIRECTORY_DOCUMENTS,
            Environment.DIRECTORY_DCIM,
            Environment.DIRECTORY_PICTURES,
            Environment.DIRECTORY_MUSIC,
            Environment.DIRECTORY_MOVIES,
        )
        return names.mapNotNull { name ->
            val directory = File(internal, name)
            if (directory.isDirectory && directory.canRead()) {
                StorageFile(
                    id = directory.absolutePath,
                    name = name,
                    parentId = internal.absolutePath,
                    isDirectory = true,
                    size = null,
                    modifiedAt = directory.lastModified().takeIf { it > 0L },
                    mimeType = null,
                    providerId = FileSystemStorageProvider.PROVIDER_ID,
                )
            } else {
                null
            }
        }
    }

    private fun removableRoots(context: Context): List<File> {
        val appDirectories = context.getExternalFilesDirs(null)
        if (appDirectories.size <= 1) return emptyList()

        return appDirectories
            .filterNotNull()
            .drop(1)
            .mapNotNull { directory -> storageRootOf(directory) }
            .filter { it.isDirectory && it.canRead() }
            .distinctBy { it.absolutePath }
    }

    /** .../Android/data/<package>/files -> the volume root above it. */
    private fun storageRootOf(appDirectory: File): File? {
        var current: File? = appDirectory
        repeat(4) { current = current?.parentFile }
        return current
    }
}
