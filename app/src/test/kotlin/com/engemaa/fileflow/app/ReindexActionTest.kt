package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.ActionRegistry
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Rebuilding an index group from a rule.
 *
 * The rule that matters: a rebuild an automation asks for runs no rule. A rule whose
 * trigger is "after a scan" and whose action rebuilds a group would otherwise set itself
 * off again every time it finished, for as long as the phone was on. The empty hook in
 * [IndexGroupRebuild] is what stops that, and this is the test that holds it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReindexActionTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private lateinit var root: File
    private lateinit var provider: FileSystemStorageProvider

    @Before
    fun setUp() {
        context.deleteSharedPreferences("automation-rules")
        context.deleteSharedPreferences("automation-runs")
        root = folder.newFolder("internal")
        provider = FileSystemStorageProvider(context, "test.files")
    }

    @Test
    fun `a rule that rebuilds a group does not set itself off again`() = runBlocking {
        // The group the rule names is not there, so the rebuild is refused without touching
        // the disk: what is being measured is the trigger, not the index.
        val rule = AutomationRule(
            id = "rule-reindex",
            name = "Rebuild after a scan",
            trigger = AutomationTrigger.AfterIndexScan,
            folders = listOf(root.absolutePath),
            blocks = listOf(
                com.engemaa.fileflow.core.automation.ConditionBlock(
                    listOf(com.engemaa.fileflow.core.automation.Condition.Extension(
                        com.engemaa.fileflow.core.automation.TextComparison.IS,
                        "txt",
                    )),
                ),
            ),
            actions = listOf(Actions.reindexGroup("group-that-is-gone")),
        )
        AutomationRuleStore(context).write(listOf(rule))

        AutomationOnIndexScan.run(context)

        val runs = AutomationRunStore(context).runs()
        assertEquals("the rule ran once, and its own rebuild did not run it again", 1, runs.size)
        val change = runs.single().items.firstOrNull { it.action.contains("index group") }
        assertTrue("the rebuild is in the run's record", change != null)
        assertFalse("and it says it was refused", change!!.ok)
    }

    @Test
    fun `the rebuilder rebuilds the group from the folders it covers`() = runBlocking {
        File(root, "one.txt").writeText("1")
        File(root, "two.txt").writeText("2")
        val store = SearchIndexStore(context)
        store.saveGroup(IndexGroup(id = "group-1", name = "Docs"))

        val outcome = IndexGroupRebuild
            .of(context, provider = provider, rootFolderId = root.absolutePath, rootFolderName = "Internal")
            .rebuild("group-1")

        assertTrue("the rebuild worked: " + outcome.line, outcome.ok)
        assertTrue("it says what it did: " + outcome.line, outcome.line.contains("Docs"))
        val entries = store.search(listOf("group-1"), com.engemaa.fileflow.core.index.IndexQuery(text = ""))
        assertEquals(
            listOf("one.txt", "two.txt"),
            entries.map { it.name }.sorted(),
        )
    }

    @Test
    fun `a rebuild with no group chosen is refused in words, not silently`() {
        val action = AutomationAction(ActionIds.REINDEX_GROUP)
        val problems = ActionRegistry.problems(action)
        assertTrue(
            "the builder says what is missing: " + problems,
            problems.any { it.contains("index group", ignoreCase = true) },
        )
    }
}
