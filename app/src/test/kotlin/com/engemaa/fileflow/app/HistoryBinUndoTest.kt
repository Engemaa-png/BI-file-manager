package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.model.LoggedEntry
import com.engemaa.fileflow.core.model.LoggedOperation
import com.engemaa.fileflow.core.model.LoggedOperationKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What the history promises about a delete.
 *
 * A delete that went to the bin is a file that still exists, so the history may offer to put
 * it back and must point at the bin item to do it. A delete that removed the file is the one
 * thing the app cannot reverse, and the history says so instead of offering a button that
 * would fail.
 */
class HistoryBinUndoTest {

    private fun rule() = AutomationRule(id = "rule-1", name = "Old APKs")

    private fun change(
        action: String,
        path: String,
        binId: String? = null,
    ) = RunChange(
        path = path,
        action = action,
        outcome = "in the bin",
        ok = true,
        kind = LoggedOperationKind.DELETE,
        filePath = path,
        binId = binId,
    )

    @Test
    fun `a rule's bin deletes keep the bin item, so they can be put back`() {
        val entry = historyOf(
            rule = rule(),
            changes = listOf(
                change(ActionIds.MOVE_TO_BIN, "/storage/emulated/0/Download/a.apk", binId = "bin-1"),
                change(ActionIds.MOVE_TO_BIN, "/storage/emulated/0/Download/b.apk", binId = "bin-2"),
            ),
            atMillis = 1L,
        ).single()

        assertEquals(LoggedOperationKind.DELETE, entry.kind)
        assertTrue("the summary says where they went: " + entry.summary, entry.summary.contains("bin"))
        assertEquals(listOf("bin-1", "bin-2"), entry.entries.map { it.fileId })
        assertEquals(
            "/storage/emulated/0/Download",
            entry.entries.first().originalParentId,
        )
        assertTrue("it can be put back", entry.undoable)
        assertEquals("Puts it back from the bin", entry.undoHint)
    }

    @Test
    fun `a permanent delete has nothing to point at and says so`() {
        val entry = historyOf(
            rule = rule(),
            changes = listOf(change(ActionIds.DELETE, "/storage/emulated/0/Download/a.apk")),
            atMillis = 1L,
        ).single()

        assertTrue("the summary says it is for good: " + entry.summary, entry.summary.contains("for good"))
        assertNull("nothing to restore", entry.entries.single().fileId)
        assertFalse("and no undo is offered", entry.undoable)
        assertNull(entry.undoHint)
    }

    @Test
    fun `an entry written before the bin had ids is not offered as restorable`() {
        // What an older build left behind: a delete with names and no ids.
        val old = LoggedOperation(
            id = "old",
            kind = LoggedOperationKind.DELETE,
            summary = "Old APKs: 1 file moved to the bin",
            atMillis = 1L,
            entries = listOf(LoggedEntry(name = "a.apk")),
        )

        assertFalse(old.fromBin)
        assertFalse(old.undoable)
    }
}
