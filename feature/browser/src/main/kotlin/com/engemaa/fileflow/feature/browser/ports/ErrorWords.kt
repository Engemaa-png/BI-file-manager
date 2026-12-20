package com.engemaa.fileflow.feature.browser.ports

import com.engemaa.fileflow.core.storage.HostKeyChangedException
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageErrors
import com.engemaa.fileflow.core.storage.StorageException

/**
 * What the app says when something fails, in the language he is reading.
 *
 * Every failure the browser shows goes through here. The kinds and their sentences used to
 * be one English `when` in the core, which meant a refused password read as English in an
 * Arabic app. The core still names the kind; the words come from the app, where the
 * resources are.
 */
fun interface ErrorWords {

    fun forError(error: Throwable): String

    /**
     * The warning for a server whose key changed, around the two fingerprints.
     *
     * A default keeps a caller that only wants the kind working, and the app overrides it so
     * the sentence is in his language with the fingerprints unchanged inside it.
     */
    fun forHostKeyChange(remembered: String, current: String): String =
        forError(HostKeyChangedException(remembered, current))

    companion object {
        /** The English wording the core carries, for tests and for a caller with no resources. */
        val English: ErrorWords = ErrorWords { StorageErrors.messageFor(it) }
    }
}

/** The kind behind an error, or null when it is not one of the app's own. */
fun Throwable.storageKind(): StorageErrorKind? = (this as? StorageException)?.kind
