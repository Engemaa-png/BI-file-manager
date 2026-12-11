package com.engemaa.fileflow.core.archive

import java.io.BufferedOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Writes a ZIP from a list of [ZipSource]s. Each entry is streamed, so a large
 * file is never read into memory, and every entry path is checked before it
 * goes in.
 */
class ZipCreator {

    fun create(
        output: OutputStream,
        sources: List<ZipSource>,
        onProgress: (String) -> Unit = {},
    ): List<String> {
        val written = mutableListOf<String>()
        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            for (source in sources) {
                val path = ArchivePaths.sanitizeOrNull(source.path) ?: continue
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

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
