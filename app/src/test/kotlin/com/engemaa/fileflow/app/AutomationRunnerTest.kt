package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.archive.ZipCreator
import com.engemaa.fileflow.core.archive.ZipSource
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AgeUnit
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.QueuedForDeletion
import com.engemaa.fileflow.core.automation.OnNameTaken
import com.engemaa.fileflow.core.model.LoggedOperationKind
import com.engemaa.fileflow.core.automation.RunState
import com.engemaa.fileflow.core.automation.TextComparison
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.engemaa.fileflow.app.automation.AutomationRunner
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.app.automation.DeleteQueueSink
import com.engemaa.fileflow.app.automation.RunRecorder
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

class AutomationRunnerTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        var held = CopyMemory()
        override fun memory(): CopyMemory = held
        override fun saveMemory(memory: CopyMemory) {
            held = memory
        }
    }

    private fun rule(
        watch: File,
        actions: List<com.engemaa.fileflow.core.automation.AutomationAction>,
        copyOnce: Boolean = true,
        conditions: List<Condition> = listOf(Condition.Extension(TextComparison.IS, "txt")),
    ) = AutomationRule(
        id = "rule-1",
        name = "Test rule",
        folders = listOf(watch.absolutePath),
        blocks = listOf(ConditionBlock(conditions)),
        actions = actions,
        trigger = AutomationTrigger.OnDemand,
        copyOnce = copyOnce,
    )

    private fun file(name: String, text: String = "hello"): File =
        folder.newFile(name).apply { writeText(text) }

    @Test
    fun `a copy lands in the destination and the source stays`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("destination")
        val file = File(source, "note.txt").apply { writeText("hello") }
        val memory = Memory()
        val result = AutomationRunner(memory).run(
            rule(source, listOf(Actions.copyTo(destination.absolutePath))),
        )
        assertTrue(File(destination, "note.txt").isFile)
        assertTrue(file.isFile)
        assertEquals(1, result.changed)
    }

    @Test
    fun `a second run does not copy the same file again when copy-once is on`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("destination")
        File(source, "note.txt").apply { writeText("hello") }
        val memory = Memory()
        val runner = AutomationRunner(memory)
        val rule = rule(source, listOf(Actions.copyTo(destination.absolutePath)))
        runner.run(rule)
        val second = runner.run(rule)
        assertEquals(0, second.changed)
        assertEquals(1, second.refused)
        assertEquals(1, destination.listFiles()?.size)
    }

    @Test
    fun `with copy-once off the same file is copied again under a free name`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("destination")
        File(source, "note.txt").apply { writeText("hello") }
        val memory = Memory()
        val runner = AutomationRunner(memory)
        val rule = rule(source, listOf(Actions.copyTo(destination.absolutePath)), copyOnce = false)
        runner.run(rule)
        runner.run(rule)
        val names = destination.listFiles()?.map { it.name }?.sorted()
        assertEquals(listOf("note (1).txt", "note.txt"), names)
    }

    @Test
    fun `a refused copy is not remembered, so the next run tries again`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("destination")
        File(source, "note.txt").apply { writeText("hello") }
        val memory = Memory()
        val runner = AutomationRunner(memory)

        // A destination that cannot be made: a file sits where the folder should be.
        val blocked = File(destination, "blocked").apply { writeText("not a folder") }
        val refused = runner.run(
            rule(source, listOf(Actions.copyTo(blocked.absolutePath))),
        )
        assertEquals(0, refused.changed)
        assertTrue(memory.held.entries.isEmpty())

        // With a real folder the same file is copied: the refusal was not written
        // off as "already copied".
        val second = runner.run(
            rule(source, listOf(Actions.copyTo(destination.absolutePath))),
        )
        assertEquals(1, second.changed)
        assertTrue(File(destination, "note.txt").isFile)
    }

    @Test
    fun `a copy into a watched folder is refused and nothing is written`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.copyTo(source.absolutePath + "/Inner"))),
        )
        assertEquals(0, result.changed)
        assertFalse(File(source, "Inner").exists())
    }

    @Test
    fun `a rename follows the pattern and keeps the extension`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.rename("{name}-{n}"))),
        )
        assertTrue(File(source, "note-1.txt").isFile)
        assertEquals(1, result.changed)
    }

    @Test
    fun `a rename onto an existing name is refused`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").apply { writeText("hello") }
        File(source, "note-1.txt").apply { writeText("other") }
        val result = AutomationRunner(Memory()).run(
            rule(
                source,
                listOf(Actions.rename("{name}-{n}")),
                conditions = listOf(Condition.Name(TextComparison.IS, "note.txt")),
            ),
        )
        assertEquals(0, result.changed)
        assertEquals(1, result.refused)
    }

    @Test
    fun `a delete waits in the queue and the file stays`() = runBlocking {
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
        assertTrue("the file is not touched", file.isFile)
        assertEquals(1, result.waiting)
        assertEquals(0, result.changed)
        assertEquals(0, result.refused)
        assertEquals("note.txt", queued.single().file.name)
        // Nothing happened to the file, so there is nothing to undo.
        assertTrue(result.history.isEmpty())
    }

    @Test
    fun `without a queue a delete is refused and the file stays`() = runBlocking {
        val source = folder.newFolder("source")
        val file = File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(rule(source, listOf(Actions.delete())))
        assertTrue(file.isFile)
        assertEquals(1, result.refused)
        assertEquals(0, result.waiting)
    }

    @Test
    fun `a delete says why it is waiting`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").apply { writeText("hello") }
        val queued = mutableListOf<QueuedForDeletion>()
        val sink = object : DeleteQueueSink {
            override fun add(entry: QueuedForDeletion) {
                queued += entry
            }
        }
        AutomationRunner(
            Memory(),
            queue = sink,
            deleteReason = { rule, _ -> "name is " + rule.name },
        ).run(rule(source, listOf(Actions.delete())))
        assertEquals("name is Test rule", queued.single().reason)
    }

    @Test
    fun `a move to the bin without a bin is refused and the file stays`() = runBlocking {
        val source = folder.newFolder("source")
        val file = File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(rule(source, listOf(Actions.moveToBin())))
        assertTrue(file.isFile)
        assertEquals(1, result.refused)
    }

    @Test
    fun `a report says what the run did and is written where it was told`() = runBlocking {
        val source = folder.newFolder("source")
        val reports = folder.newFolder("reports")
        File(source, "note.txt").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(
                source,
                listOf(
                    Actions.rename("{name}-{n}"),
                    Actions.report(reports.absolutePath, "run-{date}.txt"),
                ),
            ),
        )
        val written = reports.listFiles()?.firstOrNull()
        assertTrue(written != null && written.isFile)
        val text = written!!.readText()
        assertTrue(text.contains("Test rule"))
        assertTrue(text.contains("note-1.txt"))
        assertTrue(result.changes.any { it.ok })
    }

    @Test
    fun `a rule that matches nothing does nothing and says so`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.md").apply { writeText("hello") }
        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.delete())),
        )
        assertEquals(0, result.changes.size)
        assertEquals(1, result.looked)
    }

    @Test
    fun `an old file only matches when the date condition says so`() = runBlocking {
        val source = folder.newFolder("source")
        val file = File(source, "note.txt").apply { writeText("hello") }
        file.setLastModified(System.currentTimeMillis() - 40L * 24 * 3600 * 1000)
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
                listOf(Actions.delete()),
                conditions = listOf(Condition.Modified(
                    com.engemaa.fileflow.core.automation.TimeComparison.OLDER_THAN,
                    30,
                    AgeUnit.DAYS,
                )),
            ),
        )
        assertTrue("an old file is offered for deletion, not deleted", file.isFile)
        assertEquals(1, result.waiting)
        assertEquals(0, result.changed)
        assertEquals(1, queued.size)
    }

    @Test
    fun `a run that refuses some files is recorded as partly succeeded, with the reason`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "a.txt").writeText("one")
        File(source, "b.txt").writeText("two")
        // The destination is an ordinary file, so every copy into it is refused while
        // the rename on the same file still happens. That is a partial failure.
        val blocker = File(source, "blocker").apply { writeText("not a folder") }

        val kept = mutableListOf<AutomationRun>()
        val recorder = object : RunRecorder {
            override fun started(run: AutomationRun) {
                kept += run
            }

            override fun finished(run: AutomationRun) {
                kept += run
            }
        }

        AutomationRunner(Memory(), recorder = recorder).run(
            rule(
                source,
                listOf(
                    Actions.copyTo(blocker.absolutePath + "/inside"),
                    Actions.rename("{name}-x"),
                ),
            ),
        )

        val finished = kept.last()
        assertEquals(RunState.PARTIALLY_SUCCEEDED, finished.state)
        assertEquals(2, finished.matched)
        assertEquals(2, finished.succeeded)
        assertEquals(2, finished.failed)
        assertTrue(finished.items.any { !it.ok && it.action == "copyTo" })
        assertEquals(RunState.RUNNING, kept.first().state)
    }

    @Test
    fun `a folder that cannot be read is refused by name, not read as empty`() = runBlocking {
        val watched = File(folder.root, "not-there")
        val kept = mutableListOf<AutomationRun>()
        val recorder = object : RunRecorder {
            override fun started(run: AutomationRun) {
                kept += run
            }

            override fun finished(run: AutomationRun) {
                kept += run
            }
        }

        val result = AutomationRunner(Memory(), recorder = recorder).run(
            rule(watched, listOf(Actions.notify())),
        )

        assertEquals(listOf(watched.absolutePath), result.unreadable)
        val finished = kept.last()
        assertEquals(listOf(watched.absolutePath), finished.unreadable)
        assertEquals(RunState.NEEDS_REVIEW, finished.state)
    }

    @Test
    fun `a move lands the file in the destination and leaves the source empty`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        File(source, "note.txt").writeText("hello")

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.moveTo(destination.absolutePath))),
        )

        assertTrue(File(destination, "note.txt").isFile)
        assertFalse(File(source, "note.txt").exists())
        assertEquals(1, result.changed)
        // The history keeps it as a move, so undo can put it back where it was.
        val entry = result.history.single { it.kind == LoggedOperationKind.MOVE }
        assertTrue(entry.undoable)
        assertEquals(source.absolutePath, entry.entries.single().originalParentId)
    }

    @Test
    fun `a move onto a name already taken is refused rather than replacing it`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        File(source, "note.txt").writeText("mine")
        File(destination, "note.txt").writeText("already here")

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.moveTo(destination.absolutePath))),
        )

        assertEquals(0, result.changed)
        assertEquals(1, result.refused)
        assertEquals("already here", File(destination, "note.txt").readText())
        assertTrue(File(source, "note.txt").isFile)
        assertEquals(
            RunOutcome.Refused(RefusalReason.NameTaken),
            result.changes.single().outcome,
        )
    }

    @Test
    fun `moving a file into the folder it is already in is refused`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").writeText("hello")

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.moveTo(source.absolutePath))),
        )

        assertEquals(0, result.changed)
        assertEquals(
            RunOutcome.Refused(RefusalReason.AlreadyInThatFolder),
            result.changes.single().outcome,
        )
    }

    @Test
    fun `a destination with the date in it uses the file's own date`() = runBlocking {
        val source = folder.newFolder("source")
        val file = File(source, "photo.jpg").apply { writeText("picture") }
        // March 2021, so the test can tell the file's date from today's.
        val march = java.time.LocalDateTime.of(2021, 3, 9, 12, 0)
            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        file.setLastModified(march)
        val pictures = folder.newFolder("pictures")

        val result = AutomationRunner(Memory()).run(
            rule(
                source,
                listOf(Actions.moveTo(pictures.absolutePath + "/{year}/{month}")),
                conditions = listOf(Condition.Extension(TextComparison.IS, "jpg")),
            ),
        )

        assertEquals(1, result.changed)
        assertTrue(File(pictures, "2021/03/photo.jpg").isFile)
        assertFalse(file.exists())
    }
}

