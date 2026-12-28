package com.engemaa.fileflow.core.archive

import java.io.File
import java.io.OutputStream
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZMethod
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile

/**
 * Writes a 7z archive from the same [ZipSource]s the ZIP creator takes.
 *
 * 7z cannot be written to a plain stream: it keeps its index at the end and seeks
 * back to fill it in, so the archive is built in a temporary file and copied to
 * the caller's stream at the end. That costs the archive's size in free space
 * while it is being made, which is the same trade the reader makes.
 */
class SevenZCreator {

    fun create(
        output: OutputStream,
        sources: List<ZipSource>,
        /** The password the archive is written with, or null for a plain one. */
        password: String? = null,
        /** How hard each entry is packed. */
        level: CompressionLevel = CompressionLevel.NORMAL,
        /** Leave pictures, video and other already-packed things as they are. */
        storeAlreadyCompressed: Boolean = false,
        onProgress: (String) -> Unit = {},
    ): List<String> {
        val written = mutableListOf<String>()
        val temp = try {
            File.createTempFile("catfe-", ".7z")
        } catch (error: Exception) {
            throw ArchiveException(ArchiveProblem.NO_ROOM_TO_BUILD, cause = error)
        }
        try {
            // A password makes the archive's contents AES-256 encrypted; without one
            // nothing about the file changes.
            val archive = if (password.isNullOrEmpty()) {
                SevenZOutputFile(temp)
            } else {
                SevenZOutputFile(temp, password.toCharArray())
            }
            archive.use { sevenZ ->
                // 7z has no levels to ask for beyond which coder is used, so Store means the
                // copy coder and the three after it mean LZMA2, which is what 7-Zip itself does.
                sevenZ.setContentCompression(
                    if (level == CompressionLevel.STORE) SevenZMethod.COPY else SevenZMethod.LZMA2,
                )
                for (source in sources) {
                    val path = ArchivePaths.sanitizeOrNull(source.path) ?: continue
                    val entry = SevenZArchiveEntry()
                    entry.name = path
                    if (storeAlreadyCompressed && ArchiveRules.isAlreadyCompressed(path)) {
                        entry.setContentMethods(
                            org.apache.commons.compress.archivers.sevenz.SevenZMethodConfiguration(
                                SevenZMethod.COPY,
                            ),
                        )
                    }
                    sevenZ.putArchiveEntry(entry)
                    source.open().use { input ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            sevenZ.write(buffer, 0, read)
                        }
                    }
                    sevenZ.closeArchiveEntry()
                    written += path
                    onProgress(path)
                }
            }
            temp.inputStream().use { input -> input.copyTo(output, BUFFER_SIZE) }
        } finally {
            temp.delete()
        }
        return written
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
