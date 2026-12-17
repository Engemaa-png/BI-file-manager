package com.engemaa.fileflow.app.sftp

/**
import com.engemaa.fileflow.core.automation.attempt
 * How long each part of a connection is allowed to take, and how often a
 * connection that never opened is tried again.
 *
 * A spinner that never ends is worse than a plain failure: it tells the user
 * nothing and leaves them watching a screen that will not change. Every wait
 * here has an end, and the end is short enough to be worth waiting for.
 */
object SftpTimeouts {

    /** Opening the connection. A server that has not answered by now is not answering. */
    const val CONNECT_MILLIS = 12_000L

    /** The password or key exchange, after the connection is open. */
    const val AUTH_MILLIS = 20_000L

    /**
     * Reading a folder, and asking about one file.
     *
     * A server can accept the sign-in and then never answer the SFTP request itself - the
     * subsystem never starts, or the network dies mid-question. Without this the screen sits
     * on "Reading this folder" for ever, which tells him nothing; with it, the screen says
     * the server stopped answering.
     */
    const val LIST_MILLIS = 30_000L

    /** How long a session may sit doing nothing before it is treated as gone. */
    const val IDLE_MILLIS = 45_000L

    /** One try, then one more: a flaky network is common, a wrong password is not fixed by it. */
    const val ATTEMPTS = 2

    /** The pause before the second try. */
    const val RETRY_DELAY_MILLIS = 800L

    /**
     * Whether a failed attempt is worth trying again.
     *
     * Only a connection that never opened is. A refused password, a refused key or
     * a changed host key are answers from the server: trying again would ask the
     * same question and, on some servers, count as another failed login.
     */
    fun worthAnotherTry(attempt: Int, connectionFailed: Boolean): Boolean =
        connectionFailed && attempt < ATTEMPTS

    fun delayBefore(attempt: Int): Long = RETRY_DELAY_MILLIS * attempt.coerceAtLeast(1)
}
