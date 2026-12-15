package com.engemaa.fileflow.core.index

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexTest {

    private fun entry(
        name: String = "report.txt",
        folderId: String = "folder-a",
        path: String = "Documents/" + name,
        isDirectory: Boolean = false,
        size: Long = 10L,
        modifiedAt: Long? = 1_000L,
    ) = IndexEntry(
        fileId = "id-" + name,
        providerId = "filesystem",
        name = name,
        folderId = folderId,
        path = path,
        isDirectory = isDirectory,
        sizeBytes = size,
        modifiedAt = modifiedAt,
    )

    @Test
    fun `a name match is a case-insensitive substring`() {
        val query = IndexQuery(text = "REPORT")

        assertTrue(query.matches(entry(name = "annual-report-2026.txt")))
        assertFalse(query.matches(entry(name = "notes.txt")))
    }

    @Test
    fun `an extension filter narrows the match, and alone it lists a kind`() {
        val filter = IndexQuery(text = "", extensions = setOf("txt"))

        assertTrue(filter.matches(entry(name = "notes.txt")))
        assertFalse(filter.matches(entry(name = "photo.jpg")))
        assertFalse(filter.matches(entry(name = "folder.txt", isDirectory = true)))
    }

    @Test
    fun `a query can leave folders out`() {
        val query = IndexQuery(text = "docs", includeDirectories = false)

        assertFalse(query.matches(entry(name = "docs", isDirectory = true)))
        assertTrue(query.matches(entry(name = "docs", isDirectory = false)))
    }

    @Test
    fun `everything covers every entry`() {
        val scope = IndexScope(kind = IndexScopeKind.EVERYTHING)

        assertTrue(scope.covers(entry(name = "anything.bin")))
        assertTrue(scope.covers(entry(name = "deep", path = "a/b/c/deep", isDirectory = true)))
    }

    @Test
    fun `a folder covers itself and what is under it, and nothing else`() {
        val scope = IndexScope(
            kind = IndexScopeKind.FOLDER,
            folders = listOf(IndexFolder(id = "folder-a", path = "Documents")),
        )

        assertTrue(scope.covers(entry(name = "here.txt", folderId = "folder-a")))
        assertTrue(scope.covers(entry(name = "deeper.txt", folderId = "other", path = "Documents/sub/deeper.txt")))
        assertFalse(scope.covers(entry(name = "elsewhere.txt", folderId = "other", path = "Pictures/elsewhere.txt")))
    }

    @Test
    fun `a group can cover more than one folder, which is the case he described`() {
        val scope = IndexScope(
            kind = IndexScopeKind.FOLDER,
            folders = listOf(
                IndexFolder(id = "one", path = "Folder 1"),
                IndexFolder(id = "two", path = "Folder 2"),
            ),
        )

        assertTrue(scope.covers(entry(name = "a.txt", folderId = "one", path = "Folder 1/a.txt")))
        assertTrue(scope.covers(entry(name = "b.txt", folderId = "x", path = "Folder 2/deep/b.txt")))
        assertFalse(scope.covers(entry(name = "c.txt", folderId = "three", path = "Folder 3/c.txt")))
        assertEquals("2 folders", scope.describe())
        assertEquals("Documents", IndexScope(
            kind = IndexScopeKind.FOLDER,
            folders = listOf(IndexFolder(id = "d", path = "Docs/Documents")),
        ).describe())
        assertEquals("No folder chosen yet", IndexScope(kind = IndexScopeKind.FOLDER).describe())
    }

    @Test
    fun `the folders a group covers survive being written down and read back`() {
        val scope = IndexScope(
            kind = IndexScopeKind.FOLDER,
            folders = listOf(
                IndexFolder(id = "content://tree/1", path = "Folder 1", name = "Folder 1"),
                IndexFolder(id = "content://tree/2", path = "Folder 2/inner", name = "inner"),
            ),
        )

        assertEquals(scope.folders, IndexScope.decodeFolders(scope.encodeFolders()))
        assertEquals(emptyList<IndexFolder>(), IndexScope.decodeFolders(null))
        assertEquals(emptyList<IndexFolder>(), IndexScope.decodeFolders(""))
    }

    @Test
    fun `an extension scope only covers files of those extensions`() {
        val scope = IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("pdf", "epub"))

        assertTrue(scope.covers(entry(name = "book.pdf")))
        assertFalse(scope.covers(entry(name = "book.txt")))
        assertFalse(scope.covers(entry(name = "books", isDirectory = true)))
    }

    @Test
    fun `a scope says what it covers in words`() {
        assertEquals(
            "Everything the app can reach",
            IndexScope(kind = IndexScopeKind.EVERYTHING).describe(),
        )
        assertEquals(
            "Only .epub, .pdf",
            IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("pdf", "epub")).describe(),
        )
    }

    @Test
    fun `an automatic group is due when its period has passed`() {
        val daily = IndexGroup(
            id = "g1",
            name = "Everything",
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.DAILY,
        )
        val built = daily.copy(state = IndexState(builtAt = 1_000_000L, entries = 10))

        assertTrue("nothing built yet is always due", daily.due(1_000_000L))
        assertFalse(built.due(1_000_000L + 60_000L))
        assertTrue(built.due(1_000_000L + IndexFrequency.DAILY.millis))
    }

    @Test
    fun `a manual group and one that rebuilds on opening are never due by the clock`() {
        val manual = IndexGroup(id = "g1", name = "Manual", state = IndexState(builtAt = 1L))
        val onOpen = IndexGroup(
            id = "g2",
            name = "On open",
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.ON_OPEN,
            state = IndexState(builtAt = 1L),
        )

        assertFalse(manual.due(Long.MAX_VALUE / 2))
        assertFalse(onOpen.due(Long.MAX_VALUE / 2))
    }

    @Test
    fun `the line above the results says how old the index is`() {
        val now = 10L * 24L * 60L * 60L * 1000L
        val hour = 60L * 60L * 1000L

        assertEquals("No index yet", IndexState().describe(now))
        assertEquals("42 items, built a moment ago", IndexState(builtAt = now - 1000L, entries = 42).describe(now))
        assertEquals("42 items, built 2 hours ago", IndexState(builtAt = now - 2 * hour, entries = 42).describe(now))
        assertEquals("7 items, built 3 days ago", IndexState(builtAt = now - 3 * 24 * hour, entries = 7).describe(now))
    }

    @Test
    fun `a hit that is gone says so instead of opening into an error`() {
        assertEquals("Still there", IndexRevalidation.verdict(true))
        assertTrue(IndexRevalidation.verdict(false).contains("Gone"))
    }

    @Test
    fun `each search mode names itself, because the results have to say which ran`() {
        assertEquals("Smart scan", SearchMode.SMART.label)
        assertEquals("Scan in", SearchMode.IN_GROUP.label)
    }

    @Test
    fun `a smart scan asks the newest build first and skips groups never built`() {
        val old = IndexGroup(id = "a", name = "Old", state = IndexState(builtAt = 100L, entries = 1))
        val fresh = IndexGroup(id = "b", name = "Fresh", state = IndexState(builtAt = 900L, entries = 1))
        val never = IndexGroup(id = "c", name = "Never")

        assertEquals(listOf("b", "a"), IndexSearchRules.order(listOf(old, fresh, never)).map { it.id })
    }

    @Test
    fun `a smart scan counts matches across the indexes`() {
        assertEquals("1 match in the index", IndexSearchRules.acrossGroups(1, 1))
        assertEquals("7 matches in the 2 indexes", IndexSearchRules.acrossGroups(7, 2))
        assertEquals("No matches in the 2 indexes", IndexSearchRules.acrossGroups(0, 2))
    }

    @Test
    fun `a search inside one group counts matches in that group by name`() {
        val python = IndexGroup(id = "p", name = "Python files")

        assertEquals("3 matches in Python files", IndexSearchRules.inGroup(3, python))
        assertEquals("No matches in Python files", IndexSearchRules.inGroup(0, python))
    }

    @Test
    fun `the note says which indexes answered and how old the newest is`() {
        val now = 10L * 24L * 60L * 60L * 1000L
        val hour = 60L * 60L * 1000L
        val one = IndexGroup(
            id = "a",
            name = "Python files",
            state = IndexState(builtAt = now - 2 * hour, entries = 120),
        )
        val two = one.copy(id = "b", name = "Folders", state = IndexState(builtAt = now - hour, entries = 9))

        assertEquals("From Python files: 120 items, built 2 hours ago", IndexSearchRules.acrossGroupsNote(listOf(one), now))
        assertEquals(
            "From 2 indexes, the newest 9 items, built 1 hour ago",
            IndexSearchRules.acrossGroupsNote(listOf(one, two), now),
        )
        assertEquals(
            "From Python files: 120 items, built 2 hours ago",
            IndexSearchRules.inGroupNote(one, now),
        )
        assertTrue(IndexSearchRules.FELL_BACK.contains("live scan"))
    }

    @Test
    fun `opening the app rebuilds the automatic groups that are due, and nothing else`() {
        val now = 10L * 24L * 60L * 60L * 1000L
        val day = IndexFrequency.DAILY.millis
        val manual = IndexGroup(
            id = "m",
            name = "Manual",
            updateMode = IndexUpdateMode.MANUAL,
            state = IndexState(builtAt = now - 100 * day, entries = 1),
        )
        val onOpen = IndexGroup(
            id = "o",
            name = "On open",
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.ON_OPEN,
            state = IndexState(builtAt = now, entries = 1),
        )
        val stale = IndexGroup(
            id = "s",
            name = "Stale",
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.DAILY,
            state = IndexState(builtAt = now - 2 * day, entries = 1),
        )
        val fresh = stale.copy(id = "f", name = "Fresh", state = IndexState(builtAt = now, entries = 1))

        val due = IndexRebuildRules.dueOnOpen(listOf(manual, onOpen, stale, fresh), now)

        assertEquals(listOf("o", "s"), due.map { it.id })
    }

    @Test
    fun `the clock rebuilds the stale automatic groups and nothing else`() {
        val now = 1_700_000_000_000L
        val day = 24 * 60 * 60 * 1000L
        val manual = IndexGroup(
            id = "m",
            name = "Manual",
            updateMode = IndexUpdateMode.MANUAL,
            state = IndexState(builtAt = now - 100 * day, entries = 1),
        )
        val onOpen = IndexGroup(
            id = "o",
            name = "On open",
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.ON_OPEN,
            state = IndexState(builtAt = now - 100 * day, entries = 1),
        )
        val stale = IndexGroup(
            id = "s",
            name = "Stale",
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.DAILY,
            state = IndexState(builtAt = now - 2 * day, entries = 1),
        )
        val fresh = stale.copy(id = "f", name = "Fresh", state = IndexState(builtAt = now, entries = 1))

        val due = IndexRebuildRules.dueOnClock(listOf(manual, onOpen, stale, fresh), now)

        // A manual group is his to run; one set to "when the app opens" means exactly that,
        // and a clock that rebuilt it would make the choice meaningless.
        assertEquals(listOf("s"), due.map { it.id })
    }

    @Test
    fun `a group needs a name that is not blank and not taken`() {
        val existing = listOf(IndexGroup(id = "a", name = "Python files"))

        assertEquals("Give the index a name", IndexGroupRules.nameProblem("   ", existing))
        assertEquals(
            "There is already an index called python files",
            IndexGroupRules.nameProblem("python files", existing),
        )
        assertEquals(null, IndexGroupRules.nameProblem("python files", existing, ignoreId = "a"))
        assertEquals(null, IndexGroupRules.nameProblem("Photos", existing))
    }

    @Test
    fun `a new group gets the first free number`() {
        assertEquals("Index 1", IndexGroupRules.nextName(emptyList()))
        assertEquals(
            "Index 3",
            IndexGroupRules.nextName(
                listOf(IndexGroup(id = "a", name = "Index 1"), IndexGroup(id = "b", name = "Index 2")),
            ),
        )
    }

    @Test
    fun `a group says what it covers and when it rebuilds`() {
        val manual = IndexGroup(
            id = "a",
            name = "Python files",
            scope = IndexScope(kind = IndexScopeKind.EXTENSIONS, extensions = setOf("py")),
        )
        val automatic = manual.copy(
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.WEEKLY,
        )

        assertEquals("Only .py, rebuilt only when I ask", manual.describe())
        assertEquals("Only .py, rebuilt every week", automatic.describe())
    }
}
