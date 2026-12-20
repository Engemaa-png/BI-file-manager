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
    suspend fun sha256(fileId: String): String = digest(fileId, "SHA-256")

    /** SHA-1 of the same file, which is shorter and is what some sites still publish. */
    suspend fun sha1(fileId: String): String = digest(fileId, "SHA-1")

    /** One fingerprint of a file, by the name of the algorithm. */
    suspend fun digest(fileId: String, algorithm: String): String = withContext(ioDispatcher) {
        val digest = MessageDigest.getInstance(algorithm)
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
        /** Whether to look inside the folders under the root as well as at them. */
        descendants: Boolean = true,
    ): EmptyFolderScan = withContext(ioDispatcher) {
        val empty = mutableListOf<EmptyFolder>()
        val visited = mutableListOf<String>()
        var foldersSeen = 0
        var truncated = false

        if (!descendants) {
            // Only what sits directly in this folder: the folders he can see without
            // opening anything, which is what "empty here" means to someone tidying one
            // level at a time.
            val children = provider.list(rootId)
            foldersSeen = 1
            children.filter { it.isDirectory }.forEach { folder ->
                currentCoroutineContext().ensureActive()
                val inside = provider.list(folder.id)
                if (inside.isEmpty()) empty += EmptyFolder(folder)
            }
            return@withContext EmptyFolderScan(empty, foldersSeen, truncated)
        }

        suspend fun walk(folderId: String, trail: List<String>) {
            if (foldersSeen >= maxFolders) {
                truncated = true
                return
            }
            foldersSeen++
            val children = provider.list(folderId)
            val folders = children.filter { it.isDirectory }
            if (children.isEmpty() && folderId != rootId) {
                val folder = provider.get(folderId) ?: StorageFile(
                    id = folderId,
                    name = folderId,
                    parentId = null,
                    isDirectory = true,
                    size = null,
                    modifiedAt = null,
                    mimeType = null,
                    providerId = provider.providerId,
                )
                empty += EmptyFolder(folder, trail)
                visited += folderId
                return
            }
            folders.forEach { child ->
                currentCoroutineContext().ensureActive()
                walk(child.id, trail + child.name)
            }
        }

        walk(rootId, emptyList())
        EmptyFolderScan(empty, foldersSeen, truncated)
    }

    /**
     * Files under [rootId] whose fingerprint starts with [query].
     *
     * He asked for the search to look around first and only then offer the whole device:
     * hashing is slow, so the nearby answer is cheap and the wide one is his choice. The
     * walk stops at [maxEntries] entries and hashes at most [maxHashed] files, and
     * [FingerprintScan.truncated] says when it stopped early rather than implying the
     * device holds nothing else.
     */
    suspend fun findByFingerprint(
        rootId: String,
        query: String,
        maxEntries: Int = 1500,
        maxHashed: Int = 300,
        descendants: Boolean = true,
        /**
         * How many files an earlier run of the same search already hashed.
         *
         * A search over a whole phone can stop at its cap, and the way on is to carry on
         * rather than to start again: the walk is in the same order each time, so the first
         * [alreadyHashed] files are stepped over without reading them, and the run picks up
         * where the last one stopped. They are counted in [onHashed] so the screen shows one
         * growing number instead of starting from zero again.
         */
        alreadyHashed: Int = 0,
        /**
         * How many files have been hashed so far.
         *
         * A fingerprint search can read hundreds of files, and the screen shows that it is
         * still working rather than a spinner with nothing behind it. Hashing is slow, so
         * this is the one number that tells him it is moving.
         */
        onHashed: (Int) -> Unit = {},
    ): FingerprintScan = withContext(ioDispatcher) {
        val wanted = query.replace(" ", "").replace(":", "").lowercase()
        val found = mutableListOf<StorageFile>()
        var entriesSeen = 0
        var hashed = 0
        var skipped = 0
        var truncated = false

        val pending = ArrayDeque<String>()
        pending.addLast(rootId)
        while (pending.isNotEmpty()) {
            if (entriesSeen >= maxEntries || hashed >= maxHashed) {
                truncated = true
                break
            }
            val folderId = pending.removeFirst()
            for (child in provider.list(folderId)) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (child.isDirectory) {
                    if (descendants) pending.addLast(child.id)
                    continue
                }
                // The files an earlier run already read are stepped over, not read again.
                if (skipped < alreadyHashed) {
                    skipped++
                    continue
                }
                if (hashed >= maxHashed) {
                    truncated = true
                    break
                }
                hashed++
                onHashed(alreadyHashed + hashed)
                val longer = runCatching { sha256(child.id) }.getOrNull() ?: continue
                val shorter = runCatching { sha1(child.id) }.getOrNull()
                if (longer.startsWith(wanted) || shorter?.startsWith(wanted) == true) {
                    found += child
                }
            }
        }
        FingerprintScan(found, entriesSeen, hashed, truncated)
    }

    /**
     * The top of the storage the folder at [folderId] sits in.
     *
     * Walking up rather than asking for a root id keeps this working for every provider:
     * the first folder whose parent is itself, or which has no parent, is the top.
     */
    suspend fun storageRootOf(folderId: String): String {
        var current = folderId
        var guard = 0
        while (guard++ < 64) {
            val file = runCatching { provider.get(current) }.getOrNull() ?: return current
            val parent = file.parentId ?: return current
            if (parent == current) return current
            current = parent
        }
        return current
    }

    /** What a fingerprint search found, and how much of the folder it had to read. */
    data class FingerprintScan(
        val files: List<StorageFile>,
        val entriesSeen: Int,
        val hashed: Int,
        val truncated: Boolean,
    )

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
        /** Only files at least this big are reported: the size he typed in. */
        minBytes: Long = 0L,
        /**
         * Whether to walk into the folders under the root.
         *
         * Off, this is what sits in the folder he is looking at: the files he can see. On,
         * it is the full scan, which goes into every folder under it and remembers the way
         * down so each row can say where the file is.
         */
        descendants: Boolean = false,
    ): LargestFileScan = withContext(ioDispatcher) {
        val found = mutableListOf<LargestFile>()
        var entriesSeen = 0
        var truncated = false

        val pending = ArrayDeque<Pair<String, List<String>>>()
        pending.addLast(rootId to emptyList())
        while (pending.isNotEmpty()) {
            if (entriesSeen >= maxEntries) {
                truncated = true
                break
            }
            val (folderId, trail) = pending.removeFirst()
            for (child in provider.list(folderId)) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (entriesSeen > maxEntries) {
                    truncated = true
                    break
                }
                if (child.isDirectory) {
                    if (descendants) pending.addLast(child.id to (trail + child.name))
                } else if ((child.size ?: 0L) >= minBytes) {
                    found += LargestFile(child, trail)
                }
            }
        }
        if (pending.isNotEmpty()) truncated = true
        LargestFileScan(
            files = found.sortedByDescending { it.file.size ?: 0L }.take(limit),
            entriesSeen = entriesSeen,
            truncated = truncated,
        )
    }

    /**
     * Files with nothing in them, under [rootId].
     *
     * The other half of tidying up: an empty folder costs nothing, an empty file that was
     * meant to hold something costs the same nothing and is harder to notice. A file whose
     * size the phone will not say is left out rather than guessed at, because "probably
     * empty" is not a reason to offer a delete button.
     */
    suspend fun emptyFiles(
        rootId: String,
        maxEntries: Int = 5000,
        /** Whether to look inside the folders under the root as well as at them. */
        descendants: Boolean = true,
    ): EmptyFileScan = withContext(ioDispatcher) {
        val found = mutableListOf<EmptyFile>()
        var entriesSeen = 0
        var truncated = false

        val pending = ArrayDeque<Pair<String, List<String>>>()
        pending.addLast(rootId to emptyList())
        while (pending.isNotEmpty()) {
            if (entriesSeen >= maxEntries) {
                truncated = true
                break
            }
            val (folderId, trail) = pending.removeFirst()
            for (child in provider.list(folderId)) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (entriesSeen > maxEntries) {
                    truncated = true
                    break
                }
                if (child.isDirectory) {
                    if (descendants) pending.addLast(child.id to (trail + child.name))
                } else if (child.size == 0L) {
                    found += EmptyFile(child, trail)
                }
            }
        }
        if (pending.isNotEmpty()) truncated = true
        EmptyFileScan(found, entriesSeen, truncated)
    }

    /**
     * Files under [rootId] that hold the same bytes, grouped.
     *
     * Size first, then a SHA-256 only for files whose size is shared: hashing
     * every file in a folder would read gigabytes to answer a question that a
     * comparison of sizes usually settles. Empty files are left out, because
     * every one of them is "identical" and the list would be noise.
     */
    suspend fun duplicates(
        rootId: String,
        maxEntries: Int = 5000,
    ): DuplicateScan = withContext(ioDispatcher) {
        val files = mutableListOf<StorageFile>()
        var entriesSeen = 0
        var truncated = false

        suspend fun walk(folderId: String) {
            if (entriesSeen >= maxEntries) {
                truncated = true
                return
            }
            for (child in provider.list(folderId)) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (entriesSeen > maxEntries) {
                    truncated = true
                    return
                }
                if (child.isDirectory) walk(child.id) else files += child
            }
        }

        walk(rootId)

        val bySize = files
            .filter { (it.size ?: 0L) > 0L }
            .groupBy { it.size ?: 0L }
            .filterValues { it.size > 1 }

        val groups = mutableListOf<DuplicateGroup>()
        bySize.forEach { (size, candidates) ->
            val byHash = candidates.groupBy { file -> sha256(file.id) }
            byHash.forEach { (hash, sameContent) ->
                if (sameContent.size > 1) {
                    groups += DuplicateGroup(size = size, hash = hash, files = sameContent)
                }
            }
        }

        val sorted = groups.sortedByDescending { it.size * (it.files.size - 1) }
        DuplicateScan(
            groups = sorted,
            entriesSeen = entriesSeen,
            truncated = truncated,
            wastedBytes = sorted.sumOf { it.size * (it.files.size - 1) },
        )
    }

    /**
     * How much space every folder under [rootId] takes, not only the ones directly in it.
     *
     * The plain space scan answers "what is big here". This one answers "what is big
     * anywhere below here", which is the question a phone that has filled up actually
     * asks: the folder taking the room is often three levels down. Each folder is measured
     * once, from its own total, and the way down is kept so a row can say where it is.
     */
    suspend fun fullSpaceScan(
        rootId: String,
        maxEntries: Int = 20000,
    ): DeepSpaceScan = withContext(ioDispatcher) {
        val folders = mutableListOf<DeepFolderSize>()
        var total = 0L
        var entriesSeen = 0
        var truncated = false

        suspend fun sizeOf(folderId: String, trail: List<String>): Long {
            if (entriesSeen >= maxEntries) {
                truncated = true
                return 0L
            }
            var bytes = 0L
            var files = 0
            for (child in provider.list(folderId)) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (entriesSeen > maxEntries) {
                    truncated = true
                    break
                }
                if (child.isDirectory) {
                    bytes += sizeOf(child.id, trail + child.name)
                } else {
                    bytes += child.size ?: 0L
                    files++
                }
            }
            if (folderId != rootId) {
                val folder = provider.get(folderId) ?: StorageFile(
                    id = folderId,
                    name = trail.lastOrNull() ?: folderId,
                    parentId = null,
                    isDirectory = true,
                    size = null,
                    modifiedAt = null,
                    mimeType = null,
                    providerId = provider.providerId,
                )
                folders += DeepFolderSize(folder, bytes, files, trail.dropLast(1))
            }
            return bytes
        }

        total = sizeOf(rootId, emptyList())
        DeepSpaceScan(
            folders = folders.sortedByDescending { it.bytes },
            totalBytes = total,
            entriesSeen = entriesSeen,
            truncated = truncated,
        )
    }

    /**
     * How much space each folder directly under [rootId] takes, largest first.
     *
     * The walk adds up the size of every file it meets, so a folder's figure
     * includes everything inside it however deep. Files sitting directly in
     * [rootId] are counted in the total but have no folder of their own, and the
     * scan stops at [maxEntries] like the others.
     */
    suspend fun folderSizes(
        rootId: String,
        maxEntries: Int = 5000,
    ): StorageScan = withContext(ioDispatcher) {
        val folders = mutableListOf<FolderSize>()
        var total = 0L
        var entriesSeen = 0
        var truncated = false

        suspend fun sizeOf(folderId: String): Long {
            if (entriesSeen >= maxEntries) {
                truncated = true
                return 0L
            }
            var bytes = 0L
            var files = 0
            for (child in provider.list(folderId)) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (entriesSeen > maxEntries) {
                    truncated = true
                    return bytes
                }
                if (child.isDirectory) {
                    bytes += sizeOf(child.id)
                } else {
                    bytes += child.size ?: 0L
                    files++
                }
            }
            return bytes
        }

        for (child in provider.list(rootId)) {
            currentCoroutineContext().ensureActive()
            if (child.isDirectory) {
                val before = entriesSeen
                val bytes = sizeOf(child.id)
                folders += FolderSize(
                    folder = child,
                    bytes = bytes,
                    files = entriesSeen - before,
                )
                total += bytes
            } else {
                entriesSeen++
                total += child.size ?: 0L
            }
        }

        StorageScan(
            folders = folders.sortedByDescending { it.bytes },
            totalBytes = total,
            entriesSeen = entriesSeen,
            truncated = truncated,
        )
    }

    /**
     * How much a folder holds: total bytes, files and folders inside it.
     *
     * One walk, the same entry cap as the other tools, and an honest flag when it
     * stopped early, because a size that quietly leaves out half a folder is worse
     * than one that admits it is partial.
     */
    suspend fun summarize(
        folderId: String,
        maxEntries: Int = 5000,
    ): FolderSummary = withContext(ioDispatcher) {
        var bytes = 0L
        var files = 0
        var folders = 0
        var entriesSeen = 0
        var truncated = false

        suspend fun walk(current: String) {
            if (entriesSeen >= maxEntries) {
                truncated = true
                return
            }
            for (child in provider.list(current)) {
                currentCoroutineContext().ensureActive()
                entriesSeen++
                if (entriesSeen > maxEntries) {
                    truncated = true
                    return
                }
                if (child.isDirectory) {
                    folders++
                    walk(child.id)
                } else {
                    files++
                    bytes += child.size ?: 0L
                }
            }
        }

        walk(folderId)
        FolderSummary(bytes = bytes, files = files, folders = folders, truncated = truncated)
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
/**
 * One empty folder, and where it is.
 *
 * The path is built during the walk rather than read off the folder's id: an id is a real
 * path on the phone but a document id for a folder picked through the system picker, and a
 * document id is not something a person can read. The walk knows the trail, so it says it.
 */
data class EmptyFolder(
    val file: StorageFile,
    /**
     * The folders above it, outermost first, from the one the scan started at.
     *
     * Pieces rather than one joined line: the folder the scan started at may be internal
     * storage, and only the screen knows what this phone calls that in the language that is on.
     */
    val trail: List<String> = emptyList(),
)

data class EmptyFolderScan(
    val folders: List<EmptyFolder>,
    val foldersSeen: Int,
    val truncated: Boolean,
)

/** What a folder holds. */
data class FolderSummary(
    val bytes: Long,
    val files: Int,
    val folders: Int,
    val truncated: Boolean,
)

/** One folder directly under the folder being browsed, with what it takes. */
data class FolderSize(
    val folder: StorageFile,
    val bytes: Long,
    val files: Int,
)

/** One folder in the full space scan: what it takes, and the way down to it. */
data class DeepFolderSize(
    val folder: StorageFile,
    val bytes: Long,
    val files: Int,
    val trail: List<String> = emptyList(),
)

/** What one full space scan found. */
data class DeepSpaceScan(
    val folders: List<DeepFolderSize>,
    val totalBytes: Long,
    val entriesSeen: Int,
    val truncated: Boolean,
)

/** What one storage scan found. */
data class StorageScan(
    val folders: List<FolderSize>,
    val totalBytes: Long,
    val entriesSeen: Int,
    val truncated: Boolean,
)

/** Files that hold the same bytes. */
data class DuplicateGroup(
    val size: Long,
    val hash: String,
    val files: List<StorageFile>,
)

/** What one duplicate scan found, and how much space the copies take. */
data class DuplicateScan(
    val groups: List<DuplicateGroup>,
    val entriesSeen: Int,
    val truncated: Boolean,
    val wastedBytes: Long,
)

/** One file the largest-files scan found, and the folders it sits in under the scan's root. */
data class LargestFile(
    val file: StorageFile,
    val trail: List<String> = emptyList(),
)

/** What one largest-files scan found. */
data class LargestFileScan(
    val files: List<LargestFile>,
    val entriesSeen: Int,
    val truncated: Boolean,
)

/** One file with nothing in it, and the folders it sits in under the scan's root. */
data class EmptyFile(
    val file: StorageFile,
    val trail: List<String> = emptyList(),
)

/** What one empty-files scan found. */
data class EmptyFileScan(
    val files: List<EmptyFile>,
    val entriesSeen: Int,
    val truncated: Boolean,
)
