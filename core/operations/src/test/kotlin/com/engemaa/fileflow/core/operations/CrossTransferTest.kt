package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.ConflictPolicy
import com.engemaa.fileflow.core.model.ProviderCapabilities
import com.engemaa.fileflow.core.model.StorageFile
import com.engemaa.fileflow.core.storage.StorageException
import com.engemaa.fileflow.core.storage.StorageProvider
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A place that keeps its files in memory, so a transfer can be watched end to end. */
private class MapProvider(
    override val providerId: String = "map",
    private val files: MutableMap<String, ByteArray> = LinkedHashMap(),
    private val failRead: Boolean = false,
) : StorageProvider {

    override suspend fun capabilities(fileId: String?) = ProviderCapabilities(
        canRead = true,
        canWrite = true,
        canCreateDirectory = true,
        canRename = true,
        canDelete = true,
        canSearch = false,
        supportsStreaming = true,
    )

    override suspend fun list(parentId: String): List<StorageFile> = files.keys.map { id ->
        val name = id.substringAfterLast('/')
        StorageFile(
            id = id,
            name = name,
            parentId = parentId,
            isDirectory = false,
            size = files[id]?.size?.toLong(),
            modifiedAt = null,
            mimeType = "text/plain",
            providerId = providerId,
        )
    }

    override suspend fun get(fileId: String): StorageFile? =
        list("root").firstOrNull { it.id == fileId }

    override suspend fun createDirectory(parentId: String, name: String): StorageFile =
        throw StorageException(com.engemaa.fileflow.core.storage.StorageErrorKind.NOT_SUPPORTED, "no")

    override suspend fun rename(fileId: String, newName: String): StorageFile =
        throw StorageException(com.engemaa.fileflow.core.storage.StorageErrorKind.NOT_SUPPORTED, "no")

    override suspend fun delete(fileId: String) {
        files.remove(fileId)
    }

    override suspend fun openRead(fileId: String): InputStream {
        if (failRead) throw IOException("The connection dropped.")
        val body = files[fileId] ?: throw StorageException(
            com.engemaa.fileflow.core.storage.StorageErrorKind.NOT_FOUND,
            "There is no such file on the server.",
        )
        return ByteArrayInputStream(body)
    }

    override suspend fun openWrite(parentId: String, name: String, mimeType: String?): OutputStream =
        object : ByteArrayOutputStream() {
            override fun close() {
                files["$parentId/$name"] = toByteArray()
            }
        }

    fun put(name: String, body: String) {
        files["root/$name"] = body.toByteArray()
    }

    fun body(name: String): String? = files["root/$name"]?.toString(Charsets.UTF_8)

    fun names(): Set<String> = files.keys.mapTo(LinkedHashSet()) { it.substringAfterLast('/') }
}

private fun file(name: String, size: Long? = null, isDirectory: Boolean = false) = StorageFile(
    id = "root/$name",
    name = name,
    parentId = "root",
    isDirectory = isDirectory,
    size = size,
    modifiedAt = null,
    mimeType = null,
    providerId = "map",
)

class CrossTransferTest {

    @Test
    fun `a file is carried across and arrives whole`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("notes.txt", "hello there")

        val outcome = CrossTransfer.carry(
            file = file("notes.txt", 11),
            from = phone,
            to = server,
            intoFolderId = "root",
        )

