package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.storage.HostKeyChangedException
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import java.io.IOException
import java.util.Locale

/**
 * What a server's complaint means in the app's own terms.
 *
 * Without this, everything an SFTP session can go wrong with reaches the browser as
 * "unknown", which tells him nothing and makes a wrong password look like a broken
 * app. The mapping is by what the server actually said - the SFTP status code first,
 * because that is the part every server agrees on, and the wording only where the
 * code is the generic "failure" that OpenSSH answers almost everything with.
 *
 * Nothing here includes the password, or anything the user typed into the password
 * field: the server's own text is used, and that never contains it.
 */
object SftpErrors {

    fun map(error: Throwable): StorageException {
        val chain = chainOf(error)
        chain.filterIsInstance<HostKeyChangedException>().firstOrNull()?.let { return it }
        (error as? StorageException)?.let { return it }

        // A refused sign-in is an answer from the server, not a dropped line.
        // MINA reports it as an SshException, so it has to be recognised before
        // anything that reads an SshException as a broken connection.
        if (chain.any { isAuthRefusal(it) }) {
            return StorageException(
                StorageErrorKind.SIGN_IN_REFUSED,
                "The server refused that sign-in.",
                error,
            )
        }

        // The status code the server sent, wherever in the chain it was wrapped.
        chain.firstNotNullOfOrNull { statusOf(it) }
            ?.let { status -> byStatus(status)?.let { return it(error) } }

        if (chain.any { it is java.net.SocketTimeoutException }) {
            return StorageException(
                StorageErrorKind.TIMEOUT,
                "The server stopped answering. Try again, or check the connection.",
                error,
            )
        }
        if (isBrokenConnection(error)) return dropped(error)

        val said = chain.joinToString(" ") { it.message.orEmpty() }.lowercase(Locale.ROOT)
        val kind = when {
            said.contains("no such file") || said.contains("does not exist") ||
                said.contains("no such path") ->
                StorageErrorKind.NOT_FOUND
            said.contains("already exists") || said.contains("file exists") ->
                StorageErrorKind.NAME_CONFLICT
            said.contains("invalid filename") || said.contains("invalid file name") ->
                StorageErrorKind.INVALID_NAME
            said.contains("operation unsupported") || said.contains("not supported") ||
                said.contains("unsupported operation") ->
                StorageErrorKind.NOT_SUPPORTED
            said.contains("permission denied") || said.contains("access denied") ||
                said.contains("write protect") || said.contains("read-only") ->
                StorageErrorKind.PERMISSION_DENIED
            else -> StorageErrorKind.UNKNOWN
        }
        return StorageException(kind, wording(kind, said), error)
    }

