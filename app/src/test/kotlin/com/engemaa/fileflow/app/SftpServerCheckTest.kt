package com.engemaa.fileflow.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.sftp.ServerCheck
import com.engemaa.fileflow.app.sftp.checkServer

class SftpServerCheckTest {

    @Test
    fun `a port with nothing on it is reported as nothing answering`() = runBlocking {
        // Port 1 on the loopback: nothing listens there, and nothing should.
        val result = checkServer("127.0.0.1", 1)
        assertFalse(result.reachable)
        // The reason is data now, and the screen turns it into a sentence in whatever
        // language the app is speaking.
        assertEquals(ServerCheck.Reason.NOTHING, result.reason)
    }

    @Test
    fun `an incomplete address is refused before any connection is tried`() = runBlocking {
        assertFalse(checkServer("", 22).reachable)
        assertFalse(checkServer("example.test", 0).reachable)
        assertFalse(checkServer("example.test", 70000).reachable)
    }
}
