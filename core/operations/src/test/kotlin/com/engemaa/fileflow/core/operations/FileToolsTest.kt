package com.engemaa.fileflow.core.operations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileToolsTest {

    private val provider = InMemoryStorageProvider()
    private val tools = FileTools(provider, Dispatchers.Unconfined)
    private val root = InMemoryStorageProvider.ROOT_ID

    @Test
    fun `sha256 matches the known digest of the content`() = runTest {
        val file = provider.addFile(root, "abc.txt", "abc")

        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            tools.sha256(file.id),
        )
    }

    @Test
    fun `sha256 of an empty file is the empty digest`() = runTest {
        val file = provider.addFile(root, "empty.txt", "")

        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            tools.sha256(file.id),
        )
    }

    @Test
    fun `checksums keep the order they were given`() = runTest {
        val first = provider.addFile(root, "one.txt", "one")
        val second = provider.addFile(root, "two.txt", "two")

        val checksums = tools.checksums(listOf(second, first))

        assertEquals(listOf("two.txt", "one.txt"), checksums.map { it.file.name })
    }

    @Test
    fun `empty folders are found and folders with only empty children are not`() = runTest {
        val withFiles = provider.addFolder(root, "full")
        provider.addFile(withFiles.id, "note.txt", "x")
        val empty = provider.addFolder(root, "empty")
        val parentOfEmpty = provider.addFolder(root, "parent")
        provider.addFolder(parentOfEmpty.id, "child")

        val scan = tools.emptyFolders(root)

        assertEquals(listOf("empty", "child"), scan.folders.map { it.file.name })
        assertTrue(empty.id in scan.folders.map { it.file.id })
        assertFalse(scan.truncated)
    }

    @Test
    fun `the empty folder scan stops at its folder cap and says so`() = runTest {
        val big = provider.addFolder(root, "big")
        repeat(5) { index ->
            val child = provider.addFolder(big.id, "child-$index")
            provider.addFile(child.id, "file.txt", "x")
        }

        val scan = tools.emptyFolders(root, maxFolders = 2)

        assertTrue(scan.truncated)
        assertTrue(scan.foldersSeen <= 3)
    }

    @Test
    fun `largest files come back biggest first and stop at the limit`() = runTest {
        provider.addFile(root, "small.txt", "a")
        provider.addFile(root, "big.txt", "a".repeat(100))
        provider.addFile(root, "medium.txt", "a".repeat(10))
        val nested = provider.addFolder(root, "nested")
        provider.addFile(nested.id, "huge.txt", "a".repeat(500))

        val scan = tools.largestFiles(root, limit = 2, descendants = true)

        assertEquals(listOf("huge.txt", "big.txt"), scan.files.map { it.file.name })
        // The full scan remembers the way down, so a row can say where the file sits.
        assertEquals(listOf("nested"), scan.files.first().trail)
        assertFalse(scan.truncated)
    }

    @Test
    fun `without the full scan only the files in this folder are counted`() = runTest {
        provider.addFile(root, "big.txt", "a".repeat(100))
        val nested = provider.addFolder(root, "nested")
        provider.addFile(nested.id, "huge.txt", "a".repeat(500))

        val scan = tools.largestFiles(root)

        assertEquals(listOf("big.txt"), scan.files.map { it.file.name })
    }

    @Test
    fun `empty files are found with the folders they sit in`() = runTest {
        provider.addFile(root, "full.txt", "words")
        provider.addFile(root, "blank.txt", "")
        val nested = provider.addFolder(root, "nested")
        provider.addFile(nested.id, "also-blank.txt", "")

        val scan = tools.emptyFiles(root)

        assertEquals(
            listOf("blank.txt" to emptyList<String>(), "also-blank.txt" to listOf("nested")),
            scan.files.map { it.file.name to it.trail },
        )
        assertFalse(scan.truncated)
    }

    @Test
    fun `files with the same content are grouped as duplicates`() = runTest {
        provider.addFile(root, "one.txt", "same words")
        provider.addFile(root, "two.txt", "same words")
        provider.addFile(root, "other.txt", "different")

        val scan = tools.duplicates(root)

        assertEquals(1, scan.groups.size)
        assertEquals(
            listOf("one.txt", "two.txt"),
            scan.groups.single().files.map { it.name }.sorted(),
        )
        assertEquals(10L, scan.wastedBytes)
        assertFalse(scan.truncated)
    }

    @Test
    fun `files of the same size but different content are not duplicates`() = runTest {
        provider.addFile(root, "a.txt", "abc")
        provider.addFile(root, "b.txt", "xyz")

        val scan = tools.duplicates(root)

        assertTrue(scan.groups.isEmpty())
        assertEquals(0L, scan.wastedBytes)
    }

    @Test
    fun `empty files are left out of the duplicate scan`() = runTest {
        provider.addFile(root, "empty-one.txt", "")
        provider.addFile(root, "empty-two.txt", "")

        val scan = tools.duplicates(root)

        assertTrue(scan.groups.isEmpty())
    }

    @Test
    fun `the largest waste is listed first`() = runTest {
        provider.addFile(root, "big-a.bin", "x".repeat(100))
        provider.addFile(root, "big-b.bin", "x".repeat(100))
        provider.addFile(root, "small-a.bin", "y")
        provider.addFile(root, "small-b.bin", "y")

        val scan = tools.duplicates(root)

        assertEquals(listOf("big-a.bin", "small-a.bin"), scan.groups.map { it.files.first().name })
    }

    @Test
    fun `a folder's size includes everything inside it`() = runTest {
        val photos = provider.addFolder(root, "Photos")
        provider.addFile(photos.id, "one.bin", "x".repeat(100))
        val nested = provider.addFolder(photos.id, "2024")
        provider.addFile(nested.id, "two.bin", "x".repeat(50))
        val notes = provider.addFolder(root, "Notes")
        provider.addFile(notes.id, "note.txt", "y".repeat(10))

        val scan = tools.folderSizes(root)

        assertEquals(listOf("Photos", "Notes"), scan.folders.map { it.folder.name })
        assertEquals(150L, scan.folders.first().bytes)
        assertEquals(10L, scan.folders.last().bytes)
        assertEquals(160L, scan.totalBytes)
        assertFalse(scan.truncated)
    }

    @Test
    fun `files sitting in the folder itself count in the total but not in a folder`() = runTest {
        provider.addFile(root, "loose.bin", "x".repeat(40))
        val folder = provider.addFolder(root, "kept")
        provider.addFile(folder.id, "inside.bin", "x".repeat(60))

        val scan = tools.folderSizes(root)

        assertEquals(1, scan.folders.size)
        assertEquals(60L, scan.folders.single().bytes)
        assertEquals(100L, scan.totalBytes)
    }

    @Test
    fun `the storage scan stops at its entry cap and says so`() = runTest {
        val folder = provider.addFolder(root, "big")
        repeat(4) { index -> provider.addFile(folder.id, "file-$index.bin", "x") }

        val scan = tools.folderSizes(root, maxEntries = 2)

        assertTrue(scan.truncated)
        assertTrue(scan.entriesSeen >= 2)
    }

    @Test
    fun `the largest file scan reports when it ran out of budget`() = runTest {
        repeat(4) { index -> provider.addFile(root, "file-$index.txt", "x") }

        val scan = tools.largestFiles(root, limit = 10, maxEntries = 2)

        assertTrue(scan.truncated)
        assertTrue(scan.entriesSeen >= 2)
    }
}
