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
        assertEquals(StorageErrorKind.PERMISSION_DENIED, mapped.kind)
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
}
