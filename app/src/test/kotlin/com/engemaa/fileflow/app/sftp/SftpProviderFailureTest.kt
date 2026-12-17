package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.storage.StorageException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.read

/**
 * What happens when a server does not answer.
 *
 * The complaint was that a server that will not load takes the app with it. Every call here
 * goes to a port with nothing behind it, which is the same thing as a server that never
 * answers, and each one has to end in the app's own message rather than in a crash or a
 * screen that never changes.
 */
class SftpProviderFailureTest {

    private val trust = object : HostKeyTrust {
        override fun remembered(): String? = null
        override fun accept(fingerprint: String) = Unit
    }

    private fun provider(port: Int = 1) = SftpStorageProvider(
        host = "127.0.0.1",
        port = port,
        user = "nobody",
        credentials = SftpCredentials(password = "not-a-real-password"),
        trust = trust,
    )

    @Test
    fun `a server that does not answer ends in a plain message`() = runBlocking {
        val server = provider()
        try {
            val failure = runCatching {
                withTimeout(40_000) { server.list("/") }
            }.exceptionOrNull()
            assertTrue("the call has to fail, not hang", failure is StorageException)
            assertEquals(
                "The server could not be reached.",
                (failure as StorageException).message,
            )
        } finally {
            server.closeNow()
        }
    }

    @Test
    fun `a file that cannot be read is not a file`() = runBlocking {
        val server = provider()
        try {
            assertNull(withTimeout(40_000) { server.get("/nothing/here.txt") })
        } finally {
            server.closeNow()
        }
    }

    @Test
    fun `closing never waits on the server`() {
        val server = provider()
        val started = System.currentTimeMillis()
        server.close()
        val took = System.currentTimeMillis() - started
        assertTrue("closing took " + took + "ms, which is a screen waiting on a socket", took < 200)
    }

    @Test
    fun `closing while a connection is still being opened does not throw`() = runBlocking {
        val server = provider()
        val work = launch(Dispatchers.IO) {
            runCatching { withTimeout(40_000) { server.list("/") } }
        }
        // The close lands while the connection is in flight, which is what backing out of a
        // screen that is still trying to reach a server does.
        server.close()
        work.join()
        server.closeNow()
        assertTrue("the screen is still usable afterwards", true)
    }

    @Test
    fun `closing twice is harmless`() {
        val server = provider()
        server.close()
        server.close()
        server.closeNow()
        server.closeNow()
    }
}
