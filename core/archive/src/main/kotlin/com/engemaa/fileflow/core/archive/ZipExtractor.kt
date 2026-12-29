package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

/**
 * Extracts entries from a ZIP into a [ZipSink].
 *
 * Safety rules, in the order they are applied:
 * - an entry that tries to escape the destination cancels the whole extraction, because a
 *   file that does that is not a file to take part of: it is named dangerous and nothing
 *   is written
 * - an entry whose name is merely useless (empty, too long for a file system) is dropped
 *   quietly and the rest carries on
 * - extraction stops with an [ArchiveException] if the archive holds more entries, a
 *   bigger single entry or more total data than [limits] allow, or if its contents grow
 *   past [ArchiveLimits.maxCompressionRatio] of its own bytes, which is the bomb case
 * - one bad entry does not abort the rest: it lands in the failed map
 */
class ZipExtractor(private val limits: ArchiveLimits = ArchiveLimits()) {

    fun extract(
        input: InputStream,
        sink: ZipSink,
        selection: Set<String>? = null,
        onProgress: (String) -> Unit = {},
        /**
         * The character set the entry names are read in.
         *
         * An archive made before the UTF-8 flag existed says nothing about its names, and
         * taking them as UTF-8 turns them into rubbish. This is the answer to that, and
         * UTF-8 stays the default because it is what a modern archive says it is.
         */
        charset: Charset = StandardCharsets.UTF_8,
    ): ZipExtractReport {
        val extracted = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        val failed = LinkedHashMap<String, String>()
        var totalBytes = 0L
        var seen = 0

        val counted = CountingInputStream(BufferedInputStream(input))
        try {
        ZipInputStream(counted, charset).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException(ArchiveProblem.TOO_MANY_ENTRIES, limits.maxEntries.toLong())
                }

                if (ArchivePaths.isDangerous(entry.name)) {
                    throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
                }
                val path = ArchivePaths.sanitizeOrNull(entry.name)
                if (path == null) {
                    skipped += entry.name
                    zip.closeEntry()
                    continue
                }

                val wanted = selection == null ||
                    selection.contains(path) ||
                    (entry.isDirectory && ArchivePaths.isSelectedFolder(path, selection))
                if (!wanted) {
                    zip.closeEntry()
                    continue
                }

                try {
                    if (entry.isDirectory) {
                        sink.createDirectory(path)
                    } else {
                        sink.openEntry(path).use { output ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            var entryBytes = 0L
                            while (true) {
                                val read = zip.read(buffer)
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
                } catch (tooBig: ArchiveException) {
                    // The entry was being written when the archive was refused, so its
                    // half-written temporary copy goes with it.
                    sink.discardEntry(path)
                    throw tooBig
                } catch (error: Exception) {
                    sink.discardEntry(path)
                    failed[path] = error.message ?: "could not extract"
                }
                zip.closeEntry()
            }
        }
        } catch (refused: ArchiveException) {
            throw withPartial(refused, extracted, skipped, failed)
        }

        return ZipExtractReport(extracted = extracted, skipped = skipped, failed = failed)
    }

    /** Whether [out] bytes from [in] bytes of archive is past what a real archive does. */
    /**
     * The refusal, carrying what had already happened when it was reached.
     *
     * The screen has to be able to say "these landed and the rest was never attempted",
     * which is a different sentence from "nothing was extracted", so the partial report
     * travels with the refusal instead of being thrown away with it.
     */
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
