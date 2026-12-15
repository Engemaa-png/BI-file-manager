package com.engemaa.fileflow.core.storage.filesystem

import android.content.Context
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.ShareUriSource
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads and writes the real filesystem, for builds that hold the All files
 * access permission.
 *
 * The file id is the absolute path. That is the one place in the app where an
 * id looks like a path, and it is deliberate: this mode is handed a
 * filesystem, not document ids.
 *
 * Every call checks what the filesystem actually allows and reports a
 * permission error instead of pretending a write worked.
 */
class FileSystemStorageProvider(
    private val context: Context,
    private val shareAuthority: String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StorageProvider, ShareUriSource {

    override val providerId: String = PROVIDER_ID

    override suspend fun capabilities(fileId: String?): ProviderCapabilities = ProviderCapabilities(
        canRead = true,
        canWrite = true,
        canCreateDirectory = true,
        canRename = true,
        canDelete = true,
        canSearch = true,
        supportsStreaming = true,
    )

    override fun shareUriFor(fileId: String): String? = try {
        FileProvider.getUriForFile(context, shareAuthority, File(fileId)).toString()
    } catch (missing: IllegalArgumentException) {
        null
    }

    override suspend fun list(parentId: String): List<StorageFile> = withContext(ioDispatcher) {
        val directory = File(parentId)
        if (!directory.exists()) {
            throw StorageException(StorageErrorKind.NOT_FOUND, "That folder no longer exists.")
        }
        if (!directory.isDirectory) {
            throw StorageException(StorageErrorKind.NOT_FOUND, "That is a file, not a folder.")
        }
        if (!directory.canRead()) {
            throw permissionDenied(parentId)
        }
        val children = directory.listFiles() ?: throw permissionDenied(parentId)
        children.map { it.toStorageFile(parentId) }
    }

    /**
     * Reads a folder in pieces, so a long one starts showing before it is finished.
     *
     * Listing the names is one call, but describing each entry - its size, its date, whether
     * it is a folder - costs a call per entry, and a folder with thousands of them left the
     * screen empty for seconds with nothing to say it was working. Each piece is handed over
     * as it is described, and the last piece is marked as the last.
     */
    override suspend fun listInBatches(
        parentId: String,
        onBatch: suspend (items: List<StorageFile>, last: Boolean) -> Unit,
    ) {
        withContext(ioDispatcher) {
            val directory = File(parentId)
            if (!directory.exists()) {
                throw StorageException(StorageErrorKind.NOT_FOUND, "That folder no longer exists.")
            }
            if (!directory.isDirectory) {
                throw StorageException(StorageErrorKind.NOT_FOUND, "That is a file, not a folder.")
            }
            if (!directory.canRead()) {
                throw permissionDenied(parentId)
            }
            val children = directory.listFiles() ?: throw permissionDenied(parentId)
            if (children.isEmpty()) {
                onBatch(emptyList(), true)
                return@withContext
            }
            var index = 0
            while (index < children.size) {
                val end = minOf(index + BATCH_SIZE, children.size)
                val batch = children.copyOfRange(index, end).map { it.toStorageFile(parentId) }
                index = end
                onBatch(batch, index >= children.size)
            }
        }
    }

    override suspend fun get(fileId: String): StorageFile? = withContext(ioDispatcher) {
        val file = File(fileId)
        if (!file.exists()) return@withContext null
        file.toStorageFile(file.parent)
    }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        withContext(ioDispatcher) {
            val target = File(parentId, name)
            if (target.exists()) {
                throw StorageException(StorageErrorKind.NAME_CONFLICT, "An item with that name is already there.")
            }
            if (!target.mkdir()) {
                throw permissionDenied(target.absolutePath)
            }
            target.toStorageFile(parentId)
        }

    override suspend fun rename(fileId: String, newName: String): StorageFile =
        withContext(ioDispatcher) {
            val source = File(fileId)
            if (!source.exists()) {
                throw StorageException(StorageErrorKind.NOT_FOUND, "That item no longer exists.")
            }
            val parent = source.parentFile
                ?: throw StorageException(StorageErrorKind.NOT_SUPPORTED, "This item cannot be renamed.")
            val target = File(parent, newName)
            if (target.exists()) {
                throw StorageException(StorageErrorKind.NAME_CONFLICT, "An item with that name is already there.")
            }
            if (!source.renameTo(target)) {
                throw StorageException(StorageErrorKind.UNKNOWN, "That item could not be renamed.")
            }
            target.toStorageFile(target.parent)
        }

    override suspend fun delete(fileId: String) = withContext(ioDispatcher) {
        val file = File(fileId)
        if (!file.exists()) {
            throw StorageException(StorageErrorKind.NOT_FOUND, "That item no longer exists.")
        }
        if (!file.deleteRecursively()) {
            throw permissionDenied(fileId)
        }
    }

    override suspend fun openRead(fileId: String): InputStream = withContext(ioDispatcher) {
        try {
            FileInputStream(File(fileId))
        } catch (missing: FileNotFoundException) {
            throw StorageException(StorageErrorKind.NOT_FOUND, "That file no longer exists.", missing)
        } catch (denied: SecurityException) {
            throw permissionDenied(fileId)
        }
    }

    override suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String?,
    ): OutputStream = withContext(ioDispatcher) {
        val target = File(parentId, name)
        try {
            FileOutputStream(target)
        } catch (missing: FileNotFoundException) {
            throw permissionDenied(target.absolutePath)
        } catch (denied: SecurityException) {
            throw permissionDenied(target.absolutePath)
        }
    }

    override suspend fun exists(parentId: String, name: String): Boolean =
        withContext(ioDispatcher) { File(parentId, name).exists() }

    override suspend fun namesIn(parentId: String): Set<String> = withContext(ioDispatcher) {
        File(parentId).list()?.toCollection(LinkedHashSet()) ?: emptySet()
    }

    private fun File.toStorageFile(parent: String?): StorageFile = StorageFile(
        id = absolutePath,
        name = name,
        parentId = parent,
        isDirectory = isDirectory,
        size = if (isDirectory) null else length(),
        modifiedAt = lastModified().takeIf { it > 0L },
        mimeType = if (isDirectory) null else mimeTypeOf(name),
        providerId = providerId,
    )

    private fun mimeTypeOf(fileName: String): String? {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        if (extension.isEmpty()) return null
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
    }

    private fun permissionDenied(path: String) = StorageException(
        StorageErrorKind.PERMISSION_DENIED,
        "Android did not allow access to " + File(path).name + ".",
    )

    companion object {
        const val PROVIDER_ID = "filesystem"

        /** How many entries are described before the next piece is handed over. */
        const val BATCH_SIZE = 200
    }
}
