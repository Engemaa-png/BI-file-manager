package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.security.MessageDigest

/** One file and its checksum. */
data class FileChecksum(val file: StorageFile, val sha256: String)

/**
 * The read-only tools: checksums, empty folders, the largest files.
 *
 * Every scan is bounded. A file manager pointed at internal storage can walk
 * millions of entries, so each tool takes a cap and reports what it saw
 * instead of running until the phone gives up.
 */
class FileTools(
    private val provider: StorageProvider,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /** SHA-256 of a file, streamed in 64 KB chunks so size does not matter. */
    suspend fun sha256(fileId: String): String = withContext(ioDispatcher) {
        val digest = MessageDigest.getInstance("SHA-256")
        provider.openRead(fileId).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        digest.digest().toHex()
    }

    /** Checksums for several files, in the order they were given. */
    suspend fun checksums(files: List<StorageFile>): List<FileChecksum> =
        files.map { FileChecksum(it, sha256(it.id)) }

    /**
     * Folders under [rootId] that hold nothing at all.
     *
     * "Empty" means literally no entries: a folder that only contains empty
     * folders is not reported, because deleting it would take those with it.
     * The walk stops after [maxFolders] folders so a huge tree cannot hang the
     * app, and [truncated] says whether it stopped early.
     */
    suspend fun emptyFolders(
        rootId: String,
        maxFolders: Int = 500,
    ): EmptyFolderScan = withContext(ioDispatcher) {
        val empty = mutableListOf<StorageFile>()
        val visited = mutableListOf<String>()
        var foldersSeen = 0
        var truncated = false

        suspend fun walk(folderId: String) {
            if (foldersSeen >= maxFolders) {
                truncated = true
                return
            }
            foldersSeen++
            val children = provider.list(folderId)
            val folders = children.filter { it.isDirectory }
            if (children.isEmpty() && folderId != rootId) {
                empty += provider.get(folderId) ?: StorageFile(
                    id = folderId,
                    name = folderId,
                    parentId = null,
                    isDirectory = true,
                    size = null,
                    modifiedAt = null,
                    mimeType = null,
                    providerId = provider.providerId,
                )
                visited += folderId
                return
            }
            folders.forEach { child ->
                currentCoroutineContext().ensureActive()
                walk(child.id)
            }
        }

        walk(rootId)
        EmptyFolderScan(empty, foldersSeen, truncated)
    }

    /**
     * The biggest files under [rootId], largest first.
     *
     * The walk stops after [maxEntries] entries. Only that many files are
     * compared, so the answer is "the largest of what was seen", and
     * [truncated] says when the folder was too big to finish.
     */
    suspend fun largestFiles(
        rootId: String,
        limit: Int = 20,
        maxEntries: Int = 5000,
    ): LargestFileScan = withContext(ioDispatcher) {
        val found = mutableListOf<StorageFile>()
        var entriesSeen = 0
        var truncated = false

        suspend fun walk(folderId: String) {
            if (entriesSeen >= maxEntries) {
                truncated = true
                return
            }
            val children = provider.list(folderId)
            for (child in children) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (entriesSeen > maxEntries) {
                    truncated = true
                    return
                }
                if (child.isDirectory) {
                    walk(child.id)
                } else {
                    found += child
                }
            }
        }

        walk(rootId)
        LargestFileScan(
            files = found.sortedByDescending { it.size ?: 0L }.take(limit),
            entriesSeen = entriesSeen,
            truncated = truncated,
        )
    }

    private fun ByteArray.toHex(): String {
        val builder = StringBuilder(size * 2)
        for (byte in this) {
            builder.append(HEX[(byte.toInt() shr 4) and 0xF])
            builder.append(HEX[byte.toInt() and 0xF])
        }
        return builder.toString()
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
        val HEX = "0123456789abcdef".toCharArray()
    }
}

/** What one empty-folder scan found. */
data class EmptyFolderScan(
    val folders: List<StorageFile>,
    val foldersSeen: Int,
    val truncated: Boolean,
)

/** What one largest-files scan found. */
data class LargestFileScan(
    val files: List<StorageFile>,
    val entriesSeen: Int,
    val truncated: Boolean,
)