    /** The kind a status code names, or null where the code says nothing useful. */
    private fun byStatus(status: Int): ((Throwable) -> StorageException)? = when (status) {
        // SSH_FX_NO_SUCH_FILE, SSH_FX_NO_SUCH_PATH
        2, 10 -> { error ->
            StorageException(StorageErrorKind.NOT_FOUND, "That is not on the server any more.", error)
        }
        // SSH_FX_PERMISSION_DENIED, SSH_FX_WRITE_PROTECT, SSH_FX_CANNOT_DELETE
        3, 12, 22 -> { error ->
            StorageException(StorageErrorKind.PERMISSION_DENIED, "The server would not allow that.", error)
        }
        // SSH_FX_NO_CONNECTION, SSH_FX_CONNECTION_LOST
        6, 7 -> { error -> dropped(error) }
        // SSH_FX_OP_UNSUPPORTED
        8 -> { error ->
            StorageException(
                StorageErrorKind.NOT_SUPPORTED,
                "This server does not support that.",
                error,
            )
        }
        // SSH_FX_FILE_ALREADY_EXISTS
        11 -> { error ->
            StorageException(
                StorageErrorKind.NAME_CONFLICT,
                "Something with that name is already there.",
                error,
            )
        }
        // SSH_FX_NO_SPACE_ON_FILESYSTEM, SSH_FX_QUOTA_EXCEEDED: there is no kind
        // of its own for a full disk, so the sentence has to carry it.
        14, 15 -> { error ->
            StorageException(
                StorageErrorKind.UNKNOWN,
                "The server has no room left for that.",
                error,
            )
        }
        // SSH_FX_DIR_NOT_EMPTY
        18 -> { error ->
            StorageException(
                StorageErrorKind.UNKNOWN,
                "That folder is not empty, so the server would not remove it.",
                error,
            )
        }
        // SSH_FX_NOT_A_DIRECTORY, SSH_FX_FILE_IS_A_DIRECTORY
        19, 24 -> { error ->
            StorageException(
                StorageErrorKind.NOT_SUPPORTED,
                "That is not the kind of thing this action works on.",
                error,
            )
        }
        // SSH_FX_INVALID_FILENAME, SSH_FX_INVALID_PARAMETER
        20, 23 -> { error ->
            StorageException(
                StorageErrorKind.INVALID_NAME,
                "The server would not accept that name.",
                error,
            )
        }
        // SSH_FX_LINK_LOOP
        21 -> { error ->
            StorageException(
                StorageErrorKind.UNKNOWN,
                "That link points back at itself, so it cannot be opened.",
                error,
            )
        }
        // SSH_FX_FAILURE and the rest: the wording decides, in map().
        else -> null
    }

    private fun wording(kind: StorageErrorKind, said: String): String = when (kind) {
        StorageErrorKind.NOT_FOUND -> "That is not on the server any more."
        StorageErrorKind.TIMEOUT -> "The server stopped answering. Try again, or check the connection."
        StorageErrorKind.PERMISSION_DENIED -> "The server would not allow that."
        StorageErrorKind.SIGN_IN_REFUSED -> "The server refused that sign-in."
        StorageErrorKind.HOST_KEY_CHANGED ->
            "The server offered a different key than the one saved, so the connection was stopped."
        StorageErrorKind.NO_ANSWER -> "The server did not answer."
        StorageErrorKind.CONNECTION_LOST -> "The connection to the server dropped. Try again."
        StorageErrorKind.NAME_CONFLICT -> "Something with that name is already there."
        StorageErrorKind.INVALID_NAME -> "The server would not accept that name."
        StorageErrorKind.NOT_SUPPORTED -> "This server does not support that."
        else -> when {
            said.contains("no space") || said.contains("quota") ->
                "The server has no room left for that."
            said.contains("directory not empty") || said.contains("not empty") ->
                "That folder is not empty, so the server would not remove it."
            said.contains("not a directory") || said.contains("is a directory") ->
                "That is not the kind of thing this action works on."
            said.contains("too many open files") || said.contains("too many channels") ->
                "The server has too many files open at once. Try again in a moment."
            else -> "The server could not do that, or did not answer as expected."
        }
    }

    /**
     * Whether the server refused the sign-in itself: the user, the password or
     * the key. That is a decision, and it must never read as a dropped line or
     * be retried as one.
     */
    fun isAuthRefusal(error: Throwable): Boolean {
        if (error is org.apache.sshd.common.SshException &&
            error.disconnectCode == SSH_DISCONNECT_NO_MORE_AUTH_METHODS
        ) {
            return true
        }
        val said = error.message.orEmpty().lowercase(Locale.ROOT)
        return said.contains("authentication failed") ||
            said.contains("no more authentication") ||
            said.contains("auth fail") ||
            said.contains("authentication cancelled") ||
            said.contains("auth cancel") ||
            said.contains("too many authentication") ||
            said.contains("maximum authentication attempts") ||
            // OpenSSH's own wording when every method it offered was refused.
            (said.contains("permission denied") &&
                (said.contains("publickey") || said.contains("password") ||
                    said.contains("keyboard-interactive")))
    }