        assertTrue(outcome.copied)
        assertEquals("notes.txt", outcome.landedAs)
        assertEquals("hello there", server.body("notes.txt"))
        assertEquals(TransferProblem.COPIED, outcome.problem)
        assertEquals(11L, outcome.written)
    }

    @Test
    fun `a name already there is kept and the newcomer is renamed`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("notes.txt", "new")
        server.put("notes.txt", "old")

        val outcome = CrossTransfer.carry(file("notes.txt", 3), phone, server, "root")

        assertTrue(outcome.copied)
        assertEquals("notes (1).txt", outcome.landedAs)
        assertEquals("old", server.body("notes.txt"))
        assertEquals("new", server.body("notes (1).txt"))
        assertEquals(TransferProblem.SAVED_AS, outcome.problem)
    }

    @Test
    fun `skipping leaves the file where it was`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("notes.txt", "new")
        server.put("notes.txt", "old")

        val outcome = CrossTransfer.carry(
            file("notes.txt", 3),
            phone,
            server,
            "root",
            ConflictPolicy.SKIP,
        )

        assertFalse(outcome.copied)
        assertNull(outcome.landedAs)
        assertEquals("old", server.body("notes.txt"))
        assertEquals(TransferProblem.LEFT_OUT_ALREADY_THERE, outcome.problem)
    }

    @Test
    fun `replacing overwrites what was there`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("notes.txt", "new")
        server.put("notes.txt", "old")

        val outcome = CrossTransfer.carry(
            file("notes.txt", 3),
            phone,
            server,
            "root",
            ConflictPolicy.REPLACE,
        )

        assertTrue(outcome.copied)
        assertEquals("new", server.body("notes.txt"))
        assertEquals(1, server.names().size)
        assertEquals(TransferProblem.REPLACED, outcome.problem)
    }

    @Test
    fun `a folder is refused in plain words instead of copied halfway`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")

        val outcome = CrossTransfer.carry(
            file("photos", isDirectory = true),
            phone,
            server,
            "root",
        )

        assertFalse(outcome.copied)
        assertEquals(TransferProblem.FOLDER_NOT_CARRIED, outcome.problem)
        assertTrue(server.names().isEmpty())
    }

    @Test
    fun `a broken read says the file did not arrive`() = runBlocking {
        val phone = MapProvider(failRead = true)
        val server = MapProvider("sftp")
        phone.put("notes.txt", "hello")

        val outcome = CrossTransfer.carry(file("notes.txt", 5), phone, server, "root")

        assertFalse(outcome.copied)
        assertNull(outcome.landedAs)
        assertEquals(TransferProblem.DID_NOT_ARRIVE, outcome.problem)
        assertTrue(outcome.said.orEmpty().startsWith("notes.txt:"))
    }

    @Test
    fun `a short arrival is reported as short and not counted as copied`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("notes.txt", "hi")

        val outcome = CrossTransfer.carry(file("notes.txt", 500), phone, server, "root")

        assertFalse(outcome.copied)
        assertNull(outcome.landedAs)
        assertEquals(TransferProblem.SHORT_COPY, outcome.problem)
        assertEquals(500L, outcome.expected)
        assertTrue(server.names().isEmpty())
    }

    @Test
    fun `progress is reported while the file is carried`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        val body = "x".repeat(200_000)
        phone.put("big.bin", body)
        val seen = mutableListOf<Long>()

        val outcome = CrossTransfer.carry(
            file = file("big.bin", body.length.toLong()),
            from = phone,
            to = server,
            intoFolderId = "root",
            onProgress = { copied, _ -> seen += copied },
        )

        assertTrue(outcome.copied)
        assertTrue(seen.size >= 3)
        assertEquals(0L, seen.first())
        assertEquals(body.length.toLong(), seen.last())
        assertEquals(seen.sorted(), seen)
    }

    @Test
    fun `a stopped transfer leaves nothing half-written behind`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("big.bin", "x".repeat(200_000))

        var stopped = false
        val job = launch {
            CrossTransfer.carry(
                file = file("big.bin", 200_000),
                from = phone,
                to = server,
                intoFolderId = "root",
                onProgress = { copied, _ ->
                    if (copied > 0 && !stopped) {
                        stopped = true
                        throw CancellationException("stopped")
                    }
                },
            )
        }
        job.join()

        assertTrue(stopped)
        assertTrue(server.names().isEmpty())
    }

    @Test
    fun `a failed carry takes its partial file away`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("notes.txt", "hello")

        val outcome = CrossTransfer.carry(
            file = file("notes.txt", 500),
            from = phone,
            to = server,
            intoFolderId = "root",
        )

        assertFalse(outcome.copied)
        assertTrue(server.names().isEmpty())
    }


    @Test
    fun `on a server, a differently-cased name is a different file`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp:one")
        phone.put("file.txt", "new")
        server.put("File.txt", "old")

        val outcome = CrossTransfer.carry(file("file.txt", 3), phone, server, "root")

        assertTrue(outcome.copied)
        assertEquals("file.txt", outcome.landedAs)
        assertEquals("old", server.body("File.txt"))
        assertEquals("new", server.body("file.txt"))
    }

    @Test
    fun `replacing does not delete the old file before the new one can be read`() =
        runBlocking {
            val phone = MapProvider(failRead = true)
            val server = MapProvider("sftp")
            phone.put("notes.txt", "new")
            server.put("notes.txt", "old")

            val outcome = CrossTransfer.carry(
                file("notes.txt", 3),
                phone,
                server,
                "root",
                ConflictPolicy.REPLACE,
            )

            assertFalse(outcome.copied)
            assertEquals("old", server.body("notes.txt"))
        }

    @Test
    fun `a file that grew since it was listed is not a short copy`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("notes.txt", "longer than listed")

        val outcome = CrossTransfer.carry(file("notes.txt", 2), phone, server, "root")

        assertTrue(outcome.copied)
        assertEquals("longer than listed", server.body("notes.txt"))
    }

    @Test
    fun `a name that would escape the folder is refused`() = runBlocking {
        val phone = MapProvider()
        val server = MapProvider("sftp")
        phone.put("../evil.txt", "x")

        val outcome = CrossTransfer.carry(file("../evil.txt", 1), phone, server, "root")

        assertFalse(outcome.copied)
        assertTrue(server.names().isEmpty())
    }
}
