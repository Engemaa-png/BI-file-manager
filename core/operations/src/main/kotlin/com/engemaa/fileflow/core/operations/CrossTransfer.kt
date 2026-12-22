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
import kotlinx.coroutines.NonCancellable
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
        if (file.name.isEmpty() || file.name == "." || file.name == ".." ||
            '/' in file.name
        ) {
            return failed(file.name, IllegalArgumentException("That name cannot be carried."))
        }
        val existing = try {
            to.list(intoFolderId)
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            return failed(file.name, error)
        }
        // A server's names are case-sensitive and the phone's usually are not:
        // "file.txt" beside "File.txt" is a second file on one and a clash on
        // the other, and treating them alike either renames needlessly or -
        // worse, in the cleanup below - deletes the wrong one.
        val caseSensitive = to.providerId == "sftp" || to.providerId.startsWith("sftp:")
        fun sameName(one: String, other: String): Boolean =
            if (caseSensitive) one == other else one.equals(other, ignoreCase = true)
        val taken = existing.mapTo(LinkedHashSet()) { it.name }
        val alreadyThere = taken.firstOrNull { sameName(it, file.name) }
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
            conflict == ConflictPolicy.RENAME -> uniqueName(file.name, taken, caseSensitive)
            else -> file.name
        }
        val replaced = if (conflict == ConflictPolicy.REPLACE && alreadyThere != null) {
            existing.firstOrNull { sameName(it.name, file.name) }
        } else {
            null
        }
        // Only a file this transfer created may be cleaned up after a failure.
        // A name that was already there - under any spelling the destination
        // treats as the same - is somebody else's file.
        val targetWasThere = taken.any { sameName(it, target) } && replaced == null
        // Cleanup may only take away what this transfer actually put there.
        // Until the destination is touched, a failure - a source that will
        // not open, above all - must leave even a file marked for replacing
        // exactly as it was.
        var destinationTouched = false
        return try {
            val written = from.openRead(file.id).use { input ->
                // The source is open before anything at the destination is
                // removed, so a source that cannot be read costs nothing there.
                if (replaced != null) {
                    to.delete(replaced.id)
                    destinationTouched = true
                }
                destinationTouched = true
                to.openWrite(intoFolderId, target, file.mimeType).use { output ->
                    streamThrough(input, output, file.size, onProgress)
                }
            }
            val expected = file.size
            // Short means less arrived than the source said it held. More
            // arriving is a source that grew while it was read, not a failure,
            // and a stale size must not condemn a completed copy.
            val short = expected != null && expected > 0 && written < expected
            val problem = when {
                short -> TransferProblem.SHORT_COPY
                target != file.name -> TransferProblem.SAVED_AS
                replaced != null -> TransferProblem.REPLACED
                else -> TransferProblem.COPIED
            }
            if (short && destinationTouched && !targetWasThere) removeQuietly(to, intoFolderId, target, caseSensitive)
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
            if (destinationTouched && !targetWasThere) {
                withContext(NonCancellable) {
                    removeQuietly(to, intoFolderId, target, caseSensitive)
                }
            }
            throw stopped
        } catch (error: StorageException) {
            if (destinationTouched && !targetWasThere) {
                removeQuietly(to, intoFolderId, target, caseSensitive)
            }
            failed(file.name, error)
        } catch (error: Exception) {
            if (destinationTouched && !targetWasThere) {
                removeQuietly(to, intoFolderId, target, caseSensitive)
            }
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
        var emptyReads = 0
        onProgress?.invoke(0L, total)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) break
            if (read == 0) {
                // A stream may hand back nothing once without being finished;
                // treating that as the end would truncate the copy silently.
                if (++emptyReads > MAX_EMPTY_READS) {
                    throw java.io.IOException("The source stopped giving data.")
                }
                continue
            }
            emptyReads = 0
            output.write(buffer, 0, read)
            copied += read
            onProgress?.invoke(copied, total)
        }
        output.flush()
        return copied
    }

    /**
     * Takes away what a stopped or failed transfer left behind, if it is
     * there - matched by the destination's own spelling rule, so the cleanup
     * can never take a differently-cased namesake instead.
     */
    private suspend fun removeQuietly(
        to: StorageProvider,
        intoFolderId: String,
        name: String,
        caseSensitive: Boolean,
    ) {
        runCatching {
            val left = to.list(intoFolderId).firstOrNull {
                if (caseSensitive) it.name == name else it.name.equals(name, ignoreCase = true)
            }
            if (left != null) to.delete(left.id)
        }
    }

    /** The first free name, compared the way the destination compares names. */
    private fun uniqueName(name: String, taken: Set<String>, caseSensitive: Boolean): String {
        if (!caseSensitive) return FileNames.uniqueName(name, taken, isDirectory = false)
        if (name !in taken) return name
        var counter = 1
        while (true) {
            val candidate = FileNames.withSuffix(name, counter, isDirectory = false)
            if (candidate !in taken) return candidate
            counter++
        }
    }

    private const val CHUNK = 64 * 1024
    private const val MAX_EMPTY_READS = 100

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
