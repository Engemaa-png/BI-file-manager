package com.engemaa.fileflow.core.archive

import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream

/**
 * Writes a plain tar from the same [ZipSource]s the other two creators take.
 *
 * tar is the oldest of the three and the only one that is not compressed at all: it packs
 * files end to end and stops there. He asked for it because it is what a great many tools
 * read, and because `tar` is what a folder of files is usually handed over as on anything
 * that is not Windows.
 *
 * The format needs the size of an entry before its first byte, which a stream does not know.
 * A source that can say how big it is says so; one that cannot is copied to a temporary file
 * first, so the size is measured rather than guessed. Nothing is ever written with a size
 * that was made up, because a tar whose header lies about a length is unreadable from that
 * entry on.
 */
class TarCreator {

    fun create(
        output: OutputStream,
        sources: List<ZipSource>,
        onProgress: (String) -> Unit = {},
    ): List<String> {
        val written = mutableListOf<String>()
        // The buffered stream is kept so the last bytes reach the caller: tar's trailer is
        // written at finish, and a buffer that is never flushed is a truncated archive.
        val buffered = BufferedOutputStream(output)
        val tar = TarArchiveOutputStream(buffered)
        // Names and sizes that do not fit the original 1979 header are written the way the
        // format's later revisions describe, rather than being cut short or refused.
        tar.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
        tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX)
        try {
            for (source in sources) {
                val path = ArchivePaths.sanitizeOrNull(source.path) ?: continue
                val spooled = if (source.size == null) spool(source) else null
                try {
                    val size = source.size ?: spooled!!.length()
                    val entry = TarArchiveEntry(path).apply { this.size = size }
                    tar.putArchiveEntry(entry)
                    source.open().use { input ->
                        input.copyTo(tar, BUFFER_SIZE)
                    }
                    tar.closeArchiveEntry()
                } finally {
                    spooled?.delete()
                }
                written += path
                onProgress(path)
            }
        } finally {
            // The trailer is two empty blocks; without them the archive is truncated.
            tar.finish()
            tar.flush()
            buffered.flush()
        }
        return written
    }

    /** Copies a source whose size is not known to a temporary file, so it can be measured. */
    private fun spool(source: ZipSource): File {
        val copy = try {
            File.createTempFile("catfe-", ".tar-entry")
        } catch (error: Exception) {
            throw ArchiveException(ArchiveProblem.NO_ROOM_TO_BUILD, cause = error)
        }
        try {
            copy.outputStream().use { output ->
                source.open().use { input -> input.copyTo(output, BUFFER_SIZE) }
            }
        } catch (error: Exception) {
            copy.delete()
            throw error
        }
        return copy
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
