package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.ConflictPolicy
import com.engemaa.fileflow.core.model.ItemProblem
import com.engemaa.fileflow.core.model.ItemResult
import com.engemaa.fileflow.core.model.ItemStatus
import com.engemaa.fileflow.core.model.OperationKind
import com.engemaa.fileflow.core.model.OperationReport
import com.engemaa.fileflow.core.model.FileNames
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.model.formatSize
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * What happened to one file carried between the phone and a server.
 *
 * [problem] is a kind rather than a sentence, so the line that says it can be written in the
 * language that is on; [said] keeps words that came from somewhere else and cannot be
 * translated, and the numbers the sentence needs travel with it.
 */
data class TransferOutcome(
    val source: String,
    val landedAs: String?,
    val bytes: Long?,
    val copied: Boolean,
    val problem: TransferProblem,
    val said: String? = null,
    val written: Long? = null,
    val expected: Long? = null,
)

/** What became of one carried file. */
enum class TransferProblem {
    COPIED,
    SAVED_AS,
    REPLACED,
    SHORT_COPY,
    LEFT_OUT_ALREADY_THERE,
    FOLDER_NOT_CARRIED,
    DID_NOT_ARRIVE,
}

/**
 * Carries one file between two providers: a server and a folder on the phone,
 * or the other way round.
 *
 * It streams, so a large file is never held in memory, and it decides clashes
 * the same way the copy inside one place does, so a file carried across does
 * not behave differently from a file copied next to it.
 */
object CrossTransfer {

    suspend fun carry(
        file: StorageFile,
        from: StorageProvider,
        to: StorageProvider,
        intoFolderId: String,
        conflict: ConflictPolicy = ConflictPolicy.RENAME,
        onProgress: ((copied: Long, total: Long?) -> Unit)? = null,
        ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): TransferOutcome = withContext(ioDispatcher) {
        carryHere(file, from, to, intoFolderId, conflict, onProgress)
    }

    /**
     * The work itself, on the thread the caller chose.
     *
     * Reading and writing a stream is blocking, so it must never happen on the
     * thread that draws the screen: the caller reaches this through [carry], which
     * moves it off that thread.
     */
    private suspend fun carryHere(
        file: StorageFile,
        from: StorageProvider,
        to: StorageProvider,
        intoFolderId: String,
        conflict: ConflictPolicy,
        onProgress: ((copied: Long, total: Long?) -> Unit)?,
    ): TransferOutcome {
        if (file.isDirectory) {
            return TransferOutcome(
                source = file.name,
                landedAs = null,
                bytes = null,
                copied = false,
                problem = TransferProblem.FOLDER_NOT_CARRIED,
            )
        }
        val existing = runCatching { to.list(intoFolderId) }.getOrElse {
            return failed(file.name, it)
        }
        val taken = existing.mapTo(LinkedHashSet()) { it.name }
        val alreadyThere = taken.firstOrNull { it.equals(file.name, ignoreCase = true) }
        val target = when {
            alreadyThere == null -> file.name
            conflict == ConflictPolicy.SKIP -> {
                return TransferOutcome(
                    source = file.name,
                    landedAs = null,
                    bytes = null,
                    copied = false,
                    problem = TransferProblem.LEFT_OUT_ALREADY_THERE,
                    said = file.name,
                )
            }
            conflict == ConflictPolicy.RENAME ->
                FileNames.uniqueName(file.name, taken, file.isDirectory)
            else -> file.name
        }
        val replaced = if (conflict == ConflictPolicy.REPLACE && alreadyThere != null) {
            existing.firstOrNull { it.name.equals(file.name, ignoreCase = true) }
        } else {
            null
        }
        return try {
            if (replaced != null) to.delete(replaced.id)
            val written = from.openRead(file.id).use { input ->
                to.openWrite(intoFolderId, target, file.mimeType).use { output ->
                    streamThrough(input, output, file.size, onProgress)
                }
            }
            val expected = file.size
            val short = expected != null && expected > 0 && written != expected
            val problem = when {
                short -> TransferProblem.SHORT_COPY
                target != file.name -> TransferProblem.SAVED_AS
                replaced != null -> TransferProblem.REPLACED
                else -> TransferProblem.COPIED
            }
            if (short) removeQuietly(to, intoFolderId, target)
            TransferOutcome(
                source = file.name,
                landedAs = if (short) null else target,
                bytes = written,
                copied = !short,
                problem = problem,
                said = when (problem) {
                    TransferProblem.SAVED_AS -> target
                    TransferProblem.REPLACED -> file.name
                    else -> null
                },
                written = written,
                expected = expected,
            )
        } catch (stopped: kotlinx.coroutines.CancellationException) {
            // Stopping is not a failure of the file, but a half-written one is
            // left behind by every provider that opens a stream, so it goes.
            removeQuietly(to, intoFolderId, target)
            throw stopped
        } catch (error: StorageException) {
            removeQuietly(to, intoFolderId, target)
            failed(file.name, error)
        } catch (error: Exception) {
            removeQuietly(to, intoFolderId, target)
            failed(file.name, error)
        }
    }

    /**
     * Copies in chunks so progress can be reported and a stop can take effect
     * between two of them, instead of after the whole file.
     */
    private suspend fun streamThrough(
        input: java.io.InputStream,
        output: java.io.OutputStream,
        total: Long?,
        onProgress: ((Long, Long?) -> Unit)?,
    ): Long {
        val buffer = ByteArray(CHUNK)
        var copied = 0L
        onProgress?.invoke(0L, total)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            copied += read
            onProgress?.invoke(copied, total)
        }
        output.flush()
        return copied
    }

    /** Takes away what a stopped or failed transfer left behind, if it is there. */
    private suspend fun removeQuietly(to: StorageProvider, intoFolderId: String, name: String) {
        runCatching {
            val left = to.list(intoFolderId).firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (left != null) to.delete(left.id)
        }
    }

    private const val CHUNK = 64 * 1024

    /** One plain sentence for the result sheet, and whether anything arrived. */
    suspend fun carryAll(
        files: List<StorageFile>,
        from: StorageProvider,
        to: StorageProvider,
        intoFolderId: String,
        conflict: ConflictPolicy = ConflictPolicy.RENAME,
    ): List<TransferOutcome> = files.map { carry(it, from, to, intoFolderId, conflict) }

    private fun failed(name: String, error: Throwable): TransferOutcome {
        val said = (error as? StorageException)?.message
            ?: error.message
            ?: "The copy stopped for no stated reason."
        return TransferOutcome(
            source = name,
            landedAs = null,
            bytes = null,
            copied = false,
            problem = TransferProblem.DID_NOT_ARRIVE,
            said = name + ": " + said,
        )
    }
}

/** The same per-item report the copy inside one place produces, so one sheet shows both. */
fun TransferOutcome.toItemResult(): ItemResult = ItemResult(
    name = source,
    destinationName = landedAs,
    status = when {
        copied && landedAs != null && landedAs != source -> ItemStatus.RENAMED
        copied -> ItemStatus.SUCCEEDED
        else -> ItemStatus.FAILED
    },
    message = if (copied) null else said,
    problem = if (copied) null else ItemProblem.DID_NOT_ARRIVE,
)

fun transferReport(kind: OperationKind, outcomes: List<TransferOutcome>): OperationReport =
    OperationReport(kind = kind, items = outcomes.map { it.toItemResult() })
