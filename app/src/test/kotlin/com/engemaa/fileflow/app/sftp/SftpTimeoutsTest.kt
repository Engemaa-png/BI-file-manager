package com.engemaa.fileflow.app.sftp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.core.automation.attempt

class SftpTimeoutsTest {

    @Test
    fun `a connection that never opened is tried once more`() {
        assertTrue(SftpTimeouts.worthAnotherTry(attempt = 1, connectionFailed = true))
    }

    @Test
    fun `the second try is the last one`() {
        assertTrue(!SftpTimeouts.worthAnotherTry(attempt = 2, connectionFailed = true))
    }

    @Test
    fun `a refused password is never tried again`() {
        assertTrue(!SftpTimeouts.worthAnotherTry(attempt = 1, connectionFailed = false))
    }

    @Test
    fun `the pause grows with the attempt and never reaches zero`() {
        assertEquals(SftpTimeouts.RETRY_DELAY_MILLIS, SftpTimeouts.delayBefore(1))
        assertEquals(SftpTimeouts.RETRY_DELAY_MILLIS * 2, SftpTimeouts.delayBefore(2))
        assertEquals(SftpTimeouts.RETRY_DELAY_MILLIS, SftpTimeouts.delayBefore(0))
    }

    @Test
    fun `every wait has an end and the end is short`() {
        assertTrue(SftpTimeouts.CONNECT_MILLIS in 1..30_000)
        assertTrue(SftpTimeouts.AUTH_MILLIS in 1..30_000)
        assertTrue(SftpTimeouts.IDLE_MILLIS in 1..120_000)
        assertEquals(2, SftpTimeouts.ATTEMPTS)
    }
}
