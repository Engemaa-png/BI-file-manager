package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.archive.ZipSink
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageProvider
import com.engemaa.fileflow.core.storage.android.ProviderZipSink
import com.engemaa.fileflow.core.storage.android.collectZipSources
import com.engemaa.fileflow.feature.browser.ArchiveBridge

/** Connects the browser's ZIP actions to the provider the app opened. */
class SafArchiveBridge(private val provider: StorageProvider) : ArchiveBridge {

    override fun sink(destinationFolderId: String): ZipSink =
        ProviderZipSink(provider, destinationFolderId)

    override suspend fun sources(files: List<StorageFile>): List<ZipSource> =
        collectZipSources(provider, files)
}
