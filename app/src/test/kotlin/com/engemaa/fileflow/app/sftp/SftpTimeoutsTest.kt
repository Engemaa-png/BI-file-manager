package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.storage.HostKeyChangedException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SftpTimeoutsTest {

    @Test
    fun `a connection that never opened is tried once more`() {
        assertTrue(SftpTimeouts.worthAnotherTry(1, ConnectException("refused")))
        assertTrue(SftpTimeouts.worthAnotherTry(1, SocketTimeoutException("timed out")))
        assertTrue(SftpTimeouts.worthAnotherTry(1, IOException("Connection reset")))
    }

    @Test
    fun `the second try is the last one`() {
        assertTrue(!SftpTimeouts.worthAnotherTry(2, ConnectException("refused")))
    }

    @Test
    fun `a failure that will fail the same way again is not retried`() {
        // A changed host key, a wrong password and a name that does not
        // resolve are answers, not accidents: asking again only repeats them,
        // and a second failed sign-in counts against the account.
        assertTrue(!SftpTimeouts.worthAnotherTry(1, HostKeyChangedException("SHA256:old", "SHA256:new")))
        assertTrue(!SftpTimeouts.worthAnotherTry(1, IOException("Authentication failed")))
        assertTrue(!SftpTimeouts.worthAnotherTry(1, UnknownHostException("nope.test")))
        assertTrue(!SftpTimeouts.worthAnotherTry(1, IOException("no matching key exchange method")))
    }

    @Test
    fun `the pause grows with the attempt and never reaches zero`() {
        assertEquals(SftpTimeouts.RETRY_DELAY_MILLIS, SftpTimeouts.delayBefore(1))
        assertEquals(SftpTimeouts.RETRY_DELAY_MILLIS * 2, SftpTimeouts.delayBefore(2))
        assertEquals(SftpTimeouts.RETRY_DELAY_MILLIS, SftpTimeouts.delayBefore(0))
    }

    @Test
    fun `every wait has an end, and idling is kept alive rather than cut`() {
        assertTrue(SftpTimeouts.CONNECT_MILLIS in 1..30_000)
        assertTrue(SftpTimeouts.AUTH_MILLIS in 1..30_000)
        // The idle limit must outlast a paused transfer and a folder being
        // read; the heartbeat is what notices a dead connection meanwhile.
        assertTrue(SftpTimeouts.IDLE_MILLIS >= 300_000)
        assertTrue(SftpTimeouts.HEARTBEAT_MILLIS in 1 until SftpTimeouts.IDLE_MILLIS)
        assertEquals(2, SftpTimeouts.ATTEMPTS)
    }
}
