package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationRun
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.RunState
import com.engemaa.fileflow.core.automation.TextComparison
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.engemaa.fileflow.app.automation.AutomationRunner
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.app.automation.RunRecorder
import com.engemaa.fileflow.app.automation.RunProblem

/**
 * The count that stops a run by itself.
 *
 * A rule that runs on its own has nobody to ask, so the one moment it can be careful is
 * before it starts. When more files match than the rule allows, it stops there, with
 * nothing touched, and the run says so instead of looking like an ordinary success.
 */
class AutomationStopAboveTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        var held = CopyMemory()
        override fun memory(): CopyMemory = held
        override fun saveMemory(memory: CopyMemory) {
            held = memory
        }
    }

    private class Recorder : RunRecorder {
        val finished = mutableListOf<AutomationRun>()
        override fun started(run: AutomationRun) = Unit
        override fun finished(run: AutomationRun) {
            finished += run
        }
    }

    private fun rule(watch: File, destination: File, stopAbove: Int) = AutomationRule(
        id = "rule-stop",
        name = "Copy the notes",
        folders = listOf(watch.absolutePath),
        blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt")))),
        actions = listOf(Actions.copyTo(destination.absolutePath)),
        trigger = AutomationTrigger.OnDemand,
        stopAbove = stopAbove,
    )

    private fun watchWith(count: Int): File {
        val watch = folder.newFolder("watch-" + count)
        repeat(count) { index -> File(watch, "note-" + index + ".txt").writeText("hello") }
        return watch
    }

    @Test
    fun `a run that would match more files than allowed touches nothing and says so`() = runBlocking {
        val watch = watchWith(5)
        val destination = folder.newFolder("destination")
        val recorder = Recorder()

        val result = AutomationRunner(Memory(), recorder = recorder)
            .run(rule(watch, destination, stopAbove = 3))

        assertEquals("nothing was copied", 0, destination.listFiles()?.size ?: 0)
        assertEquals("no change was made", 0, result.changed)
        assertEquals("the run refused, and says so", 1, result.refused)
        assertNotNull("and gives the reason", result.problem)
        // The words are the app's; what the run reports is the kind of problem it had.
        assertEquals(RunProblem.Kind.STOPPED_ABOVE, result.problem!!.kind)
        assertEquals(
            "the run is written down as needing a look",
            RunState.NEEDS_REVIEW,
            recorder.finished.single().state,
        )
    }

    @Test
    fun `a run within its own limit copies as usual`() = runBlocking {
        val watch = watchWith(2)
        val destination = folder.newFolder("destination-under")

        val result = AutomationRunner(Memory())
            .run(rule(watch, destination, stopAbove = 3))

        assertEquals("both files were copied", 2, destination.listFiles()?.size ?: 0)
        assertEquals(2, result.changed)
        assertEquals(0, result.refused)
    }

    @Test
    fun `a rule that keeps the stop off is never stopped by a count`() = runBlocking {
        val watch = watchWith(6)
        val destination = folder.newFolder("destination-off")

        val result = AutomationRunner(Memory())
            .run(rule(watch, destination, stopAbove = 0))

        assertEquals(6, result.changed)
        assertEquals(6, destination.listFiles()?.size ?: 0)
    }
}
