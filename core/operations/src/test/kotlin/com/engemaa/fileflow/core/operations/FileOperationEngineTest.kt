package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.OperationKind
import com.engemaa.fileflow.core.model.ConflictPolicy
import com.engemaa.fileflow.core.model.ItemStatus
import com.engemaa.fileflow.core.model.TransferProgress
import com.engemaa.fileflow.core.storage.StorageErrorKind
import com.engemaa.fileflow.core.storage.StorageException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FileOperationEngineTest {

    private val provider = InMemoryStorageProvider()
    private val engine = FileOperationEngine(provider, Dispatchers.Unconfined)
    private val root = InMemoryStorageProvider.ROOT_ID

    @Test
    fun `copy writes the file content to the destination`() = runTest {
        val source = provider.addFile(root, "notes.txt", "hello")
        val destination = provider.addFolder(root, "dest")

        val report = engine.copy(listOf(source), destination.id)

        assertTrue(report.isFullSuccess)
        assertEquals("hello", provider.contentOf(provider.idOf(destination.id, "notes.txt")))
    }

    @Test
    fun `copy keeps the source untouched`() = runTest {
        val source = provider.addFile(root, "notes.txt", "hello")
        val destination = provider.addFolder(root, "dest")

        engine.copy(listOf(source), destination.id)

        assertTrue(provider.exists(source.id))
    }

    @Test
    fun `copy skips an item whose name is taken`() = runTest {
        val source = provider.addFile(root, "notes.txt", "new")
        val destination = provider.addFolder(root, "dest")
        provider.addFile(destination.id, "notes.txt", "old")

        val report = engine.copy(listOf(source), destination.id, ConflictPolicy.SKIP)

        assertEquals(1, report.skipped)
        assertEquals("old", provider.contentOf(provider.idOf(destination.id, "notes.txt")))
    }

    @Test
    fun `copy renames an item whose name is taken`() = runTest {
        val source = provider.addFile(root, "notes.txt", "new")
        val destination = provider.addFolder(root, "dest")
        provider.addFile(destination.id, "notes.txt", "old")

        val report = engine.copy(listOf(source), destination.id, ConflictPolicy.RENAME)

        assertEquals(ItemStatus.RENAMED, report.items.single().status)
        assertEquals("new", provider.contentOf(provider.idOf(destination.id, "notes (1).txt")))
        assertEquals("old", provider.contentOf(provider.idOf(destination.id, "notes.txt")))
    }

    @Test
    fun `copy replaces an item whose name is taken`() = runTest {
        val source = provider.addFile(root, "notes.txt", "new")
        val destination = provider.addFolder(root, "dest")
        provider.addFile(destination.id, "notes.txt", "old")

        val report = engine.copy(listOf(source), destination.id, ConflictPolicy.REPLACE)

        assertEquals(1, report.succeeded)
        assertEquals(listOf("notes.txt"), provider.childNames(destination.id))
        assertEquals("new", provider.contentOf(provider.idOf(destination.id, "notes.txt")))
    }

    @Test
    fun `copy of a folder copies everything inside it`() = runTest {
        val folder = provider.addFolder(root, "project")
        provider.addFile(folder.id, "readme.md", "content")
        val inner = provider.addFolder(folder.id, "src")
        provider.addFile(inner.id, "main.kt", "fun main() {}")
        val destination = provider.addFolder(root, "dest")

        val report = engine.copy(listOf(folder), destination.id)

        assertTrue(report.isFullSuccess)
        val copied = provider.idOf(destination.id, "project")
        assertEquals("content", provider.contentOf(provider.idOf(copied, "readme.md")))
        val copiedInner = provider.idOf(copied, "src")
        assertEquals("fun main() {}", provider.contentOf(provider.idOf(copiedInner, "main.kt")))
    }

    @Test
    fun `move deletes the source only after the copy works`() = runTest {
        val source = provider.addFile(root, "notes.txt", "hello")
        val destination = provider.addFolder(root, "dest")

        val report = engine.move(listOf(source), destination.id)

        assertTrue(report.isFullSuccess)
        assertFalse(provider.exists(source.id))
        assertEquals("hello", provider.contentOf(provider.idOf(destination.id, "notes.txt")))
    }

    @Test
    fun `move keeps the source when the copy fails`() = runTest {
        val source = provider.addFile(root, "notes.txt", "hello")
        val destination = provider.addFolder(root, "dest")
        provider.failWrites = true

        val report = engine.move(listOf(source), destination.id)

        assertEquals(1, report.failed)
        assertTrue(provider.exists(source.id))
    }

    @Test
    fun `move into the same folder is skipped`() = runTest {
        val source = provider.addFile(root, "notes.txt", "hello")

        val report = engine.move(listOf(source), root)

        assertEquals(1, report.skipped)
        assertTrue(provider.exists(source.id))
    }

    @Test
    fun `delete removes a folder with everything inside`() = runTest {
        val folder = provider.addFolder(root, "project")
        val child = provider.addFile(folder.id, "readme.md", "content")

        val report = engine.delete(listOf(folder))

        assertTrue(report.isFullSuccess)
        assertFalse(provider.exists(folder.id))
        assertFalse(provider.exists(child.id))
    }

    @Test
    fun `createFolder rejects a name with a separator`() {
        val error = assertThrows(StorageException::class.java) {
            runBlocking { engine.createFolder(root, "a/b") }
        }
        assertEquals(StorageErrorKind.INVALID_NAME, error.kind)
    }

    @Test
    fun `createFolder rejects a name that is taken`() {
        provider.addFolder(root, "project")
        val error = assertThrows(StorageException::class.java) {
            runBlocking { engine.createFolder(root, "Project") }
        }
        assertEquals(StorageErrorKind.NAME_CONFLICT, error.kind)
    }

    @Test
    fun `createFile makes an empty file with the name it was given`() = runTest {
        val created = engine.createFile(root, "notes.txt")

        assertEquals("notes.txt", created.name)
        assertFalse(created.isDirectory)
        assertEquals("", provider.contentOf(created.id))
        assertEquals(listOf("notes.txt"), provider.childNames(root))
    }

    @Test
    fun `createFile asks for the type that matches the extension`() = runTest {
        engine.createFile(root, "notes.txt")
        assertEquals("text/plain", provider.lastWriteMimeType)

        engine.createFile(root, "data.json")
        assertEquals("application/json", provider.lastWriteMimeType)
    }

    @Test
    fun `createFile rejects a name with a separator`() {
        val error = assertThrows(StorageException::class.java) {
            runBlocking { engine.createFile(root, "a/b.txt") }
        }
        assertEquals(StorageErrorKind.INVALID_NAME, error.kind)
    }

    @Test
    fun `createFile rejects a name that is taken`() {
        provider.addFile(root, "notes.txt", "hello")
        val error = assertThrows(StorageException::class.java) {
            runBlocking { engine.createFile(root, "Notes.txt") }
        }
        assertEquals(StorageErrorKind.NAME_CONFLICT, error.kind)
    }

    @Test
    fun `rename rejects a name that is taken`() {
        provider.addFile(root, "a.txt", "a")
        val target = provider.addFile(root, "b.txt", "b")
        val error = assertThrows(StorageException::class.java) {
            runBlocking { engine.rename(target, "a.txt") }
        }
        assertEquals(StorageErrorKind.NAME_CONFLICT, error.kind)
    }

    @Test
    fun `a partly failed batch is reported as partly failed`() = runTest {
        val good = provider.addFile(root, "good.txt", "ok")
        val bad = provider.addFile(root, "bad.txt", "no")
        provider.failingReads += bad.id
        val destination = provider.addFolder(root, "dest")

        val report = engine.copy(listOf(good, bad), destination.id)

        assertEquals(1, report.succeeded)
        assertEquals(1, report.failed)
        assertTrue(report.hasPartialFailure)
        assertFalse(report.isFullSuccess)
        assertEquals(OperationKind.COPY, report.kind)
        assertEquals(1, report.succeeded)
        assertEquals(1, report.failed)
    }

    @Test
    fun `progress reports the bytes actually copied`() = runTest {
        val content = "x".repeat(200_000)
        val source = provider.addFile(root, "big.bin", content)
        val destination = provider.addFolder(root, "dest")
        val events = mutableListOf<TransferProgress>()

        engine.copy(listOf(source), destination.id, onProgress = { events += it })

        assertEquals(content.length.toLong(), events.last().bytesCopied)
        assertEquals("big.bin", events.last().itemName)
        assertEquals(1, events.last().itemCount)
    }
}
