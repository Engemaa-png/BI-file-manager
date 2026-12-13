package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import java.io.IOException

/**
 * What a server's complaint means in the app's own terms.
 *
 * Without this, everything an SFTP session can go wrong with reaches the browser as
 * "unknown", which tells him nothing and makes a wrong password look like a broken
 * app. The mapping is by what the server actually said, and the wording of the
 * message is what the screen shows, so it says the thing plainly.
 *
 * Nothing here includes the password, or anything the user typed into the password
 * field: the server's own text is used, and that never contains it.
 */
object SftpErrors {

    fun map(error: Throwable): StorageException {
        if (error is StorageException) return error
        val message = error.message.orEmpty()
        val lower = message.lowercase()
        val kind = when {
            lower.contains("no such file") || lower.contains("does not exist") ->
                StorageErrorKind.NOT_FOUND
            lower.contains("permission denied") || lower.contains("access denied") ->
                StorageErrorKind.PERMISSION_DENIED
            lower.contains("auth fail") || lower.contains("authentication") ->
                StorageErrorKind.PERMISSION_DENIED
            lower.contains("no space") || lower.contains("quota") ->
                StorageErrorKind.UNKNOWN
            lower.contains("already exists") -> StorageErrorKind.NAME_CONFLICT
            else -> StorageErrorKind.UNKNOWN
        }
        return StorageException(kind, wording(kind, message), error)
    }

    private fun wording(kind: StorageErrorKind, message: String): String = when (kind) {
        StorageErrorKind.NOT_FOUND -> "That is not on the server any more."
        StorageErrorKind.PERMISSION_DENIED ->
            if (message.lowercase().contains("auth")) {
                "The server refused that password."
            } else {
                "The server would not allow that."
            }
        StorageErrorKind.NAME_CONFLICT -> "Something with that name is already there."
        else -> "The server could not be reached, or did not answer as expected."
    }

    /** A connection that never opened, said without the library's stack of text. */
    fun unreachable(error: Throwable): StorageException = StorageException(
        StorageErrorKind.UNKNOWN,
        "The server could not be reached.",
        error,
    )
}
