package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.RunState
import com.engemaa.fileflow.core.automation.TextComparison
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationPauseStore
import com.engemaa.fileflow.app.automation.AutomationQueue
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.app.automation.AutomationRunner
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.core.automation.AutomationAction

/**
 * Stopping: the switch, the gate, and a run that can be stopped between files.
 *
 * Automation that cannot be stopped is not automation worth trusting with a
 * delete, so each of the three ways to stop is checked here rather than assumed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationStopTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private class Memory : CopyMemoryStore {
        override fun memory(): CopyMemory = CopyMemory()
        override fun saveMemory(memory: CopyMemory) = Unit
    }

    private fun rule(watch: File, actions: List<com.engemaa.fileflow.core.automation.AutomationAction>) =
        AutomationRule(
            id = "rule-1",
            name = "Tidy",
            folders = listOf(watch.absolutePath),
            blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt")))),
            actions = actions,
        )

    @Test
    fun `the stop switch is remembered across a restart of the app`() {
        val store = AutomationPauseStore(context)
        assertFalse(store.paused())
        store.setPaused(true)
        // A new instance, as a reopened app would make.
        assertTrue(AutomationPauseStore(context).paused())
    }

    @Test
    fun `a stopped run leaves the files it did not reach alone and is recorded as cancelled`() =
        runBlocking {
            val source = folder.newFolder("source")
            val destination = folder.newFolder("archive")
            (1..10).forEach { number -> File(source, "file-$number.txt").writeText("x") }

            val seen = AtomicInteger(0)
            val store = AutomationRunStore(context)
            val result = AutomationRunner(
                Memory(),
                recorder = store,
                // Stops after the third file, as pressing Stop would.
                shouldStop = { seen.incrementAndGet() > 3 },
            ).run(rule(source, listOf(Actions.moveTo(destination.absolutePath))))

            assertTrue(result.stopped)
            assertEquals(3, result.changed)
            assertEquals(3, destination.listFiles()?.size)
            assertEquals(7, source.listFiles()?.size)
            assertEquals(RunState.CANCELLED, store.runs().single().state)
        }

    @Test
    fun `two runs never work at the same moment`() = runBlocking {
        val inside = AtomicInteger(0)
        val overlapped = AtomicInteger(0)
        val first = async {
            AutomationQueue.run("first") {
                if (inside.incrementAndGet() > 1) overlapped.incrementAndGet()
                Thread.sleep(50)
                inside.decrementAndGet()
            }
        }
        val second = async {
            AutomationQueue.run("second") {
                if (inside.incrementAndGet() > 1) overlapped.incrementAndGet()
                Thread.sleep(50)
                inside.decrementAndGet()
            }
        }
        first.await()
        second.await()
        assertEquals(0, overlapped.get())
    }
}

// The runner is internal, so its ABI is invisible to Gradle: a change to its constructor needs a real edit here to recompile.
