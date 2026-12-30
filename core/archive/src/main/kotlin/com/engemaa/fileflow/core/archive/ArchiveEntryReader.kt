package com.engemaa.fileflow.core.archive

import java.io.BufferedInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream

/**
 * One file out of an archive, without taking the rest of it out.
 *
 * He asked for this in his own words: an archive should be a place he can use, not only look
 * at, so tapping a file inside it opens that file. Nothing is written to his folders for it:
 * the entry is read straight out of the archive into memory, up to [maxBytes], which is the
 * same cap a preview already uses for a file on the disk.
 *
 * The safety rules are the ones every other read applies, and they are applied here too: a
 * path that escapes the folder is refused before a byte is read, and an entry that is a link
 * rather than a file is refused rather than followed.
 */
object ArchiveEntryReader {

    /** What came out, or why it did not. */
    data class Read(
        val path: String,
        val bytes: ByteArray,
        /** True when the entry was bigger than the cap and only its beginning is here. */
        val partial: Boolean,
    )

    fun read(
        input: InputStream,
        path: String,
        type: ArchiveType?,
        maxBytes: Int,
    ): Read = when (type) {
        ArchiveType.SEVEN_Z -> readSevenZ(input, path, maxBytes)
        ArchiveType.TAR -> readTar(input, path, maxBytes)
        else -> readZip(input, path, maxBytes)
    }

    private fun readZip(input: InputStream, path: String, maxBytes: Int): Read {
        if (ArchivePaths.isDangerous(path)) throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val safe = ArchivePaths.sanitizeOrNull(entry.name) ?: continue
                if (safe != path) continue
                if (entry.isDirectory) throw ArchiveException(ArchiveProblem.ENTRY_UNWRITABLE)
                val (bytes, partial) = readCapped(zip, maxBytes)
                return Read(path, bytes, partial)
            }
        }
        throw ArchiveException(ArchiveProblem.ENTRY_UNWRITABLE)
    }

    private fun readTar(input: InputStream, path: String, maxBytes: Int): Read {
        if (ArchivePaths.isDangerous(path)) throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
        TarArchiveInputStream(BufferedInputStream(input)).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                val safe = ArchivePaths.sanitizeOrNull(entry.name) ?: continue
                if (safe != path) continue
                if (entry.isDirectory) throw ArchiveException(ArchiveProblem.ENTRY_UNWRITABLE)
                if (entry.isSymbolicLink || entry.isLink) {
                    throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY_TYPE)
                }
                val (bytes, partial) = readCapped(tar, maxBytes)
                return Read(path, bytes, partial)
            }
        }
        throw ArchiveException(ArchiveProblem.ENTRY_UNWRITABLE)
    }

    /**
     * 7z cannot be read from a stream, so it is copied to a temporary file first.
     *
     * The copy costs the archive's own size in free space while the file is being opened,
     * which is the same trade the reader already makes, and it is deleted either way.
     */
    private fun readSevenZ(input: InputStream, path: String, maxBytes: Int): Read {
        if (ArchivePaths.isDangerous(path)) throw ArchiveException(ArchiveProblem.UNSAFE_ENTRY)
        val copy = try {
            File.createTempFile("catfe-", ".7z")
        } catch (error: Exception) {
            throw ArchiveException(ArchiveProblem.NO_ROOM_TO_OPEN, cause = error)
        }
        try {
            copy.outputStream().use { output -> BufferedInputStream(input).copyTo(output) }
            SevenZFile.builder().setFile(copy).get().use { sevenZ ->
                while (true) {
                    val entry = sevenZ.nextEntry ?: break
                    val safe = ArchivePaths.sanitizeOrNull(entry.name) ?: continue
                    if (safe != path) continue
                    if (entry.isDirectory) throw ArchiveException(ArchiveProblem.ENTRY_UNWRITABLE)
                    val (bytes, partial) = readCappedSevenZ(sevenZ, maxBytes)
                    return Read(path, bytes, partial)
                }
            }
            throw ArchiveException(ArchiveProblem.ENTRY_UNWRITABLE)
        } catch (refused: ArchiveException) {
            throw refused
        } catch (error: Exception) {
            throw ArchiveException(ArchiveProblem.DAMAGED_SEVEN_Z, cause = error)
        } finally {
            copy.delete()
        }
    }

    /** The same reading, for the 7z reader, which is not an InputStream but reads like one. */
    private fun readCappedSevenZ(
        sevenZ: SevenZFile,
        maxBytes: Int,
    ): Pair<ByteArray, Boolean> {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        var partial = false
        while (true) {
            val read = sevenZ.read(chunk)
            if (read < 0) break
            if (buffer.size() + read > maxBytes) {
                buffer.write(chunk, 0, maxBytes - buffer.size())
                partial = true
                break
            }
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray() to partial
    }

    /** Up to [maxBytes] of the stream, and whether there was more. */
    private fun readCapped(input: InputStream, maxBytes: Int): Pair<ByteArray, Boolean> {
        val buffer = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        var partial = false
        while (true) {
            val read = input.read(chunk)
            if (read < 0) break
            if (buffer.size() + read > maxBytes) {
                buffer.write(chunk, 0, maxBytes - buffer.size())
                partial = true
                break
            }
            buffer.write(chunk, 0, read)
        }
        return buffer.toByteArray() to partial
    }
}
