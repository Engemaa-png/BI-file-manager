package com.engemaa.fileflow.app.services

import com.engemaa.fileflow.core.index.IndexEntry
import com.engemaa.fileflow.core.index.IndexScope
import com.engemaa.fileflow.core.index.IndexScopeKind
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/** How far a build goes before it stops and says it stopped. */
data class IndexBuildLimits(
    val maxDepth: Int = 32,
    val maxEntries: Int = 50_000,
)

data class IndexBuildResult(
    val entries: List<IndexEntry>,
    val stoppedEarly: Boolean,
    val foldersSkipped: Int,
    /**
     * What this build added, and how much of it was already in the group.
     *
     * A rebuild of a phone that has not changed much is almost all "already there", and
     * saying so is the difference between a rebuild he can trust and one that looks like it
     * did the same work again. A first build has nothing to compare with, so both stay zero
     * and the line says nothing about new or old.
     */
    val newItems: Int = 0,
    val sameItems: Int = 0,
)

/**
 * Walks the storage and writes down what it finds, for the index.
 *
 * It is a bounded walk for the same reason the live scan is: a device tree can be
 * deep, and a build that never ends is worse than one that says it covered the
 * first fifty thousand items. A folder it cannot read is counted and skipped
 * rather than ending the build, because one refused folder should not cost the
 * user the rest of their index.
 */
class IndexBuilder(
    private val provider: StorageProvider,
    private val limits: IndexBuildLimits = IndexBuildLimits(),
) {

    suspend fun build(
        rootId: String,
        rootName: String,
        scope: IndexScope,
        onProgress: (Int) -> Unit = {},
    ): IndexBuildResult = withContext(Dispatchers.IO) {
        val entries = mutableListOf<IndexEntry>()
        var stoppedEarly = false
        var foldersSkipped = 0

        suspend fun walk(folderId: String, folderPath: String, depth: Int, descend: Boolean = true) {
            if (depth > limits.maxDepth) {
                stoppedEarly = true
                return
            }
            val children = try {
                provider.list(folderId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val kind = (error as? StorageException)?.kind
                if (kind == StorageErrorKind.NOT_FOUND || kind == StorageErrorKind.PERMISSION_DENIED) {
                    foldersSkipped++
                    return
                }
                throw error
            }
            for (child in children) {
                currentCoroutineContext().ensureActive()
                if (entries.size >= limits.maxEntries) {
                    stoppedEarly = true
                    return
                }
                val path = if (folderPath.isEmpty()) child.name else folderPath + "/" + child.name
                val entry = IndexEntry(
                    fileId = child.id,
                    providerId = child.providerId,
                    name = child.name,
                    folderId = folderId,
                    path = path,
                    isDirectory = child.isDirectory,
                    sizeBytes = child.size ?: 0L,
                    modifiedAt = child.modifiedAt,
                )
                // The scope decides what is written down; the walk still goes
                // everywhere, because a folder that is not indexed can hold one
                // that is.
                if (scope.covers(entry)) {
                    entries += entry
                    onProgress(entries.size)
                }
                if (child.isDirectory && descend) walk(child.id, path, depth + 1)
            }
        }

        // A folder group covers the folders he picked, so the walk starts at each
        // of them rather than at the top of the storage: two folders chosen means
        // two walks, and nothing else is even visited.
        val starts = when {
            scope.kind == IndexScopeKind.FOLDER && scope.folders.isNotEmpty() ->
                scope.folders.map { folder -> Triple(folder.id, folder.path, folder.deep) }

            else -> listOf(Triple(rootId, rootName, true))
        }
        starts.forEach { (startId, startPath, deep) -> walk(startId, startPath, 0, deep) }
        IndexBuildResult(
            entries = entries,
            stoppedEarly = stoppedEarly,
            foldersSkipped = foldersSkipped,
        )
    }
}
