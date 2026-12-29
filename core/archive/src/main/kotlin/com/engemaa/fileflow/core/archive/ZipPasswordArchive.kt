package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import net.lingala.zip4j.io.inputstream.ZipInputStream
import net.lingala.zip4j.exception.ZipException

/**
 * A ZIP that is protected, read with a password.
 *
 * The archive library the rest of the app uses has no password support for ZIP at all, so
 * this goes through zip4j instead: one small library, Apache licensed, that reads both kinds
 * of encrypted ZIP entry - the old ZipCrypto one and the newer AES one. It streams, so a
 * protected ZIP does not have to be copied anywhere first, and the same safety rules apply
 * as everywhere else: an entry path that would escape the destination is skipped, and one
 * bad entry does not stop the rest.
 */
class ZipPasswordArchive(
    private val limits: ArchiveLimits = ArchiveLimits(),
    private val password: String? = null,
    /** The character set the entry names are read in; see [ArchiveCharset]. */
    private val charset: Charset = StandardCharsets.UTF_8,
) {

    /** What is inside, without taking anything out. */
    fun list(input: InputStream): List<ZipEntryInfo> {
        val entries = mutableListOf<ZipEntryInfo>()
        open(input).use { zip ->
            var seen = 0
            while (true) {
                val header = try {
                    zip.nextEntry ?: break
                } catch (error: Exception) {
                    throw said(error)
                }
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException(ArchiveProblem.TOO_MANY_ENTRIES, limits.maxEntries.toLong())
                }
                if (ArchivePaths.isDangerous(header.fileName)) {
                    throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
                }
                val path = ArchivePaths.sanitizeOrNull(header.fileName) ?: continue
                entries += ZipEntryInfo(
                    path = path,
                    isDirectory = header.isDirectory,
                    size = header.uncompressedSize,
                    compressedSize = header.compressedSize,
                    // The header's own time type is the library's, not a millisecond count;
                    // the list only needs a date when there is one, so this says "not known"
                    // rather than guessing a conversion.
                    lastModified = 0L,
                )
            }
        }
        return entries
    }

    /** Takes the entries out into [sink], one at a time. */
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
        open(counted).use { zip ->
            while (true) {
                val header = try {
                    zip.nextEntry ?: break
                } catch (error: Exception) {
                    throw said(error)
                }
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException(ArchiveProblem.TOO_MANY_ENTRIES, limits.maxEntries.toLong())
                }
                if (ArchivePaths.isDangerous(header.fileName)) {
                    throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
                }
                val path = ArchivePaths.sanitizeOrNull(header.fileName)
                if (path == null) {
                    skipped += header.fileName
                    continue
                }
                val wanted = selection == null ||
                    selection.contains(path) ||
                    (header.isDirectory && ArchivePaths.isSelectedFolder(path, selection))
                if (!wanted) continue
                onProgress(path)
                try {
                    if (header.isDirectory) {
                        sink.createDirectory(path)
                        sink.commitEntry(path)
                        extracted += path
                        continue
                    }
                    sink.openEntry(path).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            totalBytes += read
                            if (totalBytes > limits.maxTotalUncompressedBytes) {
                                throw ArchiveException(
                                    ArchiveProblem.TOO_MUCH_UNCOMPRESSED,
                                    limits.maxTotalUncompressedBytes,
                                )
                            }
                            if (isBomb(totalBytes, counted.count)) {
                                throw ArchiveException(ArchiveProblem.BOMB)
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                    sink.commitEntry(path)
                    extracted += path
                } catch (error: ArchiveException) {
                    // A refused archive takes the half-written entry with it.
                    sink.discardEntry(path)
                    throw error
                } catch (error: Exception) {
                    // One entry that will not come out does not stop the rest, which is the
                    // rule everywhere else in the app.
                    sink.discardEntry(path)
                    failed[path] = error.message.orEmpty()
                }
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

    private fun open(input: InputStream): ZipInputStream = try {
        ZipInputStream(BufferedInputStream(input), password?.toCharArray(), charset)
    } catch (error: Exception) {
        throw said(error)
    }

    /** The library's own failures, said the way the rest of the app says them. */
    private fun said(error: Exception): ArchiveException = ArchiveException(
        when {
            password == null -> ArchiveProblem.NEEDS_PASSWORD
            isWrongPassword(error) -> ArchiveProblem.WRONG_PASSWORD
            else -> ArchiveProblem.DAMAGED_ZIP
        },
        cause = error,
    )

    private fun isWrongPassword(error: Exception): Boolean {
        val text = (error.message.orEmpty() + " " + (error.cause?.message.orEmpty())).lowercase()
        return "password" in text || "encrypt" in text || error is ZipException
    }

    private companion object {
        const val DEFAULT_BUFFER = 8 * 1024
    }
}
