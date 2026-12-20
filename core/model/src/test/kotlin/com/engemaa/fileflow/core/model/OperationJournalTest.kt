package com.engemaa.fileflow.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OperationJournalTest {

    private val now = 1_700_000_000_000L

    private fun entry(
        state: JournalState = JournalState.RUNNING,
        total: Int = 5,
        completed: Int = 0,
        failed: Int = 0,
        repeatable: Boolean = false,
        operation: String = "Copy",
        startedAt: Long = now - 120_000,
    ) = JournalEntry(
        id = "op-1",
        operation = operation,
        source = "3 items from Documents",
        destination = "Downloads",
        startedAt = startedAt,
        updatedAt = startedAt,
        total = total,
        completed = completed,
        failed = failed,
        state = state,
        repeat = if (repeatable) {
            RepeatRequest(
                kind = RepeatKind.COPY,
                destinationFolderId = "folder-1",
                destinationName = "Downloads",
                files = listOf(
                    StorageFile(
                        id = "file-1",
                        name = "notes.txt",
                        parentId = "folder-0",
                        isDirectory = false,
                        size = 12,
                        modifiedAt = null,
                        mimeType = "text/plain",
                        providerId = "local",
                    ),
                ),
            )
        } else {
            null
        },
    )

    @Test
    fun `a finished operation has nothing to say`() {
        listOf(
            JournalState.SUCCEEDED,
            JournalState.FAILED,
            JournalState.CANCELLED,
            JournalState.PARTIALLY_SUCCEEDED,
        ).forEach { state ->
            assertNull(RecoveryRules.noticeFor(entry(state = state), now))
        }
    }

    @Test
    fun `an interrupted operation is never described as finished`() {
        val notice = RecoveryRules.noticeFor(entry(completed = 2, failed = 0), now)!!
        assertEquals(RecoveryKind.INTERRUPTED, notice.kind)
        assertTrue(notice.facts.uncertain)
        assertFalse(notice.facts.nothingAttempted)
        assertFalse(notice.facts.allAttempted)
        // The three items that never reported are the uncertainty.
        assertEquals(3, notice.facts.unaccounted)
    }

    @Test
    fun `an operation that never started says so`() {
        val notice = RecoveryRules.noticeFor(entry(total = 4), now)!!
        assertEquals(RecoveryKind.NOT_STARTED, notice.kind)
        assertTrue(notice.facts.nothingAttempted)
        assertEquals(0, notice.facts.completed)
        // Nothing to keep, nothing to repeat.
        assertEquals(listOf(RecoveryChoice.DISMISS), notice.choices)
    }

    @Test
    fun `a repeatable operation that stopped halfway can be tried again`() {
        val notice = RecoveryRules.noticeFor(
            entry(completed = 2, repeatable = true),
            now,
        )!!
        assertTrue(notice.choices.contains(RecoveryChoice.TRY_AGAIN))
        assertTrue(notice.choices.contains(RecoveryChoice.KEEP_PARTIAL))
        assertTrue(notice.choices.contains(RecoveryChoice.DISMISS))
    }

    @Test
    fun `an operation that cannot be repeated is not offered again`() {
        val notice = RecoveryRules.noticeFor(entry(completed = 2, repeatable = false), now)!!
        assertFalse(notice.choices.contains(RecoveryChoice.TRY_AGAIN))
    }

    @Test
    fun `everything attempted but open is reported honestly`() {
        val notice = RecoveryRules.noticeFor(
            entry(state = JournalState.NEEDS_RECOVERY, completed = 3, failed = 2),
            now,
        )!!
        assertEquals(RecoveryKind.UNFINISHED, notice.kind)
        assertTrue(notice.facts.allAttempted)
        assertEquals(2, notice.facts.failed)
        assertFalse(notice.choices.contains(RecoveryChoice.TRY_AGAIN))
        assertTrue(notice.choices.contains(RecoveryChoice.DISMISS))
    }

    @Test
    fun `the notice carries when it started, so the screen can say it in any language`() {
        // The sentence is the screen's, not this module's: what it needs from here is the
        // two times, and the counts, unchanged.
        val started = now - 5 * 60_000
        val notice = RecoveryRules.noticeFor(entry(startedAt = started), now)!!
        assertEquals(started, notice.facts.startedAt)
        assertEquals(now, notice.facts.now)
        assertEquals(RecoveryKind.NOT_STARTED, notice.kind)
    }

    @Test
    fun `how far it got decides the name the notice carries`() {
        val nothing = RecoveryRules.noticeFor(entry(total = 4), now)!!
        assertEquals(RecoveryKind.NOT_STARTED, nothing.kind)
        // Two of five reported, so three are unaccounted for: it stopped in the middle and
        // the app cannot say those three landed.
        val some = RecoveryRules.noticeFor(entry(completed = 2, failed = 0), now)!!
        assertEquals(RecoveryKind.INTERRUPTED, some.kind)
        assertEquals(2, some.facts.completed)
        assertEquals(0, some.facts.failed)
        // Every item reported, so the counts add up and the notice is only about the ending.
        val counted = RecoveryRules.noticeFor(entry(completed = 3, failed = 2), now)!!
        assertEquals(RecoveryKind.UNFINISHED, counted.kind)
        assertEquals(2, counted.facts.failed)
    }

    @Test
    fun `the journal keeps what it was told and never invents success`() {
        val journal = InMemoryJournal()
        journal.begin(entry(state = JournalState.QUEUED, total = 3))
        assertEquals(JournalState.QUEUED, journal.entry("op-1")!!.state)

        journal.checkpoint("op-1", completed = 1, failed = 0)
        val running = journal.entry("op-1")!!
        assertEquals(JournalState.RUNNING, running.state)
        assertEquals(1, running.completed)

        // The process stops here. Nothing has been finished, so the entry stays
        // open and a startup scan will find it.
        assertEquals(1, journal.open().size)
        assertTrue(journal.entry("op-1")!!.state.isOpen)
    }

    @Test
    fun `a checkpoint on an unknown operation is ignored`() {
        val journal = InMemoryJournal()
        journal.checkpoint("nothing", completed = 2, failed = 0)
        assertNull(journal.entry("nothing"))
    }

    @Test
    fun `finishing closes an entry`() {
        val journal = InMemoryJournal()
        journal.begin(entry(state = JournalState.QUEUED, total = 2))
        journal.finish("op-1", JournalState.SUCCEEDED, completed = 2, failed = 0)
        assertTrue(journal.open().isEmpty())
        assertEquals(JournalState.SUCCEEDED, journal.entry("op-1")!!.state)
    }

    @Test
    fun `pruning keeps open work and the newest finished entries`() {
        val journal = InMemoryJournal()
        repeat(5) { index ->
            journal.begin(
                entry(state = JournalState.QUEUED, total = 1).copy(
                    id = "done-" + index,
                    startedAt = now - index * 1_000L,
                ),
            )
            journal.finish("done-" + index, JournalState.SUCCEEDED, completed = 1, failed = 0)
        }
        journal.begin(entry(state = JournalState.RUNNING).copy(id = "open"))

        journal.prune(keep = 2)

        assertEquals(2, journal.recent().count { it.id.startsWith("done-") })
        assertEquals(1, journal.open().size)
    }

    @Test
    fun `a state read back from storage is never mistaken for success`() {
        assertEquals(JournalState.RUNNING, JournalState.fromName("RUNNING"))
        assertEquals(JournalState.NEEDS_RECOVERY, JournalState.fromName("nonsense"))
        assertEquals(JournalState.NEEDS_RECOVERY, JournalState.fromName(null))
    }
}
