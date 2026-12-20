package com.engemaa.fileflow.core.index

import com.engemaa.fileflow.core.model.SearchNote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `a hit that is gone says so instead of opening into an error`() {
        assertEquals(RevalidationVerdict.PRESENT, IndexRevalidation.verdict(true))
        assertEquals(RevalidationVerdict.GONE, IndexRevalidation.verdict(false))
    }

    @Test
    fun `a smart scan asks the newest build first and skips groups never built`() {
        val old = IndexGroup(id = "a", name = "Old", state = IndexState(builtAt = 100L, entries = 1))
        val fresh = IndexGroup(id = "b", name = "Fresh", state = IndexState(builtAt = 900L, entries = 1))
        val never = IndexGroup(id = "c", name = "Never")

        assertEquals(listOf("b", "a"), IndexSearchRules.order(listOf(old, fresh, never)).map { it.id })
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

        // One group: its name and its own age.
        val single = IndexSearchRules.note(listOf(one)) as SearchNote.FromOneGroup
        assertEquals("Python files", single.groupName)
        assertEquals(120, single.age.entries)
        assertEquals(now - 2 * hour, single.age.builtAt)

        // Several: how many answered, and the age of the newest build among them.
        val many = IndexSearchRules.note(listOf(one, two)) as SearchNote.FromNewest
        assertEquals(2, many.groups)
        assertEquals(9, many.age.entries)

        // Nothing asked is nothing to say.
        assertNull(IndexSearchRules.note(emptyList()))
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
    fun `every so many hours is the number he typed`() {
        val now = 1_700_000_000_000L
        val hour = 60 * 60 * 1000L
        val everyThree = IndexGroup(
            id = "h",
            name = "Every three hours",
            updateMode = IndexUpdateMode.AUTOMATIC,
            frequency = IndexFrequency.HOURLY,
            every = 3,
            state = IndexState(builtAt = now - 2 * hour, entries = 1),
        )

        // Two hours after a build set to every three is not due; the number is the period.
        assertTrue("not due before the third hour", !everyThree.due(now))
        assertTrue("due once three hours have gone", everyThree.due(now + hour))
    }

    @Test
    fun `opening a folder rebuilds only the groups that watch that folder`() {
        val now = 1_700_000_000_000L
        fun group(id: String, frequency: IndexFrequency, folder: String, mode: IndexUpdateMode = IndexUpdateMode.AUTOMATIC) =
            IndexGroup(
                id = id,
                name = id,
                scope = IndexScope(
                    kind = IndexScopeKind.FOLDER,
                    folders = listOf(IndexFolder(id = folder, path = folder)),
                ),
                updateMode = mode,
                frequency = frequency,
                state = IndexState(builtAt = now, entries = 1),
            )

        val groups = listOf(
            group("watching", IndexFrequency.ON_FOLDER_OPEN, "folder-a"),
            group("elsewhere", IndexFrequency.ON_FOLDER_OPEN, "folder-b"),
            group("by-the-clock", IndexFrequency.DAILY, "folder-a"),
            group("manual", IndexFrequency.ON_FOLDER_OPEN, "folder-a", IndexUpdateMode.MANUAL),
        )

        val due = IndexRebuildRules.dueOnFolderOpen(groups, "folder-a", now)

        assertEquals(listOf("watching"), due.map { it.id })
        // A folder-open group is never rebuilt by the clock: that is what it asked for.
        assertEquals(emptyList<String>(), IndexRebuildRules.dueOnClock(groups, now).map { it.id })
    }

    @Test
    fun `a group needs a name that is not blank and not taken`() {
        val existing = listOf(IndexGroup(id = "a", name = "Python files"))

        assertEquals(IndexGroupRules.NameProblem.BLANK, IndexGroupRules.nameProblem("   ", existing))
        assertEquals(
            IndexGroupRules.NameProblem.TAKEN,
            IndexGroupRules.nameProblem("python files", existing),
        )
        assertEquals(
            IndexGroupRules.NameProblem.TOO_LONG,
            IndexGroupRules.nameProblem("x".repeat(41), existing),
        )
        assertEquals(null, IndexGroupRules.nameProblem("python files", existing, ignoreId = "a"))
        assertEquals(null, IndexGroupRules.nameProblem("Photos", existing))
    }

    @Test
    fun `a new group gets the first free number`() {
        // The rule counts and the caller says how a number becomes a name, so the same rule
        // serves whatever language the name is made in.
        val nameOf: (Int) -> String = { "Index " + it }
        assertEquals(1, IndexGroupRules.nextNumber(emptyList(), nameOf))
        assertEquals(
            3,
            IndexGroupRules.nextNumber(
                listOf(IndexGroup(id = "a", name = "Index 1"), IndexGroup(id = "b", name = "Index 2")),
                nameOf,
            ),
        )
        assertEquals(
            2,
            IndexGroupRules.nextNumber(listOf(IndexGroup(id = "a", name = "فهرس 1"))) { "فهرس " + it },
        )
    }

}
