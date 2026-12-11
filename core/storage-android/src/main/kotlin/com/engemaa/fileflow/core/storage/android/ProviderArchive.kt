package com.engemaa.fileflow.core.storage.android

import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.runBlocking

/**
 * Bridges the archive layer (plain streams) to a storage provider, so ZIP
 * support works on any provider without the archive code knowing about it.
 *
 * The archive interfaces are synchronous on purpose: they run inside a
 * background operation, and [runBlocking] here keeps the bridge small.
 */
class ProviderZipSink(
    private val provider: StorageProvider,
    private val destinationParentId: String,
) : ZipSink {

    private val folders = mutableMapOf("" to destinationParentId)

    override fun createDirectory(path: String) {
        runBlocking { folderIdFor(path) }
    }

    override fun openEntry(path: String): OutputStream = runBlocking {
        val parentPath = path.substringBeforeLast('/', "")
        val name = path.substringAfterLast('/')
        val parentId = folderIdFor(parentPath)
        provider.openWrite(parentId, name, null)
    }

    private suspend fun folderIdFor(path: String): String {
        if (path.isEmpty()) return destinationParentId
        folders[path]?.let { return it }
        val parentPath = path.substringBeforeLast('/', "")
        val name = path.substringAfterLast('/')
        val parentId = folderIdFor(parentPath)
        val existing = provider.list(parentId)
            .firstOrNull { it.isDirectory && it.name.equals(name, ignoreCase = true) }
        val folder = existing ?: provider.createDirectory(parentId, name)
        folders[path] = folder.id
        return folder.id
    }
}

/** A ZIP entry backed by a file in a provider. */
class ProviderZipSource(
    private val provider: StorageProvider,
    private val file: StorageFile,
    override val path: String,
) : ZipSource {
    override fun open(): InputStream = runBlocking { provider.openRead(file.id) }
}

/**
 * Collects files to archive, walking into folders so the archive keeps the
 * same shape. Empty folders are skipped because a ZIP entry with no content
 * adds nothing a person would notice.
 */
suspend fun collectZipSources(
    provider: StorageProvider,
    files: List<StorageFile>,
    prefix: String = "",
): List<ZipSource> {
    val sources = mutableListOf<ZipSource>()
    for (file in files) {
        val path = if (prefix.isEmpty()) file.name else prefix + "/" + file.name
        if (file.isDirectory) {
            sources += collectZipSources(provider, provider.list(file.id), path)
        } else {
            sources += ProviderZipSource(provider, file, path)
        }
    }
    return sources
}
