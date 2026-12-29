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

    private companion object {
        /** The ending a staged entry carries until it is whole. */
        const val STAGED_SUFFIX = ".catfe-part"
    }

    override fun createDirectory(path: String) {
        runBlocking { folderIdFor(path) }
    }

    /**
     * Writes the entry under a temporary name next to where it belongs.
     *
     * The real name is only taken at [commitEntry], so a cancel, a refused archive or the
     * app being killed leaves a `.catfe-part` file rather than a half file wearing the name
     * of something that is supposed to be complete. A staged file left by an earlier crash
     * is replaced rather than added to, because opening for write creates or replaces.
     */
    override fun openEntry(path: String): OutputStream = runBlocking {
        val parentPath = path.substringBeforeLast('/', "")
        val name = path.substringAfterLast('/')
        val parentId = folderIdFor(parentPath)
        provider.openWrite(parentId, stagedName(name), null)
    }

    override fun commitEntry(path: String) {
        settle(path, keep = true)
    }

    override fun discardEntry(path: String) {
        settle(path, keep = false)
    }

    /**
     * Publishes or throws away the staged copy of [path].
     *
     * One listing of the folder answers both questions it needs: where the staged file is,
     * and whether something already carries the name it is about to take. That something is
     * removed first, which keeps the replace-what-is-there behaviour extraction always had,
     * since a rename onto an existing name is refused by some places rather than replacing.
     */
    private fun settle(path: String, keep: Boolean) {
        runBlocking {
            val parentPath = path.substringBeforeLast('/', "")
            val name = path.substringAfterLast('/')
            // Only a folder the extraction already made: settling must never create one.
            val parentId = folders[parentPath] ?: return@runBlocking
            val children = try {
                provider.list(parentId)
            } catch (error: Exception) {
                return@runBlocking
            }
            val staged = children.firstOrNull { it.name == stagedName(name) } ?: return@runBlocking
            if (!keep) {
                provider.delete(staged.id)
                return@runBlocking
            }
            children.firstOrNull { it.name == name && it.id != staged.id }?.let { existing ->
                provider.delete(existing.id)
            }
            provider.rename(staged.id, name)
        }
    }

    private fun stagedName(name: String): String = name + STAGED_SUFFIX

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

    /** What the provider said the file's size is, which is what a tar header needs. */
    override val size: Long? get() = file.size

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
