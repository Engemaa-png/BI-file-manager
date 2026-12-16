package com.engemaa.fileflow.app.sftp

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
        assertEquals("The server refused that password.", mapped.message)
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
        assertTrue(SftpErrors.isBrokenConnection(java.io.InterruptedIOException("timeout")))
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
}
