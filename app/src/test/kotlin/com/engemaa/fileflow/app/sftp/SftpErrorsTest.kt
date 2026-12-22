package com.engemaa.fileflow.app.sftp

import com.engemaa.fileflow.core.storage.HostKeyChangedException
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SftpErrorsTest {

    @Test
    fun `a missing file is not found`() {
        val mapped = SftpErrors.map(IOException("No such file"))
        assertEquals(StorageErrorKind.NOT_FOUND, mapped.kind)
    }

    @Test
    fun `a refused password says so, and says nothing else`() {
        val mapped = SftpErrors.map(IOException("Auth fail"))
        assertEquals(StorageErrorKind.SIGN_IN_REFUSED, mapped.kind)
        assertEquals("The server refused that sign-in.", mapped.message)
    }

    @Test
    fun `a refused permission is not mistaken for a refused password`() {
        val mapped = SftpErrors.map(IOException("Permission denied"))
        assertEquals(StorageErrorKind.PERMISSION_DENIED, mapped.kind)
        assertEquals("The server would not allow that.", mapped.message)
    }

    @Test
    fun `an existing name is a conflict`() {
        assertEquals(
            StorageErrorKind.NAME_CONFLICT,
            SftpErrors.map(IOException("File already exists")).kind,
        )
    }

    @Test
    fun `anything else is unknown with a plain sentence`() {
        val mapped = SftpErrors.map(IOException("something odd"))
        assertEquals(StorageErrorKind.UNKNOWN, mapped.kind)
        assertTrue(mapped.message!!.isNotEmpty())
    }

    @Test
    fun `an error that is already ours is passed through untouched`() {
        val original = StorageException(StorageErrorKind.NOT_SUPPORTED, "not yet")
        assertEquals(original, SftpErrors.map(original))
    }

    @Test
    fun `a session that closed reads as a dropped connection, not a refusal`() {
        val closed = IOException("Connection is closed by foreign host")
        assertTrue(SftpErrors.isBrokenConnection(closed))
        val mapped = SftpErrors.map(closed)
        assertEquals(StorageErrorKind.CONNECTION_LOST, mapped.kind)
        assertTrue(mapped.message.orEmpty().contains("dropped"))
    }

    @Test
    fun `a reset or a broken pipe is a dropped connection`() {
        assertTrue(SftpErrors.isBrokenConnection(IOException("Connection reset")))
        assertTrue(SftpErrors.isBrokenConnection(IOException("Broken pipe")))
        // A plain timeout is its own answer, not a dropped connection.
        assertTrue(!SftpErrors.isBrokenConnection(java.io.InterruptedIOException("timeout")))
        assertEquals(
            StorageErrorKind.TIMEOUT,
            SftpErrors.map(java.net.SocketTimeoutException("timed out")).kind,
        )
    }

    @Test
    fun `a broken connection found inside a cause is still a dropped connection`() {
        val wrapped = IOException("read failed", IOException("channel closed"))
        assertTrue(SftpErrors.isBrokenConnection(wrapped))
    }

    @Test
    fun `the server refusing a file is not a dropped connection`() {
        assertTrue(!SftpErrors.isBrokenConnection(IOException("No such file")))
        assertTrue(!SftpErrors.isBrokenConnection(IOException("Permission denied")))
        assertTrue(!SftpErrors.isBrokenConnection(IOException("File already exists")))
    }

    @Test
    fun `a file deleted after the listing is reported as gone, not as a failure of the app`() {
        val mapped = SftpErrors.map(IOException("No such file"))
        assertEquals(StorageErrorKind.NOT_FOUND, mapped.kind)
        assertEquals("That is not on the server any more.", mapped.message)
    }

    @Test
    fun `MINA reports a refused sign-in as an SshException, and it is not a drop`() {
        // This is the exact shape of a wrong password from the library: it
        // used to be reported as a dropped connection, every time.
        val refused = org.apache.sshd.common.SshException("Authentication failed")
        assertTrue(!SftpErrors.isBrokenConnection(refused))
        assertEquals(StorageErrorKind.SIGN_IN_REFUSED, SftpErrors.map(refused).kind)
        val noMore = org.apache.sshd.common.SshException(
            "No more authentication methods available",
        )
        assertEquals(StorageErrorKind.SIGN_IN_REFUSED, SftpErrors.map(noMore).kind)
    }

    @Test
    fun `a changed host key is reported as itself, never as unreachable`() {
        val changed = HostKeyChangedException("SHA256:old", "SHA256:new")
        assertEquals(changed, SftpErrors.map(changed))
        assertEquals(changed, SftpErrors.unreachable(changed))
        val wrapped = IOException("connect failed", changed)
        assertEquals(changed, SftpErrors.map(wrapped))
        assertTrue(!SftpErrors.isBrokenConnection(changed))
    }

    @Test
    fun `the server's own words for these are read too`() {
        // The status-code path itself cannot be exercised here: the
        // unit-test runtime leaves MINA's SFTP half out, so no
        // status-carrying error can even be constructed. These are the
        // message spellings of the same answers.
        assertEquals(
            StorageErrorKind.NAME_CONFLICT,
            SftpErrors.map(IOException("File exists")).kind,
        )
        assertEquals(
            StorageErrorKind.INVALID_NAME,
            SftpErrors.map(IOException("Invalid filename")).kind,
        )
        assertEquals(
            StorageErrorKind.NOT_SUPPORTED,
            SftpErrors.map(IOException("Operation unsupported")).kind,
        )
        // A full disk is not an unreachable server.
        val full = SftpErrors.map(IOException("No space left on device"))
        assertTrue(full.message.orEmpty().contains("no room"))
        // Too many open files is not a refused password.
        val many = SftpErrors.map(IOException("Too many open files"))
        assertTrue(many.kind != StorageErrorKind.SIGN_IN_REFUSED)
    }

    @Test
    fun `an error wrapped in a cause is still read`() {
        val wrapped = IOException("read failed", IOException("Permission denied"))
        assertEquals(StorageErrorKind.PERMISSION_DENIED, SftpErrors.map(wrapped).kind)
    }
}
