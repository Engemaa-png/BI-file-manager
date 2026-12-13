package com.engemaa.fileflow.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SftpServerCheckTest {

    @Test
    fun `a port with nothing on it is reported as nothing answering`() = runBlocking {
        // Port 1 on the loopback: nothing listens there, and nothing should.
        val result = checkServer("127.0.0.1", 1)
        assertFalse(result.reachable)
        assertTrue(result.message.isNotEmpty())
    }

    @Test
    fun `an incomplete address is refused before any connection is tried`() = runBlocking {
        assertFalse(checkServer("", 22).reachable)
        assertFalse(checkServer("example.test", 0).reachable)
        assertFalse(checkServer("example.test", 70000).reachable)
    }
}
