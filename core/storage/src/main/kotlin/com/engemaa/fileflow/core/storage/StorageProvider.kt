package com.engemaa.fileflow.core.storage

import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import java.io.InputStream
import java.io.OutputStream

/** Why a storage call failed, in terms the UI can act on. */
enum class StorageErrorKind {
    NOT_FOUND,
    PERMISSION_DENIED,
    NOT_SUPPORTED,
    NAME_CONFLICT,
    INVALID_NAME,
    /** The place did not answer in the time the app was willing to wait. */
    TIMEOUT,

    /** The server refused the sign-in: the user name, the password or the key. */
    SIGN_IN_REFUSED,

    /** The server offered a different key than the one saved, so the connection was stopped. */
    HOST_KEY_CHANGED,

    /** Nothing answered at that address and port. */
    NO_ANSWER,

    /** The connection opened and then went away. */
    CONNECTION_LOST,
    UNKNOWN,
}

open class StorageException(
    val kind: StorageErrorKind,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * A server offering a different key than the one saved.
 *
 * The warning is a sentence a person has to read, so it cannot be built here: this module
 * has no resources and no language. It carries the two fingerprints instead, and the screen
 * writes the warning around them, which is also what keeps the fingerprints themselves
 * exact in every language.
 */
class HostKeyChangedException(
    val remembered: String,
    val current: String,
) : StorageException(
    StorageErrorKind.HOST_KEY_CHANGED,
    "The server presented a different key than the one saved.",
)

/** A place the user granted access to, shown as an entry point in the app. */
data class StorageRoot(
    val id: String,
    val displayName: String,
    val providerId: String,
)

/**
 * Everything the app needs from a place that stores files.
 *
 * Rules for implementers:
 * - [StorageFile.id] is opaque and provider-specific; never a path.
 * - Blocking IO belongs inside these suspend functions, off the main thread.
 * - Report what you cannot do through [capabilities] instead of throwing
 *   from an action the user was never offered.
 */
interface StorageProvider {

    val providerId: String

    suspend fun capabilities(fileId: String? = null): ProviderCapabilities

    suspend fun list(parentId: String): List<StorageFile>

    /**
     * Lists a folder in batches as they are read, for a folder too large to wait for.
     *
     * [onBatch] is called with each batch and whether it is the last one, so a screen
     * can show what has arrived while the rest is still being read. The default keeps
     * the simple contract: one listing, delivered as a single last batch. A provider
     * that reads over a network overrides this so a huge folder fills in instead of
     * holding everything until the end.
     */
    suspend fun listInBatches(
        parentId: String,
        onBatch: suspend (items: List<StorageFile>, last: Boolean) -> Unit,
    ) {
        onBatch(list(parentId), true)
    }

    suspend fun get(fileId: String): StorageFile?

    suspend fun createDirectory(parentId: String, name: String): StorageFile

    suspend fun rename(fileId: String, newName: String): StorageFile

    /** Deletes a file, or a folder with everything inside it. */
    suspend fun delete(fileId: String)

    suspend fun openRead(fileId: String): InputStream

    /** Creates or replaces [name] inside [parentId] and returns a stream for it. */
    suspend fun openWrite(
        parentId: String,
        name: String,
        mimeType: String? = null,
    ): OutputStream

    /**
     * The id a saved starting path stands for, or null when this place cannot reach it.
     *
     * A place whose ids are paths of its own (a server, whose ids are relative to the
     * account's home) has to translate what was saved before the browser uses it as an id.
     * Every other place's ids already are its paths, so the default is the path itself.
     */
    suspend fun startIdFor(path: String): String? = path

    /** Whether this place had to guess where its ids start, so the screen can say so. */
    val startWasGuessed: Boolean get() = false

    /** Whether [parentId] already holds an entry called [name]. */
    suspend fun exists(parentId: String, name: String): Boolean {
        return list(parentId).any { it.name.equals(name, ignoreCase = true) }
    }

    /** Names already used inside [parentId], for conflict-free naming. */
    suspend fun namesIn(parentId: String): Set<String> {
        return list(parentId).mapTo(LinkedHashSet()) { it.name }
    }
}