/** Appended: what a move does when the name is already taken. */
class AutomationMoveConflictTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        override fun memory(): CopyMemory = CopyMemory()
        override fun saveMemory(memory: CopyMemory) = Unit
    }

    private fun rule(
        watch: File,
        actions: List<com.engemaa.fileflow.core.automation.AutomationAction>,
        onNameTaken: OnNameTaken = OnNameTaken.REFUSE,
    ) = AutomationRule(
        id = "rule-1",
        name = "Tidy",
        folders = listOf(watch.absolutePath),
        blocks = listOf(
            ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt"))),
        ),
        actions = actions,
        onNameTaken = onNameTaken,
    )

    @Test
    fun `refusing is the default and keeps both files where they are`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        File(source, "note.txt").writeText("mine")
        File(destination, "note.txt").writeText("theirs")

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.moveTo(destination.absolutePath))),
        )

        assertEquals(0, result.changed)
        assertEquals("mine", File(source, "note.txt").readText())
        assertEquals("theirs", File(destination, "note.txt").readText())
    }

    @Test
    fun `renaming the incoming one keeps both files`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        File(source, "note.txt").writeText("mine")
        File(destination, "note.txt").writeText("theirs")

        val result = AutomationRunner(Memory()).run(
            rule(
                source,
                listOf(Actions.moveTo(destination.absolutePath)),
                onNameTaken = OnNameTaken.RENAME_INCOMING,
            ),
        )

        assertEquals(1, result.changed)
        assertFalse(File(source, "note.txt").exists())
        assertEquals("theirs", File(destination, "note.txt").readText())
        assertEquals("mine", File(destination, "note (1).txt").readText())
    }

    @Test
    fun `a copy that cannot work is refused after the retries, with nothing left behind`() = runBlocking {
        val source = folder.newFolder("source")
        File(source, "note.txt").writeText("hello")
        // A file where the destination folder should be: no retry can make this work,
        // and the refusal has to say so rather than leaving a partial copy behind.
        val blocked = File(folder.root, "blocked").apply { writeText("not a folder") }

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.copyTo(blocked.absolutePath + "/inside"))),
        )

        assertEquals(0, result.changed)
        assertEquals(1, result.refused)
        assertTrue(File(source, "note.txt").isFile)
        assertTrue(File(blocked, "inside").let { !it.exists() })
    }
}

