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
        if (isBrokenConnection(error)) return dropped(error)
        val message = error.message.orEmpty()
        val lower = message.lowercase()
        val kind = when {
            lower.contains("no such file") || lower.contains("does not exist") ->
                StorageErrorKind.NOT_FOUND
            lower.contains("permission denied") || lower.contains("access denied") ->
                StorageErrorKind.PERMISSION_DENIED
            lower.contains("auth fail") || lower.contains("authentication") ||
                lower.contains("auth cancel") || lower.contains("too many") ->
                StorageErrorKind.SIGN_IN_REFUSED
            lower.contains("no space") || lower.contains("quota") ->
                StorageErrorKind.UNKNOWN
            lower.contains("already exists") -> StorageErrorKind.NAME_CONFLICT
            else -> StorageErrorKind.UNKNOWN
        }
        return StorageException(kind, wording(kind, message), error)
    }

    private fun wording(kind: StorageErrorKind, message: String): String = when (kind) {
        StorageErrorKind.NOT_FOUND -> "That is not on the server any more."
        StorageErrorKind.TIMEOUT -> "The server stopped answering. Try again, or check the connection."
        StorageErrorKind.PERMISSION_DENIED ->
            if (message.lowercase().contains("auth")) {
                "The server refused that password."
            } else {
                "The server would not allow that."
            }
        StorageErrorKind.SIGN_IN_REFUSED -> "The server refused that password."
        StorageErrorKind.HOST_KEY_CHANGED ->
            "The server offered a different key than the one saved, so the connection was stopped."
        StorageErrorKind.NO_ANSWER -> "The server did not answer."
        StorageErrorKind.CONNECTION_LOST -> "The connection to the server dropped. Try again."
        StorageErrorKind.NAME_CONFLICT -> "Something with that name is already there."
        else -> "The server could not be reached, or did not answer as expected."
    }

    /**
     * Whether this is the connection itself failing, rather than the server
     * answering. A dropped session says nothing about the file that was being
     * moved, and it must not read as if the server refused something.
     */
    fun isBrokenConnection(error: Throwable): Boolean {
        var current: Throwable? = error
        var steps = 0
        while (current != null && steps < 8) {
            if (current is org.apache.sshd.common.SshException) return true
            if (current is java.io.InterruptedIOException) return true
            if (current is IOException) {
                val said = current.message.orEmpty().lowercase()
                if (said.contains("connection") || said.contains("closed") ||
                    said.contains("reset") || said.contains("broken pipe") ||
                    said.contains("channel")
                ) {
                    return true
                }
            }
            current = current.cause
            steps++
        }
        return false
    }

    /** The connection went away mid-work, said plainly, with the way out. */
    fun dropped(error: Throwable): StorageException = StorageException(
        StorageErrorKind.CONNECTION_LOST,
        "The connection to the server dropped. It is opened again when you try once more.",
        error,
    )

    /** A connection that never opened, said without the library's stack of text. */
    fun unreachable(error: Throwable): StorageException = StorageException(
        StorageErrorKind.NO_ANSWER,
        "The server could not be reached.",
        error,
    )
}
