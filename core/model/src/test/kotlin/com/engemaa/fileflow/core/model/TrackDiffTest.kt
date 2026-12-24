package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Telling a move from a rename from a delete.
 *
 * A directory listing shows the same thing for all three - a name that is not there any more -
 * and his log is only worth having if the line it gets is the true one. These are the cases a
 * phone actually produces, including the ones that made this worth its own rule: a file edited
 * outside the app, a file moved between two tracked folders, and a rename that is only a rename.
 */
class TrackDiffTest {

    private fun file(
        id: String,
        name: String,
        parent: String = "p1",
        sha: String = "sha1",
    ) = TrackEntry(id = id, name = name, parentId = parent, sha = sha)

    private fun folder(id: String = "f1", children: Map<String, TrackEntry>) = TrackSnapshot(
        self = TrackEntry(id = id, name = "Notes", isFolder = true, parentId = "root"),
        inside = children,
    )

    @Test
    fun `the first look is the baseline and says nothing`() {
        val now = folder(children = mapOf("a" to file("a", "a.txt")))
        assertTrue(TrackDiff.between(null, now).isEmpty())
    }

    @Test
    fun `a file edited outside the app is an edit`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt", sha = "one")))
        val after = folder(children = mapOf("a" to file("a", "a.txt", sha = "two")))
        val events = TrackDiff.between(before, after)
        assertEquals(1, events.size)
        assertEquals(TrackChange.EDITED, events[0].change)
        assertEquals("a.txt", events[0].name)
    }

    @Test
    fun `a new file in the folder is an addition`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt")))
        val after = folder(children = mapOf("a" to file("a", "a.txt"), "b" to file("b", "b.txt")))
        val events = TrackDiff.between(before, after)
        assertEquals(listOf(TrackChange.ADDED), events.map { it.change })
        assertEquals("b.txt", events[0].name)
    }

    @Test
    fun `a file that is not there is not found, and is never called deleted`() {
        // Absence in one look proves only that it was not there when the app looked. Calling
        // it a permanent delete is a guess, and a log that guesses is one he stops reading.
        val before = folder(children = mapOf("a" to file("a", "a.txt"), "b" to file("b", "b.txt")))
        val after = folder(children = mapOf("a" to file("a", "a.txt")))
        val events = TrackDiff.between(before, after)
        assertEquals(listOf(TrackChange.NOT_FOUND), events.map { it.change })
        assertEquals("b.txt", events[0].name)
        assertEquals("the last place it was seen", "p1", events[0].from)
    }

    @Test
    fun `a look that could not happen says so and nothing else`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt")))
        val events = TrackDiff.between(before, null, couldNotLook = true)
        assertEquals(listOf(TrackChange.UNCHECKED), events.map { it.change })
        // And the tracked file itself, which is the same rule.
        val watchedFile = TrackSnapshot(self = file("t", "todo.md", parent = "notes"))
        assertEquals(
            listOf(TrackChange.UNCHECKED),
            TrackDiff.between(watchedFile, null, couldNotLook = true).map { it.change },
        )
    }

    @Test
    fun `a folder it cannot list does not read as an emptied folder`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt"), "b" to file("b", "b.txt")))
        val after = folder(children = emptyMap())
        val events = TrackDiff.between(before, after, couldNotList = true)
        assertEquals(listOf(TrackChange.UNCHECKED), events.map { it.change })
    }

    @Test
    fun `a move needs the file to be seen somewhere else`() {
        val before = TrackSnapshot(self = file("t", "todo.md", parent = "notes"))
        // Not seen anywhere: not found, not moved.
        assertEquals(listOf(TrackChange.NOT_FOUND), TrackDiff.between(before, null).map { it.change })
        // Seen in another followed folder: that is the evidence a move needs.
        val moved = TrackDiff.between(before, null, elsewhere = mapOf("t" to "Archive"))
        assertEquals(listOf(TrackChange.MOVED), moved.map { it.change })
    }

    @Test
    fun `a file that left and turned up in another tracked folder is a move`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt"), "b" to file("b", "b.txt")))
        val after = folder(children = mapOf("a" to file("a", "a.txt")))
        val events = TrackDiff.between(before, after, elsewhere = mapOf("b" to "Work"))
        assertEquals(listOf(TrackChange.MOVED), events.map { it.change })
        assertEquals("Work", events[0].to)
        assertEquals("p1", events[0].from)
    }

    @Test
    fun `a file renamed in place is a rename, not a delete and an addition`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt")))
        val after = folder(children = mapOf("a" to file("a", "renamed.txt")))
        val events = TrackDiff.between(before, after)
        assertEquals(listOf(TrackChange.RENAMED), events.map { it.change })
        assertEquals("a.txt", events[0].from)
        assertEquals("renamed.txt", events[0].to)
    }

    @Test
    fun `a renamed file that was also edited is two lines`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt", sha = "one")))
        val after = folder(children = mapOf("a" to file("a", "b.txt", sha = "two")))
        val changes = TrackDiff.between(before, after).map { it.change }
        assertEquals(listOf(TrackChange.RENAMED, TrackChange.EDITED), changes)
    }

    @Test
    fun `the tracked file itself being edited is an edit`() {
        val before = TrackSnapshot(self = file("t", "todo.md", parent = "notes", sha = "one"))
        val after = TrackSnapshot(self = file("t", "todo.md", parent = "notes", sha = "two"))
        val events = TrackDiff.between(before, after)
        assertEquals(listOf(TrackChange.EDITED), events.map { it.change })
        assertEquals("todo.md", events[0].name)
    }

    @Test
    fun `the tracked file itself moving is a move, and not being found is a delete`() {
        val before = TrackSnapshot(self = file("t", "todo.md", parent = "notes"))
        val moved = TrackSnapshot(self = file("t", "todo.md", parent = "archive"))
        val events = TrackDiff.between(before, moved)
        assertEquals(listOf(TrackChange.MOVED), events.map { it.change })
        assertEquals("archive", events[0].to)

        val gone = TrackDiff.between(before, null)
        assertEquals(listOf(TrackChange.NOT_FOUND), gone.map { it.change })
        val movedAway = TrackDiff.between(before, null, elsewhere = mapOf("t" to "Archive"))
        assertEquals(listOf(TrackChange.MOVED), movedAway.map { it.change })
        assertEquals("Archive", movedAway[0].to)
    }

    @Test
    fun `a child moved within the folder is a move, not a rename`() {
        val before = folder(children = mapOf("a" to file("a", "a.txt", parent = "f1")))
        val after = folder(children = mapOf("a" to file("a", "a.txt", parent = "f2")))
        val events = TrackDiff.between(before, after)
        assertEquals(listOf(TrackChange.MOVED), events.map { it.change })
        assertEquals("f2", events[0].to)
    }

    @Test
    fun `without a fingerprint the size and the date stand in for it`() {
        val before = TrackSnapshot(
            self = TrackEntry(id = "t", name = "todo.md", parentId = "notes", size = 10, modifiedAt = 1),
        )
        val same = TrackSnapshot(
            self = TrackEntry(id = "t", name = "todo.md", parentId = "notes", size = 10, modifiedAt = 1),
        )
        val bigger = TrackSnapshot(
            self = TrackEntry(id = "t", name = "todo.md", parentId = "notes", size = 11, modifiedAt = 1),
        )
        assertTrue(TrackDiff.between(before, same).isEmpty())
        assertEquals(listOf(TrackChange.EDITED), TrackDiff.between(before, bigger).map { it.change })
    }

    @Test
    fun `nothing changing says nothing`() {
        val same = folder(children = mapOf("a" to file("a", "a.txt"), "b" to file("b", "b.txt")))
        assertTrue(TrackDiff.between(same, same).isEmpty())
    }
}
