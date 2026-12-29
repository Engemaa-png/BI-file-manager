package com.engemaa.fileflow.core.archive

import java.io.BufferedOutputStream
import java.io.File
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod

/**
 * Writes a ZIP from a list of [ZipSource]s. Each entry is streamed, so a large
 * file is never read into memory, and every entry path is checked before it
 * goes in.
 */
class ZipCreator {

    fun create(
        output: OutputStream,
        sources: List<ZipSource>,
        /**
         * The password the archive is written with, or null for a plain one.
         *
         * He asked for this: a ZIP he can send with a password on it. It is AES-256,
         * the same kind the reader already opens, rather than the old ZipCrypto that
         * can be broken; a plain archive still goes through the platform's own writer,
         * because nothing about it changed.
         */
        password: String? = null,
        /** How hard each entry is packed. */
        level: CompressionLevel = CompressionLevel.NORMAL,
        /** Leave pictures, video and other already-packed things as they are. */
        storeAlreadyCompressed: Boolean = false,
        onProgress: (String) -> Unit = {},
    ): List<String> {
        if (!password.isNullOrEmpty()) {
            return createEncrypted(output, sources, password, level, storeAlreadyCompressed, onProgress)
        }
        val written = mutableListOf<String>()
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            for (source in sources) {
                val path = ArchivePaths.sanitizeOrNull(source.path) ?: continue
                // Set per entry, before it is opened: an entry that is already compressed is
                // written at level 0, which is deflate saying "store these bytes".
                zip.setLevel(if (storedAsIs(path, level, storeAlreadyCompressed)) 0 else level.deflaterLevel)
                zip.putNextEntry(ZipEntry(path))
                source.open().use { input ->
                    input.copyTo(zip, BUFFER_SIZE)
                }
                zip.closeEntry()
                written += path
                onProgress(path)
            }
        }
        return written
    }

    /**
     * Writes a ZIP as numbered volumes, ending each one between two entries.
     *
     * A ZIP cannot be cut anywhere: an entry split across two volumes is unreadable on the
     * other side of the cut, and the central directory at the end names offsets that have to
     * add up. So a volume ends only where the creator says it may, which is between entries,
     * and the last volume carries the index the way the format describes. The volumes come
     * back in order and unnamed beyond their part number: what they are called is
     * [SplitVolumes]' job, and the screen's.
     */
    fun createSplit(
        directory: File,
        baseName: String,
        sources: List<ZipSource>,
        partBytes: Long,
        password: String? = null,
        level: CompressionLevel = CompressionLevel.NORMAL,
        storeAlreadyCompressed: Boolean = false,
        onProgress: (String) -> Unit = {},
    ): List<File> {
        val volumes = VolumeStream(directory, baseName, partBytes)
        val written = mutableListOf<String>()
        try {
            if (!password.isNullOrEmpty()) {
                net.lingala.zip4j.io.outputstream.ZipOutputStream(
                    volumes,
                    password.toCharArray(),
                    StandardCharsets.UTF_8,
                ).use { zip ->
                    for (source in sources) {
                        val path = ArchivePaths.sanitizeOrNull(source.path) ?: continue
                        volumes.rollPoint()
                        val stored = storedAsIs(path, level, storeAlreadyCompressed)
                        val parameters = ZipParameters().apply {
                            fileNameInZip = path
                            compressionMethod =
                                if (stored) CompressionMethod.STORE else CompressionMethod.DEFLATE
                            if (!stored) {
                                compressionLevel = when (level) {
                                    CompressionLevel.FAST ->
                                        net.lingala.zip4j.model.enums.CompressionLevel.FASTEST
                                    CompressionLevel.MAXIMUM ->
                                        net.lingala.zip4j.model.enums.CompressionLevel.MAXIMUM
                                    else -> net.lingala.zip4j.model.enums.CompressionLevel.NORMAL
                                }
                            }
                            isEncryptFiles = true
                            encryptionMethod = EncryptionMethod.AES
                            aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                        }
                        zip.putNextEntry(parameters)
                        source.open().use { input -> input.copyTo(zip, BUFFER_SIZE) }
                        zip.closeEntry()
                        written += path
                        onProgress(path)
                    }
                }
            } else {
                ZipOutputStream(volumes).use { zip ->
                    for (source in sources) {
                        val path = ArchivePaths.sanitizeOrNull(source.path) ?: continue
                        volumes.rollPoint()
                        zip.setLevel(if (storedAsIs(path, level, storeAlreadyCompressed)) 0 else level.deflaterLevel)
                        zip.putNextEntry(ZipEntry(path))
                        source.open().use { input -> input.copyTo(zip, BUFFER_SIZE) }
                        zip.closeEntry()
                        zip.flush()
                        written += path
                        onProgress(path)
                    }
                }
            }
        } finally {
            volumes.close()
        }
        return volumes.volumes()
    }

    /** A ZIP whose entries are AES-256 encrypted, through the library that reads them too. */
    private fun createEncrypted(
        output: OutputStream,
        sources: List<ZipSource>,
        password: String,
        level: CompressionLevel,
        storeAlreadyCompressed: Boolean,
        onProgress: (String) -> Unit,
    ): List<String> {
        val written = mutableListOf<String>()
        net.lingala.zip4j.io.outputstream.ZipOutputStream(
            BufferedOutputStream(output),
            password.toCharArray(),
            StandardCharsets.UTF_8,
        ).use { zip ->
            for (source in sources) {
                val path = ArchivePaths.sanitizeOrNull(source.path) ?: continue
                val stored = storedAsIs(path, level, storeAlreadyCompressed)
                val parameters = ZipParameters().apply {
                    fileNameInZip = path
                    // The library has no "level 0": storing is a different method, not a
                    // lower level, which is the one place this differs from the plain path.
                    compressionMethod = if (stored) CompressionMethod.STORE else CompressionMethod.DEFLATE
                    if (!stored) {
                        compressionLevel = when (level) {
                            CompressionLevel.FAST ->
                                net.lingala.zip4j.model.enums.CompressionLevel.FASTEST
                            CompressionLevel.MAXIMUM ->
                                net.lingala.zip4j.model.enums.CompressionLevel.MAXIMUM
                            else -> net.lingala.zip4j.model.enums.CompressionLevel.NORMAL
                        }
                    }
                    isEncryptFiles = true
                    encryptionMethod = EncryptionMethod.AES
                    aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                }
                zip.putNextEntry(parameters)
                source.open().use { input -> input.copyTo(zip, BUFFER_SIZE) }
                zip.closeEntry()
                written += path
                onProgress(path)
            }
        }
        return written
    }

    /** Whether this entry should be written as it is rather than packed. */
    private fun storedAsIs(path: String, level: CompressionLevel, auto: Boolean): Boolean =
        level == CompressionLevel.STORE || (auto && ArchiveRules.isAlreadyCompressed(path))

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
