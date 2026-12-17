package com.engemaa.fileflow.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.engemaa.fileflow.core.automation.ActionIds
import com.engemaa.fileflow.core.automation.ActionProblem
import com.engemaa.fileflow.core.automation.ActionRegistry
import com.engemaa.fileflow.core.automation.Actions
import com.engemaa.fileflow.core.automation.AutomationAction
import com.engemaa.fileflow.core.automation.AutomationRule
import com.engemaa.fileflow.core.automation.AutomationTrigger
import com.engemaa.fileflow.core.automation.Condition
import com.engemaa.fileflow.core.automation.ConditionBlock
import com.engemaa.fileflow.core.automation.TextComparison
import com.engemaa.fileflow.core.index.IndexGroup
import com.engemaa.fileflow.core.index.IndexQuery
import com.engemaa.fileflow.core.storage.filesystem.FileSystemStorageProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import com.engemaa.fileflow.app.automation.AutomationOnIndexScan
import com.engemaa.fileflow.app.automation.AutomationRuleStore
import com.engemaa.fileflow.app.automation.AutomationWords
import com.engemaa.fileflow.app.data.SearchIndexStore
import com.engemaa.fileflow.app.services.IndexGroupRebuild
import com.engemaa.fileflow.app.services.buildIndexGroup

/**
 * Rebuilding an index group from a rule.
 *
 * The rule that matters: a rebuild an automation asks for runs no rule. A rule whose
 * trigger is "after a scan" and whose action rebuilds a group would otherwise set itself
 * off again every time it finished, for as long as the phone was on. The empty hook in
 * [IndexGroupRebuild] is what stops that, and these are the tests that hold it.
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
        File(root, "note.txt").writeText("hello")
        provider = FileSystemStorageProvider(context, "test.files")
    }

    /** The rule he would have made: watch the folder, rebuild the group after a scan. */
    private fun rule(groupId: String, report: File, watch: File = root) = AutomationRule(
        id = "rule-reindex",
        name = "Rebuild after a scan",
        trigger = AutomationTrigger.AfterIndexScan,
        folders = listOf(watch.absolutePath),
        blocks = listOf(
            ConditionBlock(listOf(Condition.Extension(TextComparison.IS, "txt"))),
        ),
        actions = listOf(
            Actions.reindexGroup(groupId),
            Actions.report(report.absolutePath, "after-a-scan.txt"),
        ),
    )

    private suspend fun waitFor(ms: Long, condition: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < end) {
            if (condition()) return true
            withContext(Dispatchers.IO) { delay(25) }
        }
        return condition()
    }

    @Test
    fun `a build that hands the after-scan hook on does run the rule`() = runBlocking {
        // The other half of the proof: the hook really is the way a finished walk reaches
        // a rule, and in this environment it gets there quickly. Without this, "the rule
        // did not run" could mean the hook was broken rather than left out.
        val reports = folder.newFolder("reports")
        AutomationRuleStore(context).write(listOf(rule("group-1", reports)))
        SearchIndexStore(context).saveGroup(IndexGroup(id = "group-1", name = "Docs"))

        buildIndexGroup(
            store = SearchIndexStore(context),
            provider = provider,
            rootFolderId = root.absolutePath,
            rootFolderName = "Internal",
            group = SearchIndexStore(context).group("group-1")!!,
            onScanFinished = { AutomationOnIndexScan.afterScan(context) },
        )

        val written = waitFor(6_000) { File(reports, "after-a-scan.txt").isFile }
        assertTrue("the rule ran when the hook was handed on", written)
    }

    @Test
    fun `a rebuild an automation asks for runs no rule`() = runBlocking {
        val reports = folder.newFolder("reports")
        AutomationRuleStore(context).write(listOf(rule("group-1", reports)))
        val store = SearchIndexStore(context)
        store.saveGroup(IndexGroup(id = "group-1", name = "Docs"))

        val outcome = IndexGroupRebuild
            .of(context, provider = provider, rootFolderId = root.absolutePath, rootFolderName = "Internal")
            .rebuild("group-1")

        assertTrue(
            "the rebuild worked: " + outcome.line + " (groups: " + store.groups().map { it.id } + ")",
            outcome.ok,
        )
        assertTrue("it says what it did: " + outcome.line, outcome.line.contains("Docs"))

        // Long enough for the rule to have run if the rebuild had set it off: the test
        // above shows that path finishing in well under a second.
        withContext(Dispatchers.IO) { delay(2_500) }
        assertFalse(
            "the rebuild did not set the rule off: no report was written",
            File(reports, "after-a-scan.txt").exists(),
        )
        assertNull(
            "and the rule is not recorded as having run",
            AutomationRuleStore(context).lastRun("rule-reindex"),
        )
    }

    @Test
    fun `the action rebuilds the chosen group inside a run, and the run happens once`() = runBlocking {
        // The whole chain the way the app runs it: the trigger, the runner, the action,
        // over the phone's own storage. A second run would rebuild the group again, which
        // shows up as a newer build time; a loop would not finish at all.
        // The rule watches a folder of this test's own: writing into the phone's shared
        // storage would leave a file behind for every later test in the run to trip on.
        val reports = folder.newFolder("reports")
        AutomationRuleStore(context).write(listOf(rule("group-1", reports)))
        val store = SearchIndexStore(context)
        store.saveGroup(IndexGroup(id = "group-1", name = "Docs"))

        AutomationOnIndexScan.run(context)

        val lastRun = AutomationRuleStore(context).lastRun("rule-reindex")
        assertTrue(
            "the rule ran and changed something: lastRun=" + lastRun +
                ", rules=" + AutomationRuleStore(context).read().map { it.id + "/" + it.enabled } +
                ", files in the watched folder=" + root.listFiles()?.map { it.name },
            lastRun != null && lastRun.changed >= 1,
        )
        assertTrue("the rule's own report is there", File(reports, "after-a-scan.txt").isFile)
        // The action reached the group and was not refused. What it found depends on the
        // folders it was pointed at, which the test above covers with a folder of its own;
        // here the point is the chain: the runner called the rebuilder, on this group.
        assertEquals("the rebuild was not refused: " + lastRun!!.changed + " changes", 0, lastRun.refused)
        val built = store.group("group-1")?.state?.builtAt
        assertTrue(
            "the action rebuilt the group: builtAt=" + built +
                ", entries=" + store.search(listOf("group-1"), IndexQuery(text = "")).map { it.name },
            (built ?: 0L) > 0L,
        )
        withContext(Dispatchers.IO) { delay(2_500) }
        assertEquals(
            "the group was built once, so the action did not set the trigger off again",
            built,
            store.group("group-1")?.state?.builtAt,
        )
    }

    @Test
    fun `a rebuild with no group chosen is refused, and says which field is missing`() {
        val action = AutomationAction(ActionIds.REINDEX_GROUP)
        assertEquals(
            listOf(ActionProblem.FieldEmpty(ActionIds.INDEX_GROUP)),
            ActionRegistry.problems(action),
        )
        // The sentence the builder shows names the field, in the phone's language.
        val context: Context = ApplicationProvider.getApplicationContext()
        val words = AutomationWords.actionProblem(
            context,
            ActionIds.REINDEX_GROUP,
            ActionProblem.FieldEmpty(ActionIds.INDEX_GROUP),
        )
        assertTrue(words, words.contains("Group to rebuild"))
    }
}
