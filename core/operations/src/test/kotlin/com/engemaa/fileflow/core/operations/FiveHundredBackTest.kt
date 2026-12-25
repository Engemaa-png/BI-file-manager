package com.engemaa.fileflow.core.operations

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The document's own exit test for the first phase: undo puts five hundred files back.
 *
 * This is the mechanic an undo is made of, at the level where it can be proved without a
 * phone: every file is moved, what each one was called and where it sat is kept, and putting
 * them back is the same move in the other direction. If five hundred do not come back
 * exactly, a rule that touches a folder has no undo worth offering.
 */
class FiveHundredBackTest {

    private val count = 500
    private val provider = InMemoryStorageProvider()
    private val engine = FileOperationEngine(provider, Dispatchers.Unconfined)
    private val root = InMemoryStorageProvider.ROOT_ID

    @Test
    fun `five hundred files move and come back exactly where they were`() = runBlocking {
        val from = provider.addFolder(root, "Download")
        val to = provider.addFolder(root, "Archive")
        val files = (1..count).map { index ->
            provider.addFile(from.id, "file$index.txt", "contents $index")
        }
        assertEquals(count, provider.list(from.id).size)

        val there = engine.move(files, to.id)
        assertTrue("every file moved", there.isFullSuccess)
        assertEquals("the folder they left is empty", 0, provider.list(from.id).size)
        assertEquals("the folder they went to holds them all", count, provider.list(to.id).size)

        // Put them back, the way an undo does: the same files, the other way round.
        val landed = provider.list(to.id)
        assertEquals(count, landed.size)
        val back = engine.move(landed, from.id)
        assertTrue("every file came back", back.isFullSuccess)
        assertEquals("all of them are back", count, provider.list(from.id).size)
        assertEquals("and none is left behind", 0, provider.list(to.id).size)
        assertEquals(
            "every name is the one it had",
            (1..count).map { "file$it.txt" }.sorted(),
            provider.list(from.id).map { it.name }.sorted(),
        )
        assertEquals(
            "and the contents came with them",
            "contents 1",
            provider.contentOf(provider.idOf(from.id, "file1.txt")),
        )
    }
}
