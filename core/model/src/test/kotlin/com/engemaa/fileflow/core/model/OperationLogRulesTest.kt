package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OperationLogRulesTest {

    private fun operation(
        id: String,
        kind: LoggedOperationKind = LoggedOperationKind.RENAME,
        entries: List<LoggedEntry> = listOf(LoggedEntry(name = "a.txt")),
    ) = LoggedOperation(id = id, kind = kind, summary = id, atMillis = 0L, entries = entries)

    @Test
    fun `a delete is never undoable, because there is no recycle bin`() {
        val deleted = operation("d", LoggedOperationKind.DELETE)

        assertFalse(deleted.undoable)
        assertNull(deleted.undoHint)
    }

    @Test
    fun `an operation with nothing recorded cannot be undone`() {
        assertFalse(operation("x", entries = emptyList()).undoable)
    }

    @Test
    fun `undo says what it will do`() {
        assertEquals("Puts the old name back", operation("r").undoHint)
        assertEquals(
            "Deletes the copies this made",
            operation("c", LoggedOperationKind.COPY).undoHint,
        )
        assertEquals(
            "Deletes the archive this made",
            operation("z", LoggedOperationKind.ZIP).undoHint,
        )
    }

    @Test
    fun `the newest operation comes first and the oldest falls off`() {
        var history = emptyList<LoggedOperation>()
        repeat(OperationLogRules.MAX_ENTRIES + 5) { index ->
            history = OperationLogRules.withOperation(history, operation("op-" + index))
        }

        assertEquals(OperationLogRules.MAX_ENTRIES, history.size)
        assertEquals("op-" + (OperationLogRules.MAX_ENTRIES + 4), history.first().id)
        assertEquals("op-5", history.last().id)
    }

    @Test
    fun `the same operation recorded twice appears once`() {
        val once = OperationLogRules.withOperation(emptyList(), operation("same"))
        val twice = OperationLogRules.withOperation(once, operation("same"))

        assertEquals(1, twice.size)
    }

    @Test
    fun `undoing removes the entry from the history`() {
        val history = OperationLogRules.withOperation(emptyList(), operation("gone"))

        assertTrue(OperationLogRules.without(history, "gone").isEmpty())
    }
}
