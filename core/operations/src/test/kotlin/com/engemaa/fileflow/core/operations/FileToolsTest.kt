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

        assertEquals(listOf("empty", "child"), scan.folders.map { it.name })
        assertTrue(empty.id in scan.folders.map { it.id })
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

        val scan = tools.largestFiles(root, limit = 2)

        assertEquals(listOf("huge.txt", "big.txt"), scan.files.map { it.name })
        assertFalse(scan.truncated)
    }

    @Test
    fun `the largest file scan reports when it ran out of budget`() = runTest {
        repeat(4) { index -> provider.addFile(root, "file-$index.txt", "x") }

        val scan = tools.largestFiles(root, limit = 10, maxEntries = 2)

        assertTrue(scan.truncated)
        assertTrue(scan.entriesSeen >= 2)
    }
}
