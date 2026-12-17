package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile

/**
 * The browser knows how to run ZIP work but not which provider it is talking
 * to, so the app supplies the two pieces that connect the archive layer to a
 * provider. That keeps this module free of Storage Access Framework code.
 */
interface ArchiveBridge {
    fun sink(destinationFolderId: String): ZipSink

    suspend fun sources(files: List<StorageFile>): List<ZipSource>
}
