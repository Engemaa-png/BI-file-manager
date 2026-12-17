package com.engemaa.fileflow.app

import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.TextComparison
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import com.engemaa.fileflow.app.automation.previewRule
import com.engemaa.fileflow.core.automation.AutomationAction

/**
 * The two things a list of matches cannot show: what the files add up to, and which
 * of them would be refused because the destination already holds that name.
 */
class AutomationPreviewConflictsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun rule(watch: File, actions: List<com.engemaa.fileflow.core.automation.AutomationAction>) =
        AutomationRule(
            id = "rule-1",
            name = "Tidy",
            folders = listOf(watch.absolutePath),
            blocks = listOf(ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt")))),
            actions = actions,
        )

    @Test
    fun `a name already in the destination is counted as a conflict`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        File(source, "one.txt").writeText("one")
        File(source, "two.txt").writeText("two")
        File(destination, "two.txt").writeText("already here")

        val preview = previewRule(rule(source, listOf(Actions.moveTo(destination.absolutePath))))

        assertEquals(2, preview.matched.size)
        assertEquals(1, preview.conflicts.size)
        assertTrue(preview.conflicts.single().endsWith("/two.txt"))
        assertEquals(6L, preview.bytes)
    }

    @Test
    fun `nothing is reported as a conflict when the destination is empty`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        File(source, "one.txt").writeText("one")

        val preview = previewRule(rule(source, listOf(Actions.moveTo(destination.absolutePath))))

        assertTrue(preview.conflicts.isEmpty())
        assertEquals(3L, preview.bytes)
    }

    @Test
    fun `a preview never touches a file`() = runBlocking {
        val source = folder.newFolder("source")
        val destination = folder.newFolder("archive")
        File(source, "one.txt").writeText("one")

        previewRule(rule(source, listOf(Actions.moveTo(destination.absolutePath))))

        assertTrue(File(source, "one.txt").isFile)
        assertTrue(destination.listFiles().isNullOrEmpty())
    }
}
