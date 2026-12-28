package com.engemaa.fileflow.core.archive

import java.io.BufferedOutputStream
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
