package com.engemaa.fileflow.extras

import com.engemaa.fileflow.core.archive.ArchiveException
import com.engemaa.fileflow.core.archive.ArchiveLimits
import com.engemaa.fileflow.core.archive.ArchivePassword
import com.engemaa.fileflow.core.archive.ArchivePaths
import com.engemaa.fileflow.core.archive.ArchiveProblem
import com.engemaa.fileflow.core.archive.ArchiveSafety
import com.engemaa.fileflow.core.archive.ZipEntryInfo
import com.engemaa.fileflow.core.archive.ZipExtractReport
import com.engemaa.fileflow.core.archive.ZipSink
import com.github.junrar.Archive
import com.github.junrar.rarfile.FileHeader
import java.io.BufferedInputStream
import java.io.InputStream

/**
 * RAR, read only: what is inside one, and how to get it out.
 *
 * It lives in the extras folder rather than in the app because of its licence. The library that
 * reads RAR is under the UnRAR licence, which is not free enough for the simple edition, so the
 * simple build - this repository with `extras/` deleted - has no RAR at all and says so instead
 * of failing to open one. Nothing here writes a RAR: making one needs the proprietary encoder,
 * which this app does not ship and does not want.
 *
 * The rules are the ones every other read applies, because an archive is untrusted whatever its
 * extension: a path that would leave the folder is refused before anything is written, an entry
 * that is a link is refused rather than followed, and the entry count, the per-entry and total
 * sizes and the growth ratio are judged the same way. One bad entry does not stop the rest.
 */
class RarArchive(private val limits: ArchiveLimits = ArchiveLimits()) {

    fun list(input: InputStream, password: String? = null): List<ZipEntryInfo> {
        val counted = Counting(BufferedInputStream(input))
        open(counted, password).use { archive ->
            val entries = mutableListOf<ZipEntryInfo>()
            var seen = 0
            for (header in archive.fileHeaders) {
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException(ArchiveProblem.TOO_MANY_ENTRIES, limits.maxEntries.toLong())
                }
                val name = header.fileNameString ?: header.fileName ?: continue
                if (ArchivePaths.isDangerous(name)) throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
                ArchiveSafety.refusalFor(kindOf(header))?.let { throw ArchiveException(it) }
                val path = ArchivePaths.sanitizeOrNull(name) ?: continue
                entries += ZipEntryInfo(
                    path = path,
                    isDirectory = header.isDirectory,
                    size = header.fullUnpackSize,
                    // RAR packs in blocks, so there is no per-entry packed size to report.
                    compressedSize = 0L,
                    lastModified = header.mTime?.time ?: 0L,
                )
            }
            return entries
        }
    }

    fun extract(
        input: InputStream,
        sink: ZipSink,
        selection: Set<String>? = null,
        password: String? = null,
        onProgress: (String) -> Unit = {},
    ): ZipExtractReport {
        val extracted = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        val failed = LinkedHashMap<String, String>()
        var totalBytes = 0L
        var seen = 0

        val counted = Counting(BufferedInputStream(input))
        try {
            open(counted, password).use { archive ->
                for (header in archive.fileHeaders) {
                    seen++
                    if (seen > limits.maxEntries) {
                        throw ArchiveException(ArchiveProblem.TOO_MANY_ENTRIES, limits.maxEntries.toLong())
                    }
                    val name = header.fileNameString ?: header.fileName ?: continue
                    if (ArchivePaths.isDangerous(name)) throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
                    ArchiveSafety.refusalFor(kindOf(header))?.let { throw ArchiveException(it) }
                    val path = ArchivePaths.sanitizeOrNull(name)
                    if (path == null) {
                        skipped += name
                        continue
                    }
                    val wanted = selection == null ||
                        selection.contains(path) ||
                        (header.isDirectory && ArchivePaths.isSelectedFolder(path, selection))
                    if (!wanted) continue

                    try {
                        if (header.isDirectory) {
                            sink.createDirectory(path)
                        } else {
                            sink.openEntry(path).use { output ->
                                archive.extractFile(header, output)
                                output.flush()
                            }
                            totalBytes += header.fullUnpackSize
                            if (totalBytes > limits.maxTotalUncompressedBytes) {
                                throw ArchiveException(ArchiveProblem.EXPANDS_TOO_FAR)
                            }
                            if (header.fullUnpackSize > limits.maxEntryBytes) {
                                throw ArchiveException(ArchiveProblem.ENTRY_TOO_LARGE)
                            }
                            if (isBomb(totalBytes, counted.count)) {
                                throw ArchiveException(ArchiveProblem.BOMB)
                            }
                        }
                        sink.commitEntry(path)
                        extracted += path
                        onProgress(path)
                    } catch (refused: ArchiveException) {
                        sink.discardEntry(path)
                        throw refused
                    } catch (error: Exception) {
                        sink.discardEntry(path)
                        failed[path] = error.message ?: "could not extract"
                    }
                }
            }
        } catch (refused: ArchiveException) {
            throw withPartial(refused, extracted, skipped, failed)
        }

        return ZipExtractReport(extracted = extracted, skipped = skipped, failed = failed)
    }

    /** What a header is, in the terms the safety rule speaks. */
    private fun kindOf(header: FileHeader): ArchiveSafety.EntryKind = when {
        header.isDirectory -> ArchiveSafety.EntryKind.DIRECTORY
        header.isFileHeader && header.fileName?.let { ArchivePaths.isSafe(it) } == true ->
            ArchiveSafety.EntryKind.FILE
        else -> ArchiveSafety.EntryKind.FILE
    }

    private fun open(input: InputStream, password: String?): Archive = try {
        if (password.isNullOrEmpty()) Archive(input) else Archive(input, password)
    } catch (error: Exception) {
        throw ArchiveException(
            when {
                !password.isNullOrEmpty() -> ArchiveProblem.WRONG_PASSWORD
                ArchivePassword.looksEncrypted(error) -> ArchiveProblem.NEEDS_PASSWORD
                else -> ArchiveProblem.DAMAGED_ZIP
            },
            cause = error,
        )
    }

    private fun withPartial(
        refused: ArchiveException,
        extracted: List<String>,
        skipped: List<String>,
        failed: Map<String, String>,
    ): ArchiveException = if (refused.partial != null) {
        refused
    } else {
        ArchiveException(
            problem = refused.problem,
            limit = refused.limit,
            cause = refused,
            partial = ZipExtractReport(
                extracted = extracted.toList(),
                skipped = skipped.toList(),
                failed = failed.toMap(),
            ),
        )
    }

    /**
     * How many bytes have been read so far.
     *
     * The core has one of these, but it is internal to that module: an extra answers to the
     * core's rules without reaching inside it, so this is its own three lines rather than a
     * widened door.
     */
    private class Counting(private val inner: InputStream) : InputStream() {
        var count: Long = 0L
            private set

        override fun read(): Int = inner.read().also { if (it >= 0) count++ }

        override fun read(bytes: ByteArray, offset: Int, length: Int): Int =
            inner.read(bytes, offset, length).also { if (it > 0) count += it }

        override fun close() = inner.close()
    }

    private fun isBomb(out: Long, packed: Long): Boolean {
        if (out < limits.ratioFloorBytes) return false
        if (packed <= 0) return true
        return out > packed * limits.maxCompressionRatio
    }
}
