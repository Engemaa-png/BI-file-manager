package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import com.engemaa.fileflow.app.read

/**
 * Reads a 7z archive: what is inside it, and how to get it out.
 *
 * 7z is not a streaming format. Its index sits at the end of the file and its
 * blocks are solid, so the reader has to be able to seek. Everything this app
 * opens comes from a provider that hands over a stream, so the archive is
 * copied to a temporary file first and that copy is deleted when the work is
 * done. A 7z archive therefore costs its own size in free space while it is
 * being opened, which is worth saying out loud in the failure message when the
 * copy cannot be made.
 *
 * The safety rules are the same ones the ZIP path applies: an entry path that
 * would escape the destination is skipped, an archive that holds more entries,
 * a bigger single entry or more total data than [limits] allow is refused, and
 * one bad entry does not stop the rest.
 */
class SevenZArchiveReader(
    private val limits: ArchiveLimits = ArchiveLimits(),
    /** The password to open a protected archive with, or null to open it plain. */
    private val password: String? = null,
) {

    /** Lists the entries, using the temporary copy that [withCopy] makes. */
    fun list(input: InputStream): List<ZipEntryInfo> = withCopy(input) { archive ->
        val entries = mutableListOf<ZipEntryInfo>()
        open(archive).use { sevenZ ->
            var seen = 0
            while (true) {
                val entry = sevenZ.nextEntry ?: break
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException(
                        "This archive has more than " + limits.maxEntries + " entries.",
                    )
                }
                val path = ArchivePaths.sanitizeOrNull(entry.name) ?: continue
                entries += ZipEntryInfo(
                    path = path,
                    isDirectory = entry.isDirectory,
                    size = entry.size,
                    // A 7z archive packs several entries into one compressed
                    // block, so there is no per-entry compressed size to report.
                    // Zero here means "not known", which is the honest answer.
                    compressedSize = 0L,
                    // Not every 7z entry carries a timestamp, and asking for one
                    // that is not there throws rather than returning null.
                    lastModified = if (entry.hasLastModifiedDate) {
                        entry.lastModifiedDate.time
                    } else {
                        0L
                    },
                )
            }
        }
        entries
    }

    private fun open(archive: File): SevenZFile =
        try {
            SevenZFile.builder()
                .setFile(archive)
                .apply { if (password != null) setPassword(password.toCharArray()) }
                .get()
        } catch (error: Exception) {
            // A password that was given and did not work is a different thing from a file
            // that cannot be read at all, and saying "damaged" for it would send him looking
            // for the wrong problem.
            throw ArchiveException(
                when {
                    password != null -> ArchivePassword.WRONG
                    ArchivePassword.looksEncrypted(error) -> ArchivePassword.NEEDS
                    else -> "This 7z archive cannot be opened. It may be damaged."
                },
                error,
            )
        }

    /** Copies [input] to a temporary file, hands it over, and always deletes it. */
    private fun <T> withCopy(input: InputStream, block: (File) -> T): T {
        val copy = try {
            File.createTempFile("catfe-", ".7z")
        } catch (error: Exception) {
            throw ArchiveException("There is no room to open this archive.", error)
        }
        return try {
            copy.outputStream().use { output ->
                BufferedInputStream(input).copyTo(output)
            }
            block(copy)
        } finally {
            copy.delete()
        }
    }
}

/** Extracts entries from a 7z archive into a [ZipSink]. */
class SevenZExtractor(
    private val limits: ArchiveLimits = ArchiveLimits(),
    /** The password to open a protected archive with, or null to open it plain. */
    private val password: String? = null,
) {

    fun extract(
        input: InputStream,
        sink: ZipSink,
        selection: Set<String>? = null,
        onProgress: (String) -> Unit = {},
    ): ZipExtractReport {
        val copy = try {
            File.createTempFile("catfe-", ".7z")
        } catch (error: Exception) {
            throw ArchiveException("There is no room to open this archive.", error)
        }
        return try {
            copy.outputStream().use { output ->
                BufferedInputStream(input).copyTo(output)
            }
            extractFrom(copy, sink, selection, onProgress)
        } finally {
            copy.delete()
        }
    }

    private fun extractFrom(
        archive: File,
        sink: ZipSink,
        selection: Set<String>?,
        onProgress: (String) -> Unit,
    ): ZipExtractReport {
        val extracted = mutableListOf<String>()
        val skipped = mutableListOf<String>()
        val failed = LinkedHashMap<String, String>()
        var totalBytes = 0L
        var seen = 0

        val sevenZ = try {
            SevenZFile.builder()
                .setFile(archive)
                .apply { if (password != null) setPassword(password.toCharArray()) }
                .get()
        } catch (error: Exception) {
            throw ArchiveException(
                when {
                    password != null -> ArchivePassword.WRONG
                    ArchivePassword.looksEncrypted(error) -> ArchivePassword.NEEDS
                    else -> "This 7z archive cannot be opened. It may be damaged."
                },
                error,
            )
        }

        sevenZ.use { open ->
            while (true) {
                val entry = open.nextEntry ?: break
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException(
                        "This archive has more than " + limits.maxEntries + " entries.",
                    )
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
                                val read = open.read(buffer)
                                if (read < 0) break
                                entryBytes += read
                                totalBytes += read
                                if (entryBytes > limits.maxEntryBytes) {
                                    throw ArchiveException("An entry in this archive is too large.")
                                }
                                if (totalBytes > limits.maxTotalUncompressedBytes) {
                                    throw ArchiveException(
                                        "This archive expands beyond the size limit.",
                                    )
                                }
                                output.write(buffer, 0, read)
                            }
                            output.flush()
                        }
                    }
                    extracted += path
                    onProgress(path)
                } catch (tooBig: ArchiveException) {
                    throw tooBig
                } catch (error: Exception) {
                    failed[path] = error.message ?: "could not extract"
                }
            }
        }

        return ZipExtractReport(extracted = extracted, skipped = skipped, failed = failed)
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
