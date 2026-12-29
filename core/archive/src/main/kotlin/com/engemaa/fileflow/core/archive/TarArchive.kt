package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.InputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream

/**
 * Lists what is inside a plain tar without extracting anything.
 *
 * The rules are the ones the ZIP and 7z readers apply, and they matter more here: tar is
 * the one of the three that can hold a link as an entry in its own right, and a link is the
 * quiet way out of the folder being extracted into. A link is refused with
 * [ArchiveProblem.UNSAFE_ENTRY_TYPE], and a name that escapes the target with
 * [ArchiveProblem.UNSAFE_ENTRY], both before anything is written.
 *
 * tar has no compression of its own, so a "compressed" tar is really a .gz or .xz holding
 * one. Those are not opened here: the app says it cannot read them rather than pretending
 * an empty archive was read.
 */
class TarArchiveReader(private val limits: ArchiveLimits = ArchiveLimits()) {

    fun list(input: InputStream): List<ZipEntryInfo> {
        val entries = mutableListOf<ZipEntryInfo>()
        TarArchiveInputStream(BufferedInputStream(input)).use { tar ->
            var seen = 0
            while (true) {
                val entry = tar.nextEntry ?: break
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException(ArchiveProblem.TOO_MANY_ENTRIES, limits.maxEntries.toLong())
                }
                if (ArchivePaths.isDangerous(entry.name)) {
                    throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
                }
                ArchiveSafety.refusalFor(kindOf(entry))?.let { refusal ->
                    throw ArchiveException(refusal)
                }
                val path = ArchivePaths.sanitizeOrNull(entry.name) ?: continue
                entries += ZipEntryInfo(
                    path = path,
                    isDirectory = entry.isDirectory,
                    size = entry.size,
                    // tar does not compress, so what it holds is what it is.
                    compressedSize = entry.size,
                    lastModified = entry.lastModifiedDate?.time ?: 0L,
                )
            }
        }
        return entries
    }

    /** What an entry is, in the terms the safety rule speaks. */
    internal fun kindOf(entry: TarArchiveEntry): ArchiveSafety.EntryKind = when {
        entry.isDirectory -> ArchiveSafety.EntryKind.DIRECTORY
        entry.isSymbolicLink || entry.isLink -> ArchiveSafety.EntryKind.LINK
        entry.isCharacterDevice || entry.isBlockDevice -> ArchiveSafety.EntryKind.DEVICE
        entry.isFIFO -> ArchiveSafety.EntryKind.SPECIAL
        else -> ArchiveSafety.EntryKind.FILE
    }
}

/** Extracts entries from a plain tar into a [ZipSink]. */
class TarExtractor(private val limits: ArchiveLimits = ArchiveLimits()) {

    fun extract(
        input: InputStream,
        sink: ZipSink,
        selection: Set<String>? = null,
        onProgress: (String) -> Unit = {},
    ): ZipExtractReport {
        val extracted = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        val failed = LinkedHashMap<String, String>()
        var totalBytes = 0L
        var seen = 0

        val counted = CountingInputStream(BufferedInputStream(input))
        try {
            TarArchiveInputStream(counted).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    seen++
                    if (seen > limits.maxEntries) {
                        throw ArchiveException(ArchiveProblem.TOO_MANY_ENTRIES, limits.maxEntries.toLong())
                    }
                    if (ArchivePaths.isDangerous(entry.name)) {
                        throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
                    }
                    ArchiveSafety.refusalFor(kindOf(entry))?.let { refusal ->
                        throw ArchiveException(refusal)
                    }
                    val path = ArchivePaths.sanitizeOrNull(entry.name)
                    if (path == null) {
                        skipped += entry.name
                        continue
                    }
                    val wanted = selection == null ||
                        selection.contains(path) ||
                        (entry.isDirectory && ArchivePaths.isSelectedFolder(path, selection))
                    if (!wanted) continue

                    try {
                        if (entry.isDirectory) {
                            sink.createDirectory(path)
                        } else {
                            sink.openEntry(path).use { output ->
                                val buffer = ByteArray(BUFFER_SIZE)
                                var entryBytes = 0L
                                while (true) {
                                    val read = tar.read(buffer)
                                    if (read < 0) break
                                    entryBytes += read
                                    totalBytes += read
                                    if (entryBytes > limits.maxEntryBytes) {
                                        throw ArchiveException(ArchiveProblem.ENTRY_TOO_LARGE)
                                    }
                                    if (totalBytes > limits.maxTotalUncompressedBytes) {
                                        throw ArchiveException(ArchiveProblem.EXPANDS_TOO_FAR)
                                    }
                                    if (isBomb(totalBytes, counted.count)) {
                                        throw ArchiveException(ArchiveProblem.BOMB)
                                    }
                                    output.write(buffer, 0, read)
                                }
                                output.flush()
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

    private fun kindOf(entry: TarArchiveEntry): ArchiveSafety.EntryKind = when {
        entry.isDirectory -> ArchiveSafety.EntryKind.DIRECTORY
        entry.isSymbolicLink || entry.isLink -> ArchiveSafety.EntryKind.LINK
        entry.isCharacterDevice || entry.isBlockDevice -> ArchiveSafety.EntryKind.DEVICE
        entry.isFIFO -> ArchiveSafety.EntryKind.SPECIAL
        else -> ArchiveSafety.EntryKind.FILE
    }

    /** The refusal, carrying what had already happened when it was reached. */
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

    private fun isBomb(out: Long, packed: Long): Boolean {
        if (out < limits.ratioFloorBytes) return false
        if (packed <= 0) return true
        return out > packed * limits.maxCompressionRatio
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