// The runner is internal, so its ABI is invisible to Gradle: a change to its constructor needs a real edit here to recompile.

/** Appended: compressing a file into a ZIP of its own. */
class AutomationCompressTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        override fun memory(): CopyMemory = CopyMemory()
        override fun saveMemory(memory: CopyMemory) = Unit
    }

    private fun rule(watch: File, actions: List<com.engemaa.fileflow.core.automation.AutomationAction>) =
        AutomationRule(
            id = "rule-1",
            name = "Zip them",
            folders = listOf(watch.absolutePath),
            blocks = listOf(
                ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt"))),
            ),
            actions = actions,
        )

    @Test
    fun `a file is compressed into its own ZIP and left where it was`() = runBlocking {
        val source = folder.newFolder("source")
        val zips = folder.newFolder("zips")
        val file = File(source, "note.txt").apply { writeText("hello") }

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.compress(zips.absolutePath))),
        )

        assertEquals(1, result.changed)
        val archive = File(zips, "note.zip")
        assertTrue(archive.isFile)
        // The original is untouched: compressing adds a file, it does not move one.
        assertEquals("hello", file.readText())
        // And the history can delete the archive the run made.
        val entry = result.history.single { it.kind == LoggedOperationKind.ZIP }
        assertTrue(entry.undoable)
    }

    @Test
    fun `a second ZIP of the same name does not overwrite the first`() = runBlocking {
        val source = folder.newFolder("source")
        val zips = folder.newFolder("zips")
        File(zips, "note.zip").writeText("an older zip")

        AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.compress(zips.absolutePath))).also {
                File(source, "note.txt").writeText("hello")
            },
        )

        assertEquals("an older zip", File(zips, "note.zip").readText())
        assertTrue(File(zips, "note (1).zip").isFile)
    }
}

