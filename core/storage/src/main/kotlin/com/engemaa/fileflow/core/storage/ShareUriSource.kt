package com.engemaa.fileflow.core.storage

/**
 * Implemented by providers that can hand a file to another app, such as the
 * Android share sheet. The URI is a plain string so this module stays free of
 * Android types.
 */
interface ShareUriSource {
    fun shareUriFor(fileId: String): String?
}
