package com.engemaa.fileflow.core.operations

import com.engemaa.fileflow.core.model.SearchSummary
import com.engemaa.fileflow.core.model.StorageFile
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileSearchEngineTest {

    private val provider = InMemoryStorageProvider()
    private val root = InMemoryStorageProvider.ROOT_ID

    private fun buildTree() {
        val docs = provider.addFolder(root, "Documents")
        provider.addFile(docs.id, "report-2026.pdf", "pdf")
        provider.addFile(docs.id, "notes.txt", "notes")
        val nested = provider.addFolder(docs.id, "Reports")
        provider.addFile(nested.id, "report-draft.pdf", "draft")
        val media = provider.addFolder(root, "Media")
        provider.addFile(media.id, "holiday.jpg", "jpg")
    }

    @Test
    fun `a match is found in a nested folder and reports where it was`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider).search(root, "Internal storage", "report")

        assertFalse(outcome.stoppedEarly)
        assertEquals(
            listOf("report-2026.pdf", "Reports", "report-draft.pdf"),
            outcome.hits.map { it.file.name },
        )
        assertEquals(
            listOf(
                "Internal storage / Documents",
                "Internal storage / Documents",
                "Internal storage / Documents / Reports",
            ),
            outcome.hits.map { it.folderPath },
        )
    }

    @Test
    fun `a full scan reaches a folder the nearby scan stops short of`() = runTest {
        // Twelve levels down, which the nearby limits (eight) never reach: this is the
        // difference a third mode exists for.
        var parent = root
        for (level in 1..12) {
            parent = provider.addFolder(parent, "level" + level).id
        }
        provider.addFile(parent, "buried-report.pdf", "deep")

        val nearby = FileSearchEngine(provider).search(root, "Internal storage", "buried")
        assertEquals("the nearby scan does not go that deep", emptyList<String>(), nearby.hits.map { it.file.name })
        assertTrue("and it says it stopped rather than that nothing is there", nearby.stoppedEarly)

        // The full scan's own limits: deep enough for a real device tree, and it says how
        // much of it it looked at.
        val full = FileSearchEngine(
            provider,
            SearchLimits(maxDepth = 64, maxEntries = 200_000, maxResults = 2000),
        ).search(root, "Internal storage", "buried")

        assertEquals(listOf("buried-report.pdf"), full.hits.map { it.file.name })
        assertFalse("a full scan that finished does not claim to have stopped", full.stoppedEarly)
        assertTrue("it reports what it looked at", full.scanned > 0)
    }

    @Test
    fun `matching ignores case`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider).search(root, "Internal storage", "HOLIDAY")

        assertEquals(listOf("holiday.jpg"), outcome.hits.map { it.file.name })
    }

    @Test
    fun `a query with no match scans and reports zero`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider).search(root, "Internal storage", "nothing-like-this")

        assertTrue(outcome.hits.isEmpty())
        assertEquals(7, outcome.scanned)
        assertEquals(
            SearchSummary.LiveScan(hits = 0, scanned = 7, stoppedEarly = false),
            outcome.summary(),
        )
    }

    @Test
    fun `the count line is singular for one`() {
        val one = SearchOutcome(
            query = "a",
            hits = listOf(SearchHit(StorageFile("1", "a.txt", "root", false, 1, 0, null, "test"), "root")),
            scanned = 1,
            stoppedEarly = false,
        )
        assertEquals(SearchSummary.LiveScan(hits = 1, scanned = 1), one.summary())

        val none = one.copy(hits = emptyList(), scanned = 2)
        assertEquals(SearchSummary.LiveScan(hits = 0, scanned = 2), none.summary())
    }

    @Test
    fun `an empty query does nothing`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider).search(root, "Internal storage", "   ")

        assertTrue(outcome.hits.isEmpty())
        assertEquals(0, outcome.scanned)
    }

    @Test
    fun `the entry limit stops the scan`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider, SearchLimits(maxEntries = 3))
            .search(root, "Internal storage", "report")

        assertTrue(outcome.stoppedEarly)
        assertTrue(outcome.scanned <= 4)
    }

    @Test
    fun `the result limit stops the scan`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider, SearchLimits(maxResults = 1))
            .search(root, "Internal storage", "report")

        assertEquals(1, outcome.hits.size)
        assertTrue(outcome.stoppedEarly)
    }

    @Test
    fun `the depth limit stops the scan`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider, SearchLimits(maxDepth = 1))
            .search(root, "Internal storage", "report")

        assertTrue(outcome.hits.isEmpty())
        assertTrue(outcome.stoppedEarly)
    }

    @Test
    fun `folders match too`() = runTest {
        buildTree()

        val outcome = FileSearchEngine(provider).search(root, "Internal storage", "medi")

        assertEquals(listOf("Media"), outcome.hits.map { it.file.name })
        assertTrue(outcome.hits.first().file.isDirectory)
    }

    @Test
    fun `progress is reported at the end of a scan`() = runTest {
        buildTree()
        val progress = mutableListOf<Int>()

        FileSearchEngine(provider).search(root, "Internal storage", "report") { progress += it }

        assertTrue(progress.isNotEmpty())
        assertEquals(7, progress.last())
    }
}
