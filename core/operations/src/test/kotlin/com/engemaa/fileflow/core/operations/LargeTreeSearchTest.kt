package com.engemaa.fileflow.core.operations

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What a search costs on a folder that is not small.
 *
 * The PRD asks for a storage that can hold thousands of entries in one folder and
 * a deep tree, and nothing measured it. These are not tight benchmarks: they are a
 * floor that says the search does not fall off a cliff, with the numbers printed
 * so a change that makes it ten times slower is visible in the log.
 */
class LargeTreeSearchTest {

    private val provider = InMemoryStorageProvider()
    private val root = InMemoryStorageProvider.ROOT_ID

    /** One folder holding [count] files, which is what a camera or download folder looks like. */
    private fun wideFolder(count: Int): String {
        val folder = provider.addFolder(root, "Wide")
        repeat(count) { index -> provider.addFile(folder.id, "photo-$index.jpg", "x") }
        return folder.id
    }

    /** A chain [depth] folders deep, with one file in each. */
    private fun deepTree(depth: Int): String {
        var parent = provider.addFolder(root, "Deep").id
        val top = parent
        repeat(depth) { level ->
            provider.addFile(parent, "level-$level.txt", "x")
            parent = provider.addFolder(parent, "level-$level").id
        }
        provider.addFile(parent, "bottom.txt", "x")
        return top
    }

    private suspend fun <T> timed(label: String, block: suspend () -> T): Pair<T, Long> {
        val started = System.nanoTime()
        val value = block()
        val millis = (System.nanoTime() - started) / 1_000_000
        println("[perf] $label took " + millis + " ms")
        return value to millis
    }

    @Test
    fun `a search in a folder of five thousand entries stays quick`() = runTest {
        val folder = wideFolder(5_000)

        val (outcome, millis) = timed("search 5,000 entries") {
            FileSearchEngine(provider).search(folder, "Wide", "photo-4999")
        }

        assertEquals(1, outcome.hits.size)
        assertEquals(5_000, outcome.scanned)
        assertTrue("a 5,000 entry search took " + millis + " ms", millis < 2_000)
    }

    @Test
    fun `a search that finds nothing still finishes over a wide folder`() = runTest {
        val folder = wideFolder(5_000)

        val (outcome, millis) = timed("search 5,000 entries, no match") {
            FileSearchEngine(provider).search(folder, "Wide", "nothing-like-this")
        }

        assertEquals(0, outcome.hits.size)
        assertTrue("a 5,000 entry miss took " + millis + " ms", millis < 2_000)
    }

    @Test
    fun `a deep tree is walked to its bottom`() = runTest {
        val top = deepTree(40)

        val (outcome, millis) = timed("search a 40 level deep tree") {
            FileSearchEngine(
                provider,
                SearchLimits(maxDepth = 64, maxEntries = 10_000, maxResults = 100),
            ).search(top, "Deep", "bottom.txt")
        }

        assertEquals(1, outcome.hits.size)
        assertTrue("a 40 level search took " + millis + " ms", millis < 2_000)
    }

    @Test
    fun `the default limits stop a tree that is deeper than they allow`() = runTest {
        val top = deepTree(40)

        val outcome = FileSearchEngine(provider).search(top, "Deep", "bottom.txt")

        assertTrue(outcome.stoppedEarly)
        assertEquals(0, outcome.hits.size)
    }
}
