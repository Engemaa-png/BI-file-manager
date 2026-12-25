package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.QueuedForDeletion
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.TextComparison
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.engemaa.fileflow.app.automation.AutomationRunner
import com.engemaa.fileflow.app.automation.DeleteQueueSink
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.app.automation.copiesProblem
import com.engemaa.fileflow.core.automation.RefusalReason

/**
 * A delete for good after a copy in the same run.
 *
 * A copy that reports the right size can still hold the wrong bytes, and a permanent
 * delete is the one action that cannot be undone, so the copy is read back and compared
 * before the original goes.
 */
class AutomationCopyVerifyTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        var held = CopyMemory()
        override fun memory(): CopyMemory = held
        override fun saveMemory(memory: CopyMemory) {
            held = memory
        }
    }

    private fun rule(watch: File, actions: List<com.engemaa.fileflow.core.automation.AutomationAction>) =
        AutomationRule(
            id = "rule-1",
            name = "Copy then delete",
            folders = listOf(watch.absolutePath),
            blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt")))),
            actions = actions,
            trigger = AutomationTrigger.OnDemand,
        )

    @Test
    fun `a good copy lets the original go`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("destination")
        val file = File(source, "note.txt").apply { writeText("hello") }

        val queued = mutableListOf<QueuedForDeletion>()
        val result = AutomationRunner(
            Memory(),
            queue = object : DeleteQueueSink {
                override fun add(entry: QueuedForDeletion) {
                    queued += entry
                }
            },
        ).run(
            rule(
                source,
                listOf(Actions.copyTo(destination.absolutePath), Actions.delete()),
            ),
        )

        assertEquals("the copy happened", 1, result.changed)
        assertTrue(File(destination, "note.txt").isFile)
        assertEquals("hello", File(destination, "note.txt").readText())
        // The delete is not a delete any more: the original waits for him to approve it.
        assertEquals(1, result.waiting)
        assertTrue(file.isFile)
    }

    @Test
    fun `an identical copy passes and a damaged one does not`() {
        val source = folder.newFile("note.txt").apply { writeText("hello") }
        val same = folder.newFile("same.txt").apply { writeText("hello") }
        val shorter = folder.newFile("shorter.txt").apply { writeText("hell") }
        val different = folder.newFile("different.txt").apply { writeText("world") }

        assertNull(copiesProblem(source, listOf(same)))
        assertNull(copiesProblem(source, emptyList()))
        assertEquals(
            RefusalReason.CopyDifferentSize(shorter.absolutePath),
            copiesProblem(source, listOf(shorter)),
        )
        assertEquals(
            RefusalReason.CopyDifferentBytes(different.absolutePath),
            copiesProblem(source, listOf(different)),
        )
        assertEquals(
            RefusalReason.CopyDifferentBytes(different.absolutePath),
            copiesProblem(source, listOf(same, different)),
        )
    }

    @Test
    fun `a copy that is gone stops the delete`() {
        val source = folder.newFile("note.txt").apply { writeText("hello") }
        val missing = File(folder.root, "not-there.txt")

        assertEquals(
            RefusalReason.CopyMissing(missing.absolutePath),
            copiesProblem(source, listOf(missing)),
        )
    }
}
