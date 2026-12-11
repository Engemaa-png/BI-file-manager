package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Lists what is inside a ZIP without extracting anything. Unsafe entry paths
 * are dropped here so nothing downstream ever sees them.
 */
class ZipArchiveReader(private val limits: ArchiveLimits = ArchiveLimits()) {

    fun list(input: InputStream): List<ZipEntryInfo> {
        val entries = mutableListOf<ZipEntryInfo>()
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var seen = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                seen++
                if (seen > limits.maxEntries) {
                    throw ArchiveException("This archive has more than " + limits.maxEntries + " entries.")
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
