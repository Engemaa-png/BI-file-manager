package com.engemaa.fileflow.app.services

import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.core.storage.android.ProviderZipSink
import com.engemaa.fileflow.core.storage.android.collectZipSources
import com.engemaa.fileflow.feature.browser.ports.ArchiveBridge

/** Connects the browser ZIP actions to whichever provider the app opened. */
class ProviderArchiveBridge(private val provider: StorageProvider) : ArchiveBridge {

    override fun sink(destinationFolderId: String): ZipSink =
        ProviderZipSink(provider, destinationFolderId)

    override suspend fun sources(files: List<StorageFile>): List<ZipSource> =
        collectZipSources(provider, files)
}
