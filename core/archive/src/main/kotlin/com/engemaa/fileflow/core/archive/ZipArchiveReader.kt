package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.charset.Charset
import java.nio.charset.StandardCharsets
import java.util.zip.ZipInputStream

/**
 * Lists what is inside a ZIP without extracting anything.
 *
 * An entry that tries to escape the folder it would be written into is not dropped here
 * and not passed on: the listing fails with [ArchiveProblem.UNSAFE_ENTRY], so a screen that
 * lists before it extracts refuses the archive before a single byte is written. That is
 * what makes "nothing was extracted" true rather than nearly true. An entry whose name is
 * merely useless - empty, or too long for a file system - is still dropped quietly.
 */
class ZipArchiveReader(private val limits: ArchiveLimits = ArchiveLimits()) {

    fun list(
        input: InputStream,
        /** The character set the entry names are read in; see [ArchiveCharset]. */
        charset: Charset = StandardCharsets.UTF_8,
    ): List<ZipEntryInfo> {
        val entries = mutableListOf<ZipEntryInfo>()
        ZipInputStream(BufferedInputStream(input), charset).use { zip ->
            var seen = 0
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
                zip.closeEntry()
                if (path == null) continue
                entries += ZipEntryInfo(
                    path = path,
                    isDirectory = entry.isDirectory,
                    size = entry.size,
                    compressedSize = entry.compressedSize,
                    lastModified = entry.time,
                )
            }
        }
        return entries
    }
}