    /**
     * The SFTP status code an error carries, or null when it carries none.
     *
     * Read by name rather than by type: the unit-test runtime leaves the
     * SFTP half of MINA out (its FileSystemProvider registration breaks the
     * test JVM), and error mapping still has to work there - and anywhere
     * else the class is absent, the message mapping below is the fallback.
     */
    private fun statusOf(error: Throwable): Int? {
        if (error.javaClass.name != "org.apache.sshd.sftp.common.SftpException") {
            return null
        }
        return runCatching {
            error.javaClass.getMethod("getStatus").invoke(error) as? Int
        }.getOrNull()
    }

    /**
     * Whether this is the connection itself failing, rather than the server
     * answering. A dropped session says nothing about the file that was being
     * moved, and it must not read as if the server refused something. An answer
     * with an SFTP status code is the server answering, however unwelcome, and
     * a refused sign-in is an answer too.
     */
    fun isBrokenConnection(error: Throwable): Boolean {
        for (current in chainOf(error)) {
            if (current is HostKeyChangedException) return false
            if (isAuthRefusal(current)) return false
            val status = statusOf(current)
            if (status != null) {
                // Only the two statuses that mean the line itself went away.
                if (status == 6 || status == 7) return true
                continue
            }
            if (current is java.net.SocketTimeoutException) return true
            if (current is IOException) {
                val said = current.message.orEmpty().lowercase(Locale.ROOT)
                if (said.contains("connection reset") || said.contains("connection closed") ||
                    said.contains("connection is closed") || said.contains("broken pipe") ||
                    said.contains("connection aborted") || said.contains("eof") ||
                    said.contains("disconnected") || said.contains("no connection") ||
                    said.contains("session is closed") || said.contains("channel is closed") ||
                    said.contains("channel closed") ||
                    said.contains("closed by foreign host")
                ) {
                    return true
                }
            }
        }
        return false
    }

    /** The connection went away mid-work, said plainly, with the way out. */
    fun dropped(error: Throwable): StorageException = StorageException(
        StorageErrorKind.CONNECTION_LOST,
        "The connection to the server dropped. It is opened again when you try once more.",
        error,
    )

    /**
     * A connection that never opened, said without the library's stack of text.
     * A changed host key and a refused sign-in keep their own names here too:
     * calling either of them "could not be reached" hides the one thing the
     * user has to act on.
     */
    fun unreachable(error: Throwable): StorageException {
        val chain = chainOf(error)
        chain.filterIsInstance<HostKeyChangedException>().firstOrNull()?.let { return it }
        if (chain.any { isAuthRefusal(it) }) return map(error)
        val said = chain.joinToString(" ") { it.message.orEmpty() }.lowercase(Locale.ROOT)
        return when {
            chain.any { it is java.net.UnknownHostException } -> StorageException(
                StorageErrorKind.NO_ANSWER,
                "That host name could not be found. Check the address.",
                error,
            )
            said.contains("no matching") || said.contains("algorithm negotiation") ||
                said.contains("no common") -> StorageException(
                StorageErrorKind.NOT_SUPPORTED,
                "This server and the app have no encryption method in common.",
                error,
            )
            said.contains("server key did not validate") -> StorageException(
                StorageErrorKind.HOST_KEY_CHANGED,
                "The server offered a different key than the one saved, so the " +
                    "connection was stopped.",
                error,
            )
            else -> StorageException(
                StorageErrorKind.NO_ANSWER,
                "The server could not be reached.",
                error,
            )
        }
    }

    /** The error and everything it wraps, outermost first, without looping for ever. */
    internal fun chainOf(error: Throwable): List<Throwable> {
        val chain = mutableListOf<Throwable>()
        var current: Throwable? = error
        while (current != null && chain.size < 16 && current !in chain) {
            chain += current
            current = current.cause
        }
        return chain
    }

    /** SSH2_DISCONNECT_NO_MORE_AUTH_METHODS_AVAILABLE, from the SSH protocol. */
    private const val SSH_DISCONNECT_NO_MORE_AUTH_METHODS = 14
}
