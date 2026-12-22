package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.storage.HostKeyChangedException
import java.util.Locale

/**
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
     * How long one request may go without an answer - or, for work that arrives
     * in pieces, without the next piece.
     *
     * A server can accept the sign-in and then never answer the SFTP request itself - the
     * subsystem never starts, or the network dies mid-question. Without this the screen sits
     * on "Reading this folder" for ever, which tells him nothing; with it, the screen says
     * the server stopped answering. It is a stall limit, not a total budget: a folder
     * with tens of thousands of entries, or a tree being deleted entry by entry, may
     * take far longer than this altogether and still be making progress the whole way.
     * Opening the connection and signing in are not counted against it; they have
     * their own limits above, and counting them here would tear down a slow but
     * working first connection just as it arrived.
     */
    const val LIST_MILLIS = 30_000L

    /**
     * How long a session may sit doing nothing before it is treated as gone.
     *
     * This is not a keepalive - it is the opposite, a disconnect. Set short, it
     * kills a transfer whose other end paused, and makes reading a folder for a
     * minute cost a fresh login on the next tap. The heartbeat below is what
     * keeps the line warm and notices a dead one; this is only the backstop.
     */
    const val IDLE_MILLIS = 600_000L

    /** How often a quiet session is asked whether it is still there. */
    const val HEARTBEAT_MILLIS = 30_000L

    /** Heartbeats that may go unanswered before the session is treated as gone. */
    const val HEARTBEAT_NO_REPLY_MAX = 3

    /** One try, then one more: a flaky network is common, a wrong password is not fixed by it. */
    const val ATTEMPTS = 2

    /** The pause before the second try. */
    const val RETRY_DELAY_MILLIS = 800L

    /**
     * Whether a failed attempt is worth trying again.
     *
     * Only a connection that never opened for a reason that might pass: a
     * refused or reset line, a wait that ran out. A refused password, a refused
     * key, a changed host key, a host name that does not exist and a server with
     * no encryption method in common are answers, and trying again would ask
     * the same question and get the same answer - on some servers counting as
     * another failed login on the way.
     */
    fun worthAnotherTry(attempt: Int, error: Throwable): Boolean {
        if (attempt >= ATTEMPTS) return false
        val chain = SftpErrors.chainOf(error)
        if (chain.any { it is HostKeyChangedException }) return false
        if (chain.any { SftpErrors.isAuthRefusal(it) }) return false
        if (chain.any { it is java.net.UnknownHostException }) return false
        if (chain.any { it is IllegalArgumentException }) return false
        val said = chain.joinToString(" ") { it.message.orEmpty() }.lowercase(Locale.ROOT)
        if (said.contains("no matching") || said.contains("algorithm negotiation") ||
            said.contains("server key did not validate")
        ) {
            return false
        }
        return chain.any {
            it is java.net.ConnectException ||
                it is java.net.SocketTimeoutException ||
                it is java.net.SocketException ||
                it is java.io.EOFException
        } || said.contains("connection reset") || said.contains("broken pipe") ||
            said.contains("connection closed") || said.contains("timed out")
    }

    fun delayBefore(attempt: Int): Long = RETRY_DELAY_MILLIS * attempt.coerceAtLeast(1)
}
