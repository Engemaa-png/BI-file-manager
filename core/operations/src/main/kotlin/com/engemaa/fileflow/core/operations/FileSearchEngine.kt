package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** Bounds that keep a scan from running away on a large tree. */
data class SearchLimits(
    val maxDepth: Int = 8,
    val maxEntries: Int = 5000,
    val maxResults: Int = 200,
)

/** One match, with the folder path so the user knows where it was found. */
data class SearchHit(
    val file: StorageFile,
    val folderPath: String,
)

data class SearchOutcome(
    val query: String,
    val hits: List<SearchHit>,
    val scanned: Int,
    val stoppedEarly: Boolean,
) {
    fun summary(): String {
        val matches = if (hits.size == 1) "1 match" else hits.size.toString() + " matches"
        val items = if (scanned == 1) "1 item" else scanned.toString() + " items"
        return when {
            hits.isEmpty() && stoppedEarly -> "No matches in the first " + items
            hits.isEmpty() -> "No matches in " + items
            stoppedEarly -> matches + ", scan stopped after " + items
            else -> matches + " in " + items
        }
    }
}

/**
 * Searches the folder tree under a starting point by walking it now.
 *
 * There is no index and nothing is stored: the scan is bounded by depth,
 * entry count and result count, it reports progress as it goes, and it can be
 * cancelled. A name match is a case-insensitive substring of the file name.
 */
class FileSearchEngine(
    private val provider: StorageProvider,
    private val limits: SearchLimits = SearchLimits(),
) {

    suspend fun search(
        rootId: String,
        rootLabel: String,
        query: String,
        onProgress: (scanned: Int) -> Unit = {},
    ): SearchOutcome {
        val needle = query.trim()
        if (needle.isEmpty()) {
            return SearchOutcome(query = query, hits = emptyList(), scanned = 0, stoppedEarly = false)
        }

        val hits = mutableListOf<SearchHit>()
        var scanned = 0
        var stoppedEarly = false

        suspend fun walk(folderId: String, folderPath: String, depth: Int) {
            if (depth > limits.maxDepth) {
                stoppedEarly = true
                return
            }
            val children = try {
                provider.list(folderId)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (missing: StorageException) {
                if (missing.kind == StorageErrorKind.PERMISSION_DENIED ||
                    missing.kind == StorageErrorKind.NOT_FOUND
                ) {
                    return
                }
                throw missing
            }

            for (child in children) {
                currentCoroutineContext().ensureActive()
                scanned++
                if (scanned > limits.maxEntries) {
                    stoppedEarly = true
                    return
                }
                if (child.name.contains(needle, ignoreCase = true)) {
                    hits += SearchHit(file = child, folderPath = folderPath)
                    if (hits.size >= limits.maxResults) {
                        stoppedEarly = true
                        return
                    }
                }
                if (child.isDirectory) {
                    walk(child.id, folderPath + " / " + child.name, depth + 1)
                    if (stoppedEarly) return
                }
                if (scanned % 50 == 0) {
                    onProgress(scanned)
                }
            }
        }

        walk(rootId, rootLabel, 1)
        onProgress(scanned)
        return SearchOutcome(
            query = needle,
            hits = hits,
            scanned = scanned,
            stoppedEarly = stoppedEarly,
        )
    }
}
