package com.engemaa.fileflow.core.model

/**
 * What a provider can actually do. The UI reads this before offering an
 * action, so a provider never has to pretend it supports something.
 */
data class ProviderCapabilities(
    val canRead: Boolean = true,
    val canWrite: Boolean = true,
    val canCreateDirectory: Boolean = true,
    val canRename: Boolean = true,
    val canDelete: Boolean = true,
    val canUpload: Boolean = false,
    val canDownload: Boolean = false,
    val canSearch: Boolean = false,
    val supportsStreaming: Boolean = true,
    val supportsResume: Boolean = false,
) {
    companion object {
        val ReadOnly = ProviderCapabilities(
            canWrite = false,
            canCreateDirectory = false,
            canRename = false,
            canDelete = false,
        )
    }
}