/** Appended: unpacking a ZIP into a folder of its own. */
class AutomationExtractTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        override fun memory(): CopyMemory = CopyMemory()
        override fun saveMemory(memory: CopyMemory) = Unit
    }

    private fun rule(watch: File, actions: List<com.engemaa.fileflow.core.automation.AutomationAction>) =
        AutomationRule(
            id = "rule-1",
            name = "Unpack them",
            folders = listOf(watch.absolutePath),
            blocks = listOf(
                ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "zip"))),
            ),
            actions = actions,
        )

    private fun zipOf(vararg entries: Pair<String, String>): File {
        val file = folder.newFile("bundle.zip")
        file.outputStream().use { output ->
            ZipCreator().create(
                output,
                entries.map { (path, text) ->
                    object : ZipSource {
                        override val path: String = path
                        override fun open() = text.byteInputStream()
                    }
                },
            )
        }
        return file
    }

    @Test
    fun `a ZIP becomes a folder of what it holds and the archive stays`() = runBlocking {
        val source = folder.newFolder("source")
        val into = folder.newFolder("unpacked")
        val archive = zipOf("one.txt" to "first", "deeper/two.txt" to "second")
        archive.copyTo(File(source, "bundle.zip"), overwrite = true)

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.extract(into.absolutePath))),
        )

        assertEquals(1, result.changed)
        assertEquals("first", File(into, "bundle/one.txt").readText())
        assertEquals("second", File(into, "bundle/deeper/two.txt").readText())
        // The archive is untouched: extracting adds files, it does not move one.
        assertTrue(File(source, "bundle.zip").isFile)
    }

    @Test
    fun `a file that is not a ZIP is refused rather than left half unpacked`() = runBlocking {
        val source = folder.newFolder("source")
        val into = folder.newFolder("unpacked")
        File(source, "not-really.zip").writeText("this is text, not an archive")

        val result = AutomationRunner(Memory()).run(
            rule(source, listOf(Actions.extract(into.absolutePath))),
        )

        assertEquals(0, result.changed)
        assertEquals(1, result.refused)
        assertTrue(into.listFiles().isNullOrEmpty())
    }
}
