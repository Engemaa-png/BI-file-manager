package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.QueuedForDeletion
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.TextComparison
import com.engemaa.fileflow.core.model.LoggedOperationKind
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.engemaa.fileflow.app.automation.AutomationRunner
import com.engemaa.fileflow.app.automation.DeleteQueueSink
import com.engemaa.fileflow.app.automation.CopyMemoryStore

class AutomationHistoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        override fun memory(): CopyMemory = CopyMemory()
        override fun saveMemory(memory: CopyMemory) = Unit
    }

    private fun rule(
        watch: File,
        actions: List<com.engemaa.fileflow.core.automation.AutomationAction>,
    ) = AutomationRule(
        id = "rule-1",
        name = "Tidy",
        folders = listOf(watch.absolutePath),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt")))),
        actions = actions,
    )

    @Test
    fun `a run that copied leaves one undoable copy entry naming the folder`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("destination")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.copyTo(destination.absolutePath))),
        )
        val entry = result.history.single()
        assertEquals(LoggedOperationKind.COPY, entry.kind)
        assertEquals(destination.absolutePath, entry.destinationParentId)
        assertTrue(entry.undoable)
        assertEquals("note.txt", entry.entries.single().name)
    }

    @Test
    fun `copies into two folders are two entries`() = runBlocking {
        val source = folder.newFolder("source")
        val first = folder.newFolder("first")
        val second = folder.newFolder("second")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(
                source,
                listOf(Actions.copyTo(first.absolutePath), Actions.copyTo(second.absolutePath)),
            ),
        )
        assertEquals(2, result.history.size)
        assertEquals(
            setOf(first.absolutePath, second.absolutePath),
            result.history.map { it.destinationParentId }.toSet(),
        )
    }

    @Test
    fun `a rename is recorded so it can be renamed back`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.rename("{name}-{n}"))),
        )
        val entry = result.history.single()
        assertEquals(LoggedOperationKind.RENAME, entry.kind)
        assertEquals("note.txt", entry.entries.single().originalName)
        assertEquals("note-1.txt", entry.entries.single().name)
        assertTrue(entry.undoable)
    }

    @Test
    fun `a delete leaves no history because nothing happened`() = runBlocking {
        val source = folder.newFolder("source")
        val file = File(source, "note.txt").apply { writeText("hello") }
        val queued = mutableListOf<QueuedForDeletion>()
        val sink = object : DeleteQueueSink {
            override fun add(entry: QueuedForDeletion) {
                queued += entry
            }
        }
        val result = AutomationRunner(Memory(), queue = sink).run(
            rule(source, listOf(Actions.delete())),
        )
        // The file is still there and waiting for his answer, so there is nothing to undo.
        assertTrue(result.history.isEmpty())
        assertTrue(file.isFile)
        assertEquals(listOf("note.txt"), queued.map { it.file.name })
    }

    @Test
    fun `a run that changed nothing leaves no history`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.md").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(rule(source, listOf(Actions.delete())))
        assertTrue(result.history.isEmpty())
    }

    @Test
    fun `a refused copy is not recorded as a change`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.copyTo(source.absolutePath))),
        )
        assertEquals(0, result.changed)
        assertTrue(result.history.isEmpty())
    }

    @Test
    fun `the record says where the copies went, as a name rather than a sentence`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("destination")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.copyTo(destination.absolutePath))),
        )
        val entry = result.history.single()
        assertEquals(LoggedOperationKind.COPY, entry.kind)
        assertEquals(destination.absolutePath, entry.destinationParentId)
        assertEquals(listOf("note.txt"), entry.entries.map { it.name })
    }

    @Test
    fun `the report action is not recorded as a file change`() = runBlocking {
        val source = folder.newFolder("source")
        val reports = folder.newFolder("reports")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.report(reports.absolutePath))),
        )
        assertTrue(result.history.isEmpty())
        assertEquals(1, result.changes.size)
        assertEquals(ActionIds.REPORT, result.changes.single().action)
    }
}

// The runner is internal, so its ABI is invisible to Gradle: a change to its constructor needs a real edit here to recompile.
