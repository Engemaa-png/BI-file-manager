package com.engemaa.fileflow.core.archive

import java.io.InputStream
import java.io.OutputStream

/** One entry inside an archive, after its path has been checked. */
data class ZipEntryInfo(
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val compressedSize: Long,
    val lastModified: Long,
)

/**
 * Guards against archive bombs and runaway extraction. The defaults are
 * generous enough for real work and small enough that a crafted file cannot
 * fill the device.
 */
data class ArchiveLimits(
    val maxEntries: Int = 20_000,
    val maxEntryBytes: Long = 1L * 1024 * 1024 * 1024,
    val maxTotalUncompressedBytes: Long = 2L * 1024 * 1024 * 1024,
    val maxPathLength: Int = 1024,
)

class ArchiveException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Where extracted entries are written. Kept free of Android so it is testable. */
interface ZipSink {
    fun createDirectory(path: String)

    /** Returns a stream for [path]; the caller closes it. Parents must exist. */
    fun openEntry(path: String): OutputStream
}

/** One thing to put into a new archive. */
interface ZipSource {
    val path: String

    fun open(): InputStream
}

data class ZipExtractReport(
    val extracted: List<String>,
    val skipped: List<String>,
    val failed: Map<String, String>,
) {
    val isFullSuccess: Boolean
        get() = failed.isEmpty() && extracted.isNotEmpty()

    fun summary(): String {
        if (extracted.isEmpty() && failed.isEmpty()) return "Nothing to extract"
        if (failed.isEmpty()) return "${extracted.size} extracted"
        return "${extracted.size} extracted, ${failed.size} failed"
    }
}
