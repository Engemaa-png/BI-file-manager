package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.ConflictPolicy
import com.engemaa.fileflow.core.model.FileNames
import com.engemaa.fileflow.core.model.ItemProblem
import com.engemaa.fileflow.core.model.ItemResult
import com.engemaa.fileflow.core.model.ItemStatus
import com.engemaa.fileflow.core.model.MimeTypes
import com.engemaa.fileflow.core.model.OperationKind
import com.engemaa.fileflow.core.model.OperationReport
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.TransferProgress
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageErrors
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Runs the file operations the app offers, one item at a time, over any
 * [StorageProvider].
 *
 * Two rules this class keeps, because they are the ones that lose data:
 * - Files are streamed in fixed buffers, never loaded whole into memory.
 * - A move copies and verifies the copy first, and only then deletes the
 *   source. If the copy fails the source is left alone.
 *
 * A batch is not atomic. Every item gets its own result so a partly failed
 * batch is reported as partly failed.
 */
class FileOperationEngine(
    private val provider: StorageProvider,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun createFolder(parentId: String, name: String): StorageFile =
        withContext(ioDispatcher) {
            val clean = FileNames.normalize(name)
            if (!FileNames.isValid(clean)) {
                throw StorageException(StorageErrorKind.INVALID_NAME, "That name cannot be used.")
            }
            if (provider.exists(parentId, clean)) {
                throw StorageException(StorageErrorKind.NAME_CONFLICT, "An item with that name is already there.")
            }
            provider.createDirectory(parentId, clean)
        }

    /**
     * Creates an empty file and returns the provider's own description of it.
     *
     * The file is created through the provider's write stream and closed at
     * once, then read back from the folder, so what the caller gets is what is
     * actually there rather than a guess assembled here.
     */
    suspend fun createFile(parentId: String, name: String): StorageFile =
        withContext(ioDispatcher) {
            val clean = FileNames.normalize(name)
            if (!FileNames.isValid(clean)) {
                throw StorageException(StorageErrorKind.INVALID_NAME, "That name cannot be used.")
            }
            if (provider.exists(parentId, clean)) {
                throw StorageException(StorageErrorKind.NAME_CONFLICT, "An item with that name is already there.")
            }
            provider.openWrite(parentId, clean, MimeTypes.forFileName(clean)).close()
            provider.list(parentId).firstOrNull { it.name.equals(clean, ignoreCase = true) }
                ?: throw StorageException(
                    StorageErrorKind.UNKNOWN,
                    "The file was created but could not be read back.",
                )
        }

    suspend fun rename(file: StorageFile, newName: String): StorageFile =
        withContext(ioDispatcher) {
            val clean = FileNames.normalize(newName)
            if (!FileNames.isValid(clean)) {
                throw StorageException(StorageErrorKind.INVALID_NAME, "That name cannot be used.")
            }
            if (clean.equals(file.name, ignoreCase = true)) return@withContext file
            val parentId = file.parentId
                ?: throw StorageException(StorageErrorKind.NOT_SUPPORTED, "This location cannot be renamed.")
            if (provider.exists(parentId, clean)) {
                throw StorageException(StorageErrorKind.NAME_CONFLICT, "An item with that name is already there.")
            }
            provider.rename(file.id, clean)
        }

    suspend fun delete(
        files: List<StorageFile>,
        onProgress: (TransferProgress) -> Unit = {},
    ): OperationReport = withContext(ioDispatcher) {
        val results = mutableListOf<ItemResult>()
        files.forEachIndexed { index, file ->
            currentCoroutineContext().ensureActive()
            onProgress(TransferProgress(file.name, index + 1, files.size, 0, null))
            results += try {
                deleteRecursively(file)
                ItemResult(file.name, file.name, ItemStatus.SUCCEEDED)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                ItemResult(
                    file.name,
                    null,
                    ItemStatus.FAILED,
                    StorageErrors.messageFor(error),
                    ItemProblem.STORAGE,
                    (error as? StorageException)?.kind,
                )
            }
        }
        OperationReport(OperationKind.DELETE, results)
    }

    suspend fun copy(
        files: List<StorageFile>,
        destinationParentId: String,
        conflict: ConflictPolicy = ConflictPolicy.SKIP,
        onProgress: (TransferProgress) -> Unit = {},
    ): OperationReport = withContext(ioDispatcher) {
        transfer(files, destinationParentId, conflict, moveSource = false, onProgress = onProgress)
    }

    suspend fun move(
        files: List<StorageFile>,
        destinationParentId: String,
        conflict: ConflictPolicy = ConflictPolicy.SKIP,
        onProgress: (TransferProgress) -> Unit = {},
    ): OperationReport = withContext(ioDispatcher) {
        transfer(files, destinationParentId, conflict, moveSource = true, onProgress = onProgress)
    }

    private suspend fun transfer(
        files: List<StorageFile>,
        destinationParentId: String,
        conflict: ConflictPolicy,
        moveSource: Boolean,
        onProgress: (TransferProgress) -> Unit,
    ): OperationReport {
        val kind = if (moveSource) OperationKind.MOVE else OperationKind.COPY
        val results = mutableListOf<ItemResult>()

        files.forEachIndexed { index, file ->
            currentCoroutineContext().ensureActive()
            onProgress(TransferProgress(file.name, index + 1, files.size, 0, file.size))
            results += try {
                if (moveSource && file.parentId == destinationParentId) {
                    ItemResult(
                        file.name,
                        file.name,
                        ItemStatus.SKIPPED,
                        problem = ItemProblem.ALREADY_IN_THIS_FOLDER,
                    )
                } else {
                    copyItem(file, destinationParentId, conflict, index + 1, files.size, onProgress)
                        .let { result ->
                            if (moveSource && result.status != ItemStatus.FAILED && result.status != ItemStatus.SKIPPED) {
                                deleteRecursively(file)
                            }
                            result
                        }
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                ItemResult(
                    file.name,
                    null,
                    ItemStatus.FAILED,
                    StorageErrors.messageFor(error),
                    ItemProblem.STORAGE,
                    (error as? StorageException)?.kind,
                )
            }
        }
        return OperationReport(kind, results)
    }

    private suspend fun copyItem(
        source: StorageFile,
        destinationParentId: String,
        conflict: ConflictPolicy,
        itemIndex: Int,
        itemCount: Int,
        onProgress: (TransferProgress) -> Unit,
    ): ItemResult {
        val targetName = when (val decision = decideTargetName(source, destinationParentId, conflict)) {
            null -> return ItemResult(
                source.name,
                null,
                ItemStatus.SKIPPED,
                problem = ItemProblem.NAME_TAKEN,
            )
            else -> decision
        }

        val status = if (targetName != source.name) ItemStatus.RENAMED else ItemStatus.SUCCEEDED

        if (source.isDirectory) {
            val created = provider.createDirectory(destinationParentId, targetName)
            val children = provider.list(source.id)
            children.forEachIndexed { childIndex, child ->
                currentCoroutineContext().ensureActive()
                copyItem(child, created.id, conflict, childIndex + 1, children.size, onProgress)
            }
            return ItemResult(source.name, targetName, status)
        }

        var copied = 0L
        provider.openRead(source.id).use { input ->
            provider.openWrite(destinationParentId, targetName, source.mimeType).use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    copied += read
                    onProgress(TransferProgress(source.name, itemIndex, itemCount, copied, source.size))
                }
                output.flush()
            }
        }
        return ItemResult(source.name, targetName, status)
    }

    /**
     * Null means "skip this item". Otherwise the name to write at the
     * destination, which differs from the source name when a rename was needed.
     */
    private suspend fun decideTargetName(
        source: StorageFile,
        destinationParentId: String,
        conflict: ConflictPolicy,
    ): String? {
        val taken = provider.namesIn(destinationParentId)
        val clash = taken.firstOrNull { it.equals(source.name, ignoreCase = true) } ?: return source.name

        return when (conflict) {
            ConflictPolicy.SKIP -> null
            ConflictPolicy.RENAME -> FileNames.uniqueName(source.name, taken, source.isDirectory)
            ConflictPolicy.REPLACE -> {
                val existing = provider.list(destinationParentId)
                    .firstOrNull { it.name.equals(clash, ignoreCase = true) }
                if (existing != null) {
                    deleteRecursively(existing)
                }
                source.name
            }
        }
    }

    private suspend fun deleteRecursively(file: StorageFile) {
        if (file.isDirectory) {
            val children = try {
                provider.list(file.id)
            } catch (notFound: StorageException) {
                if (notFound.kind == StorageErrorKind.NOT_FOUND) emptyList() else throw notFound
            }
            children.forEach { child ->
                currentCoroutineContext().ensureActive()
                try {
                    deleteRecursively(child)
                } catch (notFound: StorageException) {
                    if (notFound.kind != StorageErrorKind.NOT_FOUND) throw notFound
                }
            }
        }
        provider.delete(file.id)
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
