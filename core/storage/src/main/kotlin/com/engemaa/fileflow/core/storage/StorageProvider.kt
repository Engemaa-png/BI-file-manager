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
    UNKNOWN,
}

class StorageException(
    val kind: StorageErrorKind,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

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

    /** Whether [parentId] already holds an entry called [name]. */
    suspend fun exists(parentId: String, name: String): Boolean {
        return list(parentId).any { it.name.equals(name, ignoreCase = true) }
    }

    /** Names already used inside [parentId], for conflict-free naming. */
    suspend fun namesIn(parentId: String): Set<String> {
        return list(parentId).mapTo(LinkedHashSet()) { it.name }
    }
}
