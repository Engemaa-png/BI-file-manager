package com.engemaa.fileflow.app

import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationRuns
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.CopyMemory
import com.engemaa.fileflow.core.automation.RunState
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
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationRunStore
import com.engemaa.fileflow.app.automation.AutomationRunner
import com.engemaa.fileflow.app.automation.CopyMemoryStore
import com.engemaa.fileflow.core.automation.RefusalReason
import com.engemaa.fileflow.core.automation.RunOutcome

/**
 * The proof the plan's first stage asks for: twenty files moved, one of them
 * deliberately unable to move, and a record that says exactly that.
 *
 * The failure is made the honest way. A file with the same name is put in the
 * destination first, so the move of that one file is refused by the app's own
 * rule rather than by a stub that pretends to fail: the run has to notice, leave
 * that file where it was, carry on with the other nineteen, and say which one it
 * refused and why.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AutomationA0ProofTest {

    @get:Rule
    val folder = TemporaryFolder()

    private class Memory : CopyMemoryStore {
        override fun memory(): CopyMemory = CopyMemory()
        override fun saveMemory(memory: CopyMemory) = Unit
    }

    @Test
    fun `twenty files move, one is refused, and the record says which and why`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        val names = (1..20).map { "file-" + it + ".txt" }
        names.forEach { name -> File(source, name).writeText("contents of " + name) }
        // The seventh is already taken in the destination, so its move must be refused.
        File(destination, names[6]).writeText("something else already has this name")

        val rule = AutomationRule(
            id = "rule-a0",
            name = "Move the twenty",
            folders = listOf(source.absolutePath),
            blocks = listOf(
                ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt"))),
            ),
            actions = listOf(Actions.moveTo(destination.absolutePath)),
        )

        val store = AutomationRunStore(ApplicationProvider.getApplicationContext())
        val result = AutomationRunner(Memory(), recorder = store).run(rule)

        // Nineteen moved, one refused, and the run says so rather than rounding.
        assertEquals(19, result.changed)
        assertEquals(1, result.refused)
        assertEquals(20, result.looked)

        // The files themselves: nineteen in the destination and gone from the source,
        // the seventh still where it was, and the file already there untouched.
        names.forEachIndexed { index, name ->
            if (index == 6) {
                assertTrue(File(source, name).isFile)
            } else {
                assertFalse(File(source, name).exists())
                assertTrue(File(destination, name).isFile)
            }
        }
        assertEquals(
            "something else already has this name",
            File(destination, names[6]).readText(),
        )

        // The record, read back from storage as the next opening of the app would.
        val recorded = AutomationRunStore(ApplicationProvider.getApplicationContext())
            .runs()
            .single()
        assertEquals(RunState.PARTIALLY_SUCCEEDED, recorded.state)
        assertEquals(20, recorded.items.size)
        assertEquals(19, recorded.succeeded)
        assertEquals(1, recorded.failed)
        assertEquals(20, recorded.matched)
        val refused = recorded.items.single { !it.ok }
        assertEquals(source.absolutePath + "/" + names[6], refused.path)
        assertEquals(RunOutcome.Refused(RefusalReason.NameTaken), refused.outcome)
        assertTrue(AutomationRuns.summary(recorded).contains("partly succeeded"))

        // The history can put the nineteen back.
        val move = result.history.single { it.kind == LoggedOperationKind.MOVE }
        assertEquals(19, move.entries.size)
        assertTrue(move.undoable)
    }
}

// The runner is internal, so its ABI is invisible to Gradle: a change to its constructor needs a real edit here to recompile.
