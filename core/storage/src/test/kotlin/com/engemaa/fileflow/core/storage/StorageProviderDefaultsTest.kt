package com.engemaa.fileflow.core.storage

import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.engemaa.fileflow.app.read

/** Checks the contract defaults that every provider inherits. */
class StorageProviderDefaultsTest {

    private class ListOnlyProvider(private val entries: List<StorageFile>) : StorageProvider {
        override val providerId = "list-only"

        override suspend fun capabilities(fileId: String?): ProviderCapabilities =
            ProviderCapabilities.ReadOnly

        override suspend fun list(parentId: String): List<StorageFile> = entries

        override suspend fun get(fileId: String): StorageFile? = entries.firstOrNull { it.id == fileId }

        override suspend fun createDirectory(parentId: String, name: String): StorageFile =
            throw StorageException(StorageErrorKind.NOT_SUPPORTED, "read only")

        override suspend fun rename(fileId: String, newName: String): StorageFile =
            throw StorageException(StorageErrorKind.NOT_SUPPORTED, "read only")

        override suspend fun delete(fileId: String) =
            throw StorageException(StorageErrorKind.NOT_SUPPORTED, "read only")

        override suspend fun openRead(fileId: String): InputStream = ByteArrayInputStream(ByteArray(0))

        override suspend fun openWrite(parentId: String, name: String, mimeType: String?): OutputStream =
            throw StorageException(StorageErrorKind.NOT_SUPPORTED, "read only")
    }

    private fun file(name: String) = StorageFile(
        id = "id-$name",
        name = name,
        parentId = "root",
        isDirectory = false,
        size = 1,
        modifiedAt = 0,
        mimeType = null,
        providerId = "list-only",
    )

    @Test
    fun `exists matches names without case`() = runTest {
        val provider = ListOnlyProvider(listOf(file("Report.PDF")))
        assertTrue(provider.exists("root", "report.pdf"))
        assertFalse(provider.exists("root", "other.pdf"))
    }

    @Test
    fun `namesIn collects every child name`() = runTest {
        val provider = ListOnlyProvider(listOf(file("a.txt"), file("b.txt")))
        assertEquals(setOf("a.txt", "b.txt"), provider.namesIn("root"))
    }

    @Test
    fun `read only capabilities keep write actions off`() {
        val capabilities = ProviderCapabilities.ReadOnly
        assertFalse(capabilities.canWrite)
        assertFalse(capabilities.canDelete)
        assertTrue(capabilities.canRead)
    }

    @Test
    fun `error messages are written for people`() {
        val message = StorageErrors.messageFor(
            StorageException(StorageErrorKind.PERMISSION_DENIED, "EPERM"),
        )
        assertTrue(message.contains("permission"))
    }

    @Test
    fun `a provider that reads in one go still delivers one last batch`() = runTest {
        val provider = ListOnlyProvider(listOf(file("a.txt"), file("b.txt")))
        val batches = mutableListOf<Pair<Int, Boolean>>()
        provider.listInBatches("root") { items, last -> batches += items.size to last }
        assertEquals(listOf(2 to true), batches)
    }
}
