package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import com.engemaa.fileflow.app.read

/**
 * Extracts entries from a ZIP into a [ZipSink].
 *
 * Safety rules, in the order they are applied:
 * - an entry path that would escape the destination is skipped, never written
 * - extraction stops with an [ArchiveException] if the archive holds more
 *   entries, a bigger single entry or more total data than [limits] allow
 * - one bad entry does not abort the rest: it lands in the failed map
 */
class ZipExtractor(private val limits: ArchiveLimits = ArchiveLimits()) {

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

        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException("This archive has more than " + limits.maxEntries + " entries.")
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
                                    throw ArchiveException("An entry in this archive is too large.")
                                }
                                if (totalBytes > limits.maxTotalUncompressedBytes) {
                                    throw ArchiveException("This archive expands beyond the size limit.")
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
                zip.closeEntry()
            }
        }

        return ZipExtractReport(extracted = extracted, skipped = skipped, failed = failed)
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
