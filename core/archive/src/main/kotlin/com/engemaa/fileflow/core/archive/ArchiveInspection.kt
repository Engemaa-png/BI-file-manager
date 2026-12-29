package com.engemaa.fileflow.core.archive

import java.io.InputStream
import java.util.zip.CRC32

/**
 * What can be said about an archive without taking anything out of it.
 *
 * He asked for a look inside before committing to an extraction: how many files and folders,
 * how much it holds, how much it really holds once opened, and what is worth warning about.
 * All of it comes from the listing, so nothing is written and nothing has to be unpacked to
 * answer it.
 */
data class ArchiveInspection(
    val entries: List<ZipEntryInfo>,
    /** The size of the archive file itself. */
    val packedBytes: Long,
    /** What the entries add up to once opened. */
    val unpackedBytes: Long,
    val warnings: List<ArchiveWarning>,
) {

    val files: Int get() = entries.count { !it.isDirectory }

    val folders: Int get() = entries.count { it.isDirectory }

    /**
     * How many times over the archive grows when it is opened, or zero when there is
     * nothing to compare it with.
     *
     * This is the same number the bomb rule judges, shown as a number rather than as a
     * refusal: a folder of text really does grow several times over, and seeing it is how
     * somebody learns what their own archive does.
     */
    val ratio: Double
        get() = if (packedBytes <= 0L || unpackedBytes <= 0L) {
            0.0
        } else {
            unpackedBytes.toDouble() / packedBytes.toDouble()
        }
}

object ArchiveInspector {

    /**
     * What the listing adds up to, with the warnings that do not stop an extraction.
     *
     * A folder entry is counted as nothing towards the unpacked size: some archives carry
     * one for every directory and some carry none, and counting them would make two
     * archives of the same files disagree.
     */
    fun inspect(entries: List<ZipEntryInfo>, packedBytes: Long): ArchiveInspection =
        ArchiveInspection(
            entries = entries,
            packedBytes = packedBytes,
            unpackedBytes = entries.filterNot { it.isDirectory }.sumOf { it.size.coerceAtLeast(0L) },
            warnings = ArchiveSafety.warningsFor(entries),
        )

    /**
     * The CRC-32 of the archive's own bytes.
     *
     * Read straight through the stream, so it says something about the file he has without
     * anything being unpacked. The per-entry checksums inside a ZIP would mean opening each
     * entry, which is the extraction he has not asked for yet.
     */
    fun crc32Of(input: InputStream): Long {
        val crc = CRC32()
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            crc.update(buffer, 0, read)
        }
        return crc.value
    }

    /** The SHA-256 of the archive's own bytes, as lowercase hex. */
    fun sha256Of(input: InputStream): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { byte ->
            "%02x".format(byte.toInt() and 0xFF)
        }
    }

    private const val BUFFER_SIZE = 64 * 1024
}
